package com.music.spotui.audio.karaoke

import org.junit.Assert.assertEquals
import org.junit.Test

class MicGateTest {
    private fun gate(
        panelOpen: Boolean = true,
        playing: Boolean = true,
        foreground: Boolean = true,
        permitted: Boolean = true,
        timedLines: Int = 12,
    ) = KaraokeMicGate.gate(panelOpen, playing, foreground, permitted, timedLines)

    @Test
    fun opensOnlyWhenEveryConditionHolds() {
        assertEquals(MicGate.OPEN, gate())
    }

    @Test
    fun closingTheStageClosesTheMicrophone() {
        assertEquals(MicGate.PANEL_CLOSED, gate(panelOpen = false))
    }

    @Test
    fun aPauseClosesTheMicrophone() {
        assertEquals(MicGate.PAUSED, gate(playing = false))
    }

    @Test
    fun goingToTheBackgroundClosesTheMicrophone() {
        assertEquals(MicGate.BACKGROUND, gate(foreground = false))
    }

    @Test
    fun thePermissionIsCheckedLast() {
        assertEquals(MicGate.NO_PERMISSION, gate(permitted = false))
        // A paused song with no permission is a pause: that is the line the UI should explain.
        assertEquals(MicGate.PAUSED, gate(playing = false, permitted = false))
    }

    @Test
    fun untimedWordsHaveNothingToScore() {
        assertEquals(MicGate.NO_TIMING, gate(timedLines = 1))
        assertEquals(MicGate.NO_TIMING, gate(timedLines = 0))
        assertEquals(MicGate.OPEN, gate(timedLines = KaraokeMicGate.MIN_TIMED_LINES))
    }

    @Test
    fun leavingTheStageOutranksEveryOtherReason() {
        assertEquals(MicGate.PANEL_CLOSED, gate(panelOpen = false, playing = false, foreground = false, permitted = false, timedLines = 0))
    }
}
