package com.music.spotui.data.dj

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When the DJ may speak: the ad, the first 30 seconds, the twice-in-a-row and the skip rules, plus
 * the settings that silence it. One field changes per test, so a failure names the rule it broke.
 */
class DjCueTest {
    private val facts = DjFacts(key = "spotify:track:b", title = "Nude", artist = "Radiohead", album = "In Rainbows")
    private val line = DjLine(DjTemplate.PLAIN, facts)

    private fun input(
        strength: DjStrength = DjStrength.HISTORY,
        line: DjLine? = this.line,
        ttsReady: Boolean = true,
        headphonesRequired: Boolean = false,
        headphonesAttached: Boolean = false,
        adPlaying: Boolean = false,
        nextIsAd: Boolean = false,
        episode: Boolean = false,
        nextIsEpisode: Boolean = false,
        playing: Boolean = true,
        previousTrackKey: String? = "spotify:track:a",
        lastSpokenAtTrack: String? = null,
        msSinceLastLine: Long = 10 * 60_000,
        cuedThisTrack: Boolean = false,
        positionMs: Long = 208_000,
        durationMs: Long = 215_000,
        userSkipped: Boolean = false,
        casting: Boolean = false,
    ) = DjCue.Input(
        strength = strength, line = line, ttsReady = ttsReady,
        headphonesRequired = headphonesRequired, headphonesAttached = headphonesAttached,
        adPlaying = adPlaying, nextIsAd = nextIsAd, episode = episode, nextIsEpisode = nextIsEpisode,
        playing = playing, trackKey = "spotify:track:a", previousTrackKey = previousTrackKey,
        lastSpokenAtTrack = lastSpokenAtTrack, msSinceLastLine = msSinceLastLine,
        cuedThisTrack = cuedThisTrack, positionMs = positionMs, durationMs = durationMs,
        userSkipped = userSkipped, casting = casting,
    )

    private fun silent(input: DjCue.Input): DjSilent =
        (DjCue.decide(input) as DjDecision.Silent).reason

    @Test
    fun `a line in the last seconds of a song is said`() {
        val d = DjCue.decide(input())
        assertTrue(d is DjDecision.Speak)
        assertEquals(DjTemplate.PLAIN, (d as DjDecision.Speak).line.template)
    }

    @Test
    fun `off is silent`() = assertEquals(DjSilent.OFF, silent(input(strength = DjStrength.OFF)))

    @Test
    fun `nothing that fits is silent`() = assertEquals(DjSilent.NOTHING_TO_SAY, silent(input(line = null)))

    @Test
    fun `a phone without a voice is silent`() = assertEquals(DjSilent.NO_VOICE, silent(input(ttsReady = false)))

    @Test
    fun `headphones only holds on a speaker`() =
        assertEquals(DjSilent.NO_HEADPHONES, silent(input(headphonesRequired = true, headphonesAttached = false)))

    @Test
    fun `headphones only speaks with headphones on`() =
        assertTrue(DjCue.decide(input(headphonesRequired = true, headphonesAttached = true)) is DjDecision.Speak)

    @Test
    fun `an ad is never talked over`() {
        assertEquals(DjSilent.AD, silent(input(adPlaying = true)))
        assertEquals(DjSilent.AD, silent(input(nextIsAd = true)))
    }

    @Test
    fun `a podcast is never introduced`() {
        assertEquals(DjSilent.EPISODE, silent(input(episode = true)))
        assertEquals(DjSilent.EPISODE, silent(input(nextIsEpisode = true)))
    }

    @Test
    fun `a user skip is answered with silence`() = assertEquals(DjSilent.USER_SKIP, silent(input(userSkipped = true)))

    @Test
    fun `the first 30 seconds of a song are never talked over`() =
        assertEquals(DjSilent.FIRST_30_SECONDS, silent(input(positionMs = 12_000)))

    @Test
    fun `a line waits for the last seconds`() = assertEquals(DjSilent.NOT_YET, silent(input(positionMs = 120_000)))

    @Test
    fun `a song already announced is not announced again`() =
        assertEquals(DjSilent.ALREADY_MENTIONED, silent(input(cuedThisTrack = true)))

    @Test
    fun `a line at the end of the song before is not followed by another`() =
        assertEquals(DjSilent.TWICE_IN_A_ROW, silent(input(lastSpokenAtTrack = "spotify:track:a")))

    @Test
    fun `a line two songs ago leaves room for one`() {
        assertTrue(DjCue.decide(input(lastSpokenAtTrack = "spotify:track:0", msSinceLastLine = 400_000)) is DjDecision.Speak)
    }

    @Test
    fun `two lines too close are one`() =
        assertEquals(DjSilent.TWICE_IN_A_ROW, silent(input(msSinceLastLine = 5_000)))

    @Test
    fun `a pause is silent`() = assertEquals(DjSilent.PAUSED, silent(input(playing = false)))

    @Test
    fun `casting is silent`() = assertEquals(DjSilent.CASTING, silent(input(casting = true)))

    @Test
    fun `the lead window opens only past 30 seconds and near the end`() {
        assertTrue(DjCue.inLeadWindow(positionMs = 210_000, durationMs = 215_000))
        assertTrue(!DjCue.inLeadWindow(positionMs = 150_000, durationMs = 215_000))
        assertTrue(!DjCue.inLeadWindow(positionMs = 5_000, durationMs = 215_000))
        assertTrue(!DjCue.inLeadWindow(positionMs = 0, durationMs = 0))
    }
}
