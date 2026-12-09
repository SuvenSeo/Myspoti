package com.music.spotui.ui.look

import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SourceTimedSweepTest {
    private val line = LyricLine(
        1_000, "Fire Light",
        listOf(LyricWord(1_000, 1_800, "Fire"), LyricWord(2_200, 2_800, "Light", hasSourceEnd = false)),
    )

    @Test fun realIntervalFillsProgressivelyButEstimatedEndDoesNot() {
        val sweep = line.toSourceTimedSweep(enabled = true)
        assertEquals(2f, sweep.revealedChars(1_400), 0f)
        assertEquals(4f, sweep.revealedChars(1_800), 0f)
        assertEquals(5f, sweep.revealedChars(2_199), 0.01f)
        assertEquals(10f, sweep.revealedChars(2_200), 0f)
        assertEquals(2_200L, sweep.words.last().endMs)
    }

    @Test fun offAndUntimedLinesStillHighlightWholeAtTheLineMark() {
        for (sweep in listOf(line.toSourceTimedSweep(enabled = false), line.copy(words = null).toSourceTimedSweep(enabled = true))) {
            assertFalse(sweep.isWordSynced)
            assertEquals(0f, sweep.revealedChars(999), 0f)
            assertEquals(line.text.length.toFloat(), sweep.revealedChars(1_000), 0f)
        }
    }

    @Test fun mismatchedTimingTextIsNotProjectedOntoUnknownCharacters() {
        assertFalse(line.copy(text = "Other words").toSourceTimedSweep(enabled = true).isWordSynced)
    }
}
