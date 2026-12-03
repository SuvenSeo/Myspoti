package com.music.spotui.audio.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FaderMemoryTest {
    @Test
    fun roundTripsPerTrackAmounts() {
        val memory = mapOf("spotify:track:abc" to 0.7f, "file:/music/a b.mp3" to 1f)
        assertEquals(memory, FaderMemory.decode(FaderMemory.encode(memory)))
    }

    @Test
    fun ignoresJunkRows() {
        val decoded = FaderMemory.decode("not-a-row\n\t0.5\n$$##\t1\nc3BvdGlmeTp0cmFjazp4\t0.6")
        assertEquals(mapOf("spotify:track:x" to 0.6f), decoded)
    }

    @Test
    fun clampsAmountsToTheFadersRange() {
        val decoded = FaderMemory.decode("c3BvdGlmeTp0cmFjazp4\t3")
        assertEquals(CenterSuppressor.MAX_AMOUNT, decoded["spotify:track:x"] ?: 0f, 0.0001f)
    }

    @Test
    fun anEmptyStringIsNoMemory() {
        assertTrue(FaderMemory.decode(null).isEmpty())
        assertTrue(FaderMemory.decode("").isEmpty())
    }
}
