package com.music.spotui.data.scrobble

import com.music.spotui.data.local.ListenHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What counts as a scrobble, and the entry a listen turns into. */
class ScrobbleRuleTest {
    private fun listen(
        atMs: Long = 1_700_000_000_000,
        playedMs: Long = 200_000,
        durationMs: Long? = 240_000,
        episode: Boolean? = false,
        title: String = "Song",
        artist: String = "Artist",
    ) = ListenHistory.Listen(
        atMs, "spotify:track:abc", title, artist, "Album", "", playedMs,
        ListenHistory.Source.SPOTIFY, listOf(artist), durationMs = durationMs, episode = episode,
    )

    @Test fun thirtySecondsCounts() {
        assertTrue(ScrobbleRule.counts(30_000, 60_000))
        assertFalse(ScrobbleRule.counts(29_999, 60_000))
        // Half of a longer song is more than 30 s: the rule is both.
        assertFalse(ScrobbleRule.counts(30_000, 240_000))
    }

    @Test fun lessThanHalfDoesNotCount() {
        assertFalse(ScrobbleRule.counts(100_000, 240_000))
        assertTrue(ScrobbleRule.counts(120_000, 240_000))
    }

    @Test fun anUnknownLengthCountsAfterThirtySeconds() {
        assertTrue(ScrobbleRule.counts(30_000, null))
        assertTrue(ScrobbleRule.counts(30_000, 0))
    }

    @Test fun aShortTrackIsNotScrobbled() {
        assertNull(ScrobbleRule.of(listen(playedMs = 25_000, durationMs = 25_000)))
        assertEquals("Song", ScrobbleRule.of(listen(playedMs = 200_000, durationMs = 200_000))?.title)
    }

    @Test fun anEpisodeOrANamelessListenIsNotQueued() {
        assertNull(ScrobbleRule.of(listen(episode = true)))
        assertNull(ScrobbleRule.of(listen(title = "  ")))
        assertNull(ScrobbleRule.of(listen(artist = "")))
    }

    @Test fun theEntryStartsWhenTheSongDid() {
        val entry = ScrobbleRule.of(listen(atMs = 1_700_000_000_000, playedMs = 200_000))
        assertEquals(1_700_000_000_000L / 1000 - 200, entry?.startedAtSec)
        assertEquals(240, entry?.durationSec)
        assertEquals("Album", entry?.album)
    }

    @Test fun theIdIsTheSongAndItsStart() {
        val a = ScrobbleRule.of(listen(atMs = 1_700_000_000_000, playedMs = 200_000))
        val b = ScrobbleRule.of(listen(atMs = 1_700_000_000_000, playedMs = 200_000))
        val later = ScrobbleRule.of(listen(atMs = 1_700_000_500_000, playedMs = 200_000))
        assertEquals(a?.id, b?.id)
        assertTrue(a?.id != later?.id)
    }
}
