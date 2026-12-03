package com.music.spotui.data.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTimingTest {
    private fun lyrics(vararg lines: LyricLine, synced: Boolean = true) = Lyrics(lines.toList(), synced = synced)

    @Test fun unsyncedLyricsGiveNoTiming() {
        val l = lyrics(LyricLine(0, "one"), LyricLine(0, "two"), synced = false)
        assertTrue(LyricsTiming.timedLines(l).isEmpty())
    }

    @Test fun blankLinesAreDroppedAndOrderIsKept() {
        val l = lyrics(LyricLine(0, ""), LyricLine(1_000, "one"), LyricLine(3_000, "  "), LyricLine(5_000, "two"))
        assertEquals(listOf(TimedLyricLine(1_000, "one"), TimedLyricLine(5_000, "two")), LyricsTiming.timedLines(l))
    }

    @Test fun aWordSyncedLineStartsAtItsFirstWord() {
        val words = listOf(LyricWord(2_000, 2_400, "Hel"), LyricWord(2_400, 2_900, "lo"))
        val l = lyrics(LyricLine(1_500, "Hello", words = words), LyricLine(4_000, "there"))
        assertEquals(TimedLyricLine(2_000, "Hello"), LyricsTiming.timedLines(l).first())
    }

    @Test fun oneLinePerStartTime() {
        val l = lyrics(LyricLine(1_000, "one"), LyricLine(1_000, "one again"), LyricLine(2_000, "two"))
        assertEquals(listOf(TimedLyricLine(1_000, "one"), TimedLyricLine(2_000, "two")), LyricsTiming.timedLines(l))
    }

    @Test fun aPositionBeforeTheFirstLineHasNoLine() {
        val lines = listOf(TimedLyricLine(1_000, "one"), TimedLyricLine(4_000, "two"))
        assertEquals(-1, LyricsTiming.lineAt(lines, 999))
    }

    @Test fun theLineChangesOnItsOwnStamp() {
        val lines = listOf(TimedLyricLine(1_000, "one"), TimedLyricLine(4_000, "two"), TimedLyricLine(9_000, "three"))
        assertEquals(0, LyricsTiming.lineAt(lines, 1_000))
        assertEquals(1, LyricsTiming.lineAt(lines, 8_999))
        assertEquals(2, LyricsTiming.lineAt(lines, 9_000))
        assertEquals(2, LyricsTiming.lineAt(lines, 60_000))
    }
}
