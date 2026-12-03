package com.music.spotui.audio.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class TempoTrackerTest {

    @Test
    fun `a steady grid is trusted`() {
        val c = TempoTracker.confidence(steadiness = 0.9, driftMs = 8.0, beats = 40, contrast = 2.6)
        assertTrue("confidence $c", c >= Tempo.TRUSTED)
    }

    @Test
    fun `a grid that barely holds is not trusted`() {
        val c = TempoTracker.confidence(steadiness = 0.2, driftMs = 55.0, beats = 40, contrast = 1.05)
        assertTrue("confidence $c", c < Tempo.TRUSTED)
    }

    @Test
    fun `too few beats is no confidence at all`() {
        assertEquals(0f, TempoTracker.confidence(1.0, 0.0, beats = 7, contrast = 4.0), 0f)
    }

    @Test
    fun `an untrusted tempo is shown with a tilde and a trusted one plainly`() {
        val sure = Tempo(128.0, 0.1, confidence = 0.8f, beats = 40, steadiness = 0.9, driftMs = 5.0)
        val unsure = sure.copy(confidence = 0.2f)
        assertEquals("128", sure.bpmText)
        assertEquals("~128", unsure.bpmText)
        assertTrue(sure.trusted)
        assertFalse(unsure.trusted)
    }

    @Test
    fun `44 point 1 kHz is halved to the analysis rate`() {
        val mono = FloatArray(PulseAnalyzer.SAMPLE_RATE) { i -> sin(2 * PI * 440.0 * i / PulseAnalyzer.SAMPLE_RATE).toFloat() }
        val down = TempoTracker.toAnalysisRate(mono)
        assertTrue(down.size in 22_000..22_100)
        assertEquals("a sine keeps its amplitude", 1.0, down.maxOf { kotlin.math.abs(it) }.toDouble(), 0.05)
    }

    @Test
    fun `too little sound has no tempo`() {
        assertNull(TempoTracker.analyse(FloatArray(PulseAnalyzer.SAMPLE_RATE)))
    }

    @Test
    fun `a click track at 120 BPM is found and believed`() {
        val rate = PulseAnalyzer.SAMPLE_RATE
        val seconds = 10
        val audio = FloatArray(rate * seconds)
        val random = Random(7)
        val period = rate / 2 // 120 BPM
        for (beat in 0 until seconds * 2) {
            val at = beat * period
            val decay = (0.04 * rate).toInt()
            for (i in 0 until decay) {
                if (at + i >= audio.size) break
                val env = exp(-6.0 * i / decay)
                audio[at + i] = (0.7 * env * sin(2 * PI * 90.0 * i / rate)).toFloat() + (0.3 * env * (random.nextDouble() - 0.5)).toFloat()
            }
        }
        val tempo = TempoTracker.analyse(audio)
        assertNotNull(tempo)
        tempo!!
        assertEquals(120.0, tempo.bpm, 4.0)
        assertTrue("confidence ${tempo.confidence}", tempo.trusted)
    }
}
