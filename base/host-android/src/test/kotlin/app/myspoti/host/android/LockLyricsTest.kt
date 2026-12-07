package app.myspoti.host.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockLyricsTest {
    private val lines = listOf(
        NowPlayingInfo.LyricCue(1_000L, "one"),
        NowPlayingInfo.LyricCue(4_500L, "two"),
        // An untimed gap the source left blank: it is never shown, and skipped when looking ahead.
        NowPlayingInfo.LyricCue(7_000L, " "),
        NowPlayingInfo.LyricCue(9_000L, "three"),
    )

    private fun song(
        playing: Boolean = true,
        live: Boolean = true,
        cues: List<NowPlayingInfo.LyricCue> = lines,
        id: String = "spotify:track:x",
    ) = NowPlayingInfo(
        id = id, title = "Nightcall", artist = "Kavinsky", album = "OutRun",
        coverUrl = null, durationMs = 200_000L, positionMs = 0L, playing = playing,
        lyricLines = cues, liveLyrics = live,
    )

    @Test fun theLineSungIsTheSecondLine() {
        assertEquals("one", LockLyrics.secondary(song(), 1_000L))
        assertEquals("two", LockLyrics.secondary(song(), 6_999L))
        assertEquals("three", LockLyrics.secondary(song(), 30_000L))
    }

    @Test fun beforeTheFirstLineTheArtistStays() {
        assertEquals("Kavinsky", LockLyrics.secondary(song(), 0L))
        assertNull(LockLyrics.lineAt(song(), 999L))
    }

    @Test fun aPausedSongShowsItsArtist() {
        assertEquals("Kavinsky", LockLyrics.secondary(song(playing = false), 5_000L))
        assertNull(LockLyrics.lineAt(song(playing = false), 5_000L))
    }

    @Test fun theSettingOffLeavesTheArtistAlone() {
        assertEquals("Kavinsky", LockLyrics.secondary(song(live = false), 5_000L))
        assertTrue(LockLyrics.extras(song(live = false), 5_000L).isEmpty())
    }

    @Test fun withoutTimedLinesThereIsNothing() {
        assertEquals("Kavinsky", LockLyrics.secondary(song(cues = emptyList()), 5_000L))
        assertFalse(LockLyrics.available(song(cues = emptyList())))
    }

    @Test fun anAdShowsNoLyric() {
        val ad = song(id = NowPlayingInfo.AD_ID)
        assertEquals("Kavinsky", LockLyrics.secondary(ad, 5_000L))
    }

    @Test fun theNextLineSkipsABlankGap() {
        assertEquals("two", LockLyrics.nextAt(song(), 1_000L))
        // Past "two" the blank cue is skipped for "three".
        assertEquals("three", LockLyrics.nextAt(song(), 5_000L))
    }

    @Test fun beforeTheFirstLineTheNextOneIsTheFirst() {
        assertEquals("one", LockLyrics.nextAt(song(), 0L))
    }

    @Test fun pastTheLastLineThereIsNoNext() {
        assertNull(LockLyrics.nextAt(song(), 120_000L))
        assertNull(LockLyrics.nextPoint(song(), 120_000L))
    }

    @Test fun theExtrasCarryTheLineAndTheNextOne() {
        assertEquals(
            mapOf(LockLyrics.EXTRA_LINE to "two", LockLyrics.EXTRA_NEXT to "three"),
            LockLyrics.extras(song(), 5_000L),
        )
    }

    @Test fun theLastLineHasNoNextInTheExtras() {
        assertEquals(mapOf(LockLyrics.EXTRA_LINE to "three"), LockLyrics.extras(song(), 100_000L))
    }

    @Test fun theNextLineIsAPointOnTheBar() {
        // "two" starts at 4.5 s of 200 s: 2 % along.
        assertEquals(2, LockLyrics.nextPoint(song(), 1_000L))
        // "three" at 9 s: 4 %.
        assertEquals(4, LockLyrics.nextPoint(song(), 5_000L))
    }

    @Test fun aPointAtEitherEndIsNotDrawn() {
        // The next line starts at the bar's start (0 %) or at its very end (100 %): a tick there says nothing.
        val nearStart = listOf(NowPlayingInfo.LyricCue(0L, "first"), NowPlayingInfo.LyricCue(500L, "second"))
        assertNull(LockLyrics.nextPoint(song(cues = nearStart), 0L))
        val atEnd = listOf(NowPlayingInfo.LyricCue(0L, "first"), NowPlayingInfo.LyricCue(200_000L, "last"))
        assertNull(LockLyrics.nextPoint(song(cues = atEnd), 1_000L))
    }

    @Test fun anUnknownLengthHasNoBar() {
        val noLength = song().copy(durationMs = 0L)
        assertNull(LockLyrics.nextPoint(noLength, 1_000L))
    }
}
