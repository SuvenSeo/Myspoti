package app.myspoti.host.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveLyricsTest {
    private val lines = listOf(
        NowPlayingInfo.LyricCue(1_000L, "one"),
        NowPlayingInfo.LyricCue(4_500L, "two"),
        NowPlayingInfo.LyricCue(9_000L, "three"),
    )

    @Test fun nothingShowsBeforeTheFirstLine() {
        assertEquals(-1, LiveLyrics.indexAt(lines, 0L))
        assertNull(LiveLyrics.lineAt(lines, 999L))
    }

    @Test fun aLineStartsOnItsOwnStamp() {
        assertEquals(0, LiveLyrics.indexAt(lines, 1_000L))
        assertEquals("one", LiveLyrics.lineAt(lines, 1_000L))
    }

    @Test fun aPositionBetweenTwoLinesKeepsTheEarlierOne() {
        assertEquals("two", LiveLyrics.lineAt(lines, 8_999L))
        assertEquals("three", LiveLyrics.lineAt(lines, 9_000L))
    }

    @Test fun pastTheLastLineTheLastOneStays() {
        assertEquals("three", LiveLyrics.lineAt(lines, 60_000L))
    }

    @Test fun anEmptyListShowsNothing() {
        assertEquals(-1, LiveLyrics.indexAt(emptyList(), 5_000L))
        assertNull(LiveLyrics.lineAt(emptyList(), 5_000L))
    }

    @Test fun theProgressIsAThousandthOfTheSongAndClamped() {
        assertEquals(0, LiveLyrics.progress(0L, 200_000L))
        assertEquals(50, LiveLyrics.progress(100_000L, 200_000L))
        assertEquals(LiveLyrics.MAX, LiveLyrics.progress(250_000L, 200_000L))
        assertEquals(0, LiveLyrics.progress(10_000L, 0L))
    }
}
