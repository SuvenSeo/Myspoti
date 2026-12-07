/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.handoff

import app.myspoti.handoff.HandoffAction
import app.myspoti.handoff.HandoffAnswer
import app.myspoti.handoff.HandoffError
import app.myspoti.handoff.HandoffJson
import app.myspoti.handoff.HandoffPairRequest
import app.myspoti.handoff.HandoffPairResponse
import app.myspoti.handoff.HandoffProtocol
import app.myspoti.handoff.HandoffQueueItem
import app.myspoti.handoff.HandoffResumePoint
import app.myspoti.handoff.HandoffSession
import app.myspoti.handoff.HandoffTakeoverResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandoffProtocolTest {
    private fun <T> HandoffAnswer<T>.granted(): T = (this as HandoffAnswer.Ok<T>).value

    private fun point(playing: Boolean = true, positionMs: Long = 1_000L, durationMs: Long = 200_000L, at: Long = 10_000L) =
        HandoffResumePoint(
            trackUri = "spotify:track:abc",
            title = "Song",
            artist = "Artist",
            cover = "https://i.scdn.co/x",
            positionMs = positionMs,
            durationMs = durationMs,
            playing = playing,
            contextUri = "spotify:album:xyz",
            contextName = "Album",
            queue = listOf(HandoffQueueItem("spotify:track:def", "Next", "Other", "https://i.scdn.co/y")),
            deviceId = "phone-1",
            deviceName = "Pixel",
            publishedAtMs = at,
        )

    @Test fun resumePointSurvivesJson() {
        val original = point()
        val text = HandoffJson.encode(original)
        val back = HandoffJson.decode<HandoffResumePoint>(text)
        assertNotNull(back)
        assertEquals(original, back)
        assertTrue(text.contains("\"trackUri\":\"spotify:track:abc\""))
    }

    @Test fun unknownKeysAreIgnoredAndBrokenJsonIsNull() {
        val text = """{"trackUri":"spotify:track:abc","future":true,"queue":[]}"""
        val back = HandoffJson.decode<HandoffResumePoint>(text)
        assertEquals("spotify:track:abc", back?.trackUri)
        assertNull(HandoffJson.decode<HandoffResumePoint>("not json"))
        assertNull(HandoffJson.decode<HandoffPairRequest>(""))
    }

    @Test fun protocolNamesAndCodes() {
        assertEquals("_sonnet-handoff._tcp.", HandoffProtocol.SERVICE_TYPE)
        assertTrue(HandoffProtocol.isCode("012345"))
        assertFalse(HandoffProtocol.isCode("12345"))
        assertFalse(HandoffProtocol.isCode("12a456"))
    }

    @Test fun playingResumePointAdvancesWithTimeAndStopsAtTheEnd() {
        val p = point(playing = true, positionMs = 1_000L, durationMs = 5_000L, at = 10_000L)
        assertEquals(1_000L, p.positionAt(10_000L))
        assertEquals(4_500L, p.positionAt(13_500L))
        assertEquals(5_000L, p.positionAt(60_000L))
        assertEquals(4_500L, p.retimed(13_500L).positionMs)
    }

    @Test fun pausedResumePointDoesNotMove() {
        val p = point(playing = false, positionMs = 2_000L, at = 10_000L)
        assertEquals(2_000L, p.positionAt(90_000L))
        assertEquals(2_000L, p.retimed(90_000L).positionMs)
    }

    private class Fixture {
        var now = 1_000L
        val codes = ArrayDeque(listOf("111111", "222222", "333333"))
        val tokens = ArrayDeque(listOf("pair-1", "owner-1", "pair-2", "owner-2", "pair-3", "owner-3"))
        val session = HandoffSession(
            deviceId = "phone-1",
            deviceName = "Pixel",
            clock = { now },
            tokenSource = { tokens.removeFirst() },
            codeSource = { codes.removeFirst() },
        ).apply { setEnabled(true) }

        fun published(): Fixture {
            session.publish(HandoffResumePoint(trackUri = "spotify:track:abc", title = "Song", positionMs = 500L, durationMs = 300_000L, playing = true, publishedAtMs = now))
            return this
        }
    }

    @Test fun pairingCodeIsOneDeviceAndRotates() {
        val f = Fixture().published()
        assertEquals("111111", f.session.code)
        when (val r = f.session.pair("000000", "laptop", "Laptop")) {
            is HandoffAnswer.Refused -> assertEquals(HandoffError.WrongCode, r.error)
            else -> throw AssertionError("a wrong code paired")
        }
        val ok = f.session.pair("111111", "laptop", "Laptop").granted()
        assertTrue(ok.ok)
        assertEquals("pair-1", ok.token)
        assertEquals("222222", f.session.code)
        // The same code cannot pair a second device; the rotated one can.
        assertTrue(f.session.pair("111111", "other", "Other") is HandoffAnswer.Refused)
        assertTrue(f.session.pair("222222", "other", "Other") is HandoffAnswer.Ok)
    }

    @Test fun pairingTokenExpiresAndIsOneTime() {
        val f = Fixture().published()
        val token = f.session.pair("111111", "laptop", "Laptop").granted().token
        f.now += HandoffSession.PAIR_TTL_MS
        when (val r = f.session.takeover(token)) {
            is HandoffAnswer.Refused -> assertEquals(HandoffError.TokenExpired, r.error)
            else -> throw AssertionError("an expired token took over")
        }
        // A fresh pairing works once, and only once.
        val fresh = f.session.pair("222222", "laptop", "Laptop").granted().token
        assertTrue(f.session.takeover(fresh) is HandoffAnswer.Ok)
        assertTrue(f.session.takeover(fresh) is HandoffAnswer.Refused)
    }

    @Test fun takeoverTransfersOwnershipAndTakeBackReturnsIt() {
        val f = Fixture().published()
        val paired = f.session.pair("111111", "laptop", "Laptop").granted().token
        val taken = f.session.takeover(paired).granted()
        assertTrue(taken.ok)
        assertEquals("laptop", f.session.ownerDeviceId)
        assertEquals("Laptop", f.session.ownerDeviceName)
        assertTrue(f.session.isRemote)
        val snapshot = f.session.snapshot()!!
        assertEquals("laptop", snapshot.ownerDeviceId)
        assertEquals("Laptop", snapshot.ownerDeviceName)
        // The publisher was publishing "playing"; taking over freezes it paused at the resume point.
        assertFalse(snapshot.playing)

        val back = f.session.takeBack()!!
        assertFalse(f.session.isRemote)
        assertEquals("phone-1", back.ownerDeviceId)
        assertEquals("Pixel", f.session.ownerDeviceName)
    }

    @Test fun onlyOneOwnerAndOwnerTokenExpires() {
        val f = Fixture().published()
        val first = f.session.pair("111111", "laptop", "Laptop").granted().token
        f.session.takeover(first)
        // Another device pairs, but only by the rotated code, and taking over moves ownership to it.
        val second = f.session.pair("222222", "tablet", "Tablet").granted().token
        val answer = f.session.takeover(second).granted()
        assertEquals("Tablet", answer.resume!!.ownerDeviceName)
        assertEquals("tablet", f.session.ownerDeviceId)

        // The owner token expires: the next request sees the device play locally again.
        f.now += HandoffSession.OWNER_TTL_MS
        assertNull(f.session.snapshot()?.takeIf { f.session.isRemote })
        assertFalse(f.session.isRemote)
    }

    @Test fun controlOnlyBeforeTakeoverAndOnlyPausePlaySeekQueue() {
        val f = Fixture().published()
        val token = f.session.pair("111111", "laptop", "Laptop").granted().token
        assertTrue(f.session.control(token, HandoffAction.PLAY, null, emptyList()) is HandoffAnswer.Ok)
        assertTrue(f.session.control(token, HandoffAction.SEEK, 1_000L, emptyList()) is HandoffAnswer.Ok)
        assertTrue(f.session.control(token, HandoffAction.QUEUE, null, listOf(HandoffQueueItem("spotify:track:x"))) is HandoffAnswer.Ok)
        val badSeek = f.session.control(token, HandoffAction.SEEK, -1L, emptyList())
        assertTrue(badSeek is HandoffAnswer.Refused && badSeek.error == HandoffError.BadRequest)
        val emptyQueue = f.session.control(token, HandoffAction.QUEUE, null, emptyList())
        assertTrue(emptyQueue is HandoffAnswer.Refused && emptyQueue.error == HandoffError.BadRequest)

        f.session.takeover(token)
        // The music moved: no more remote control of this device.
        val after = f.session.control(token, HandoffAction.PAUSE, null, emptyList())
        assertTrue(after is HandoffAnswer.Refused && after.error == HandoffError.NotOwner)
    }

    @Test fun takeoverRefusedWhenNothingIsPlaying() {
        val f = Fixture()
        val token = f.session.pair("111111", "laptop", "Laptop").granted().token
        val answer = f.session.takeover(token)
        assertTrue(answer is HandoffAnswer.Refused && answer.error == HandoffError.NoTrack)
    }

    @Test fun disabledSessionRefusesEverything() {
        val f = Fixture().published()
        f.session.setEnabled(false)
        assertTrue(f.session.pair("111111", "laptop", "Laptop") is HandoffAnswer.Refused)
    }

    @Test fun takeoverResponseSerialises() {
        val response = HandoffTakeoverResponse(ok = true, ownerToken = "owner", ownerTokenExpiresAtMs = 5L, resume = point())
        val back = HandoffJson.decode<HandoffTakeoverResponse>(HandoffJson.encode(response))
        assertNotNull(back)
        assertEquals("owner", back!!.ownerToken)
        assertEquals(point().trackUri, back.resume?.trackUri)
    }
}
