/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class PartySessionTest {
    private val session = PartySession("418204", Random(7))
    private val now = 1_000_000L

    @Test fun aTokenIsLongAndUrlSafe() {
        val token = PartyCode.token(Random(1))
        assertEquals(26, token.length)
        assertTrue(token.all { it in "abcdefghijkmnopqrstuvwxyz23456789" })
        assertNotEquals(token, PartyCode.token(Random(2)))
    }

    @Test fun aJoinCodeIsSixDigits() {
        repeat(50) {
            val code = PartyCode.joinCode(Random(it.toLong()))
            assertEquals(6, code.length)
            assertTrue(code.all { c -> c in '0'..'9' })
        }
    }

    @Test fun aGuestIdCannotBeMadeUp() {
        val id = PartyCode.guestId(Random(3))
        assertEquals(20, id.length)
        assertNotEquals(id, PartyCode.guestId(Random(4)))
    }

    @Test fun codesAreComparedWithoutLeaking() {
        assertTrue(PartyCode.same("123456", "123456"))
        assertFalse(PartyCode.same("123456", "123457"))
        assertFalse(PartyCode.same("", ""))
        assertFalse(PartyCode.same(null, "123456"))
        assertFalse(PartyCode.same("123456", null))
    }

    @Test fun aJoinAddsAGuestWithAnUnusedName() {
        val a = session.join("Sam", now)
        val b = session.join("Sam", now)
        val c = session.join(null, now)
        assertEquals("Sam", a.name)
        assertEquals("Sam 2", b.name)
        assertEquals("Guest 4", c.name)
        assertEquals(3, session.size())
    }

    @Test fun aTypedNameIsTrimmedAndCapped() {
        val guest = session.join("   " + "x".repeat(60) + "  ", now)
        assertEquals(24, guest.name.length)
        assertEquals("Guest 3", session.join("   ", now).name)
    }

    @Test fun aKickedGuestIsGoneForGood() {
        val guest = session.join("Ann", now)
        session.kick(guest.id)
        assertNull(session.guest(guest.id))
        assertNull(session.guest(guest.id))
        assertEquals(0, session.size())
    }

    @Test fun aGuestWhoLeftIsForgotten() {
        val guest = session.join("Ann", now)
        session.prune(now + 60_000, ttlMs = 30_000)
        assertNull(session.guest(guest.id))
    }

    @Test fun aGuestInTheRoomStays() {
        val guest = session.join("Ann", now)
        session.touch(guest.id, now + 40_000)
        session.prune(now + 60_000, ttlMs = 30_000)
        assertEquals(guest.id, session.guest(guest.id)?.id)
    }

    @Test fun theRateLimiterAllowsFiveInTenSeconds() {
        val limiter = PartyRateLimiter(5, 10_000)
        repeat(5) { assertTrue("request $it", limiter.allow("sam", now)) }
        assertFalse(limiter.allow("sam", now))
    }

    @Test fun theRateLimiterRefillsAfterTheWindow() {
        val limiter = PartyRateLimiter(5, 10_000)
        repeat(5) { limiter.allow("sam", now) }
        assertFalse(limiter.allow("sam", now))
        assertTrue(limiter.allow("sam", now + 10_001))
    }

    @Test fun theRateLimiterCountsEachGuestAlone() {
        val limiter = PartyRateLimiter(2, 10_000)
        assertTrue(limiter.allow("sam", now))
        assertTrue(limiter.allow("sam", now))
        assertFalse(limiter.allow("sam", now))
        assertTrue(limiter.allow("ana", now))
    }

    @Test fun aRefusedRequestSaysWhenToAskAgain() {
        val limiter = PartyRateLimiter(2, 10_000)
        limiter.allow("sam", now)
        limiter.allow("sam", now + 4_000)
        assertEquals(6_000, limiter.retryAfterMs("sam", now + 4_000))
        assertEquals(0, limiter.retryAfterMs("ana", now + 4_000))
    }

    @Test fun aSkipNeedsHalfTheRoomAtLeastOne() {
        val votes = PartySkipVotes()
        assertEquals(1, votes.needed(0))
        assertEquals(1, votes.needed(1))
        assertEquals(2, votes.needed(3))
        assertEquals(2, votes.needed(4))
        assertEquals(3, votes.needed(5))
    }

    @Test fun eachGuestVotesOnce() {
        val votes = PartySkipVotes()
        assertEquals(1, votes.vote("a", now))
        assertEquals(1, votes.vote("a", now + 1))
        assertEquals(2, votes.vote("b", now + 2))
        assertEquals(setOf("a", "b"), votes.voters())
        votes.clear()
        assertEquals(0, votes.count())
    }
}
