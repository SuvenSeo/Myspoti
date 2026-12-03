package com.music.spotui.audio.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class PulseAnalyzerTest {

    private val rate = PulseAnalyzer.SAMPLE_RATE
    private val n = PulseAnalyzer.FFT_SIZE

    private fun sine(hz: Double, amplitude: Double = 0.5, from: Int = 0): FloatArray =
        FloatArray(n) { i -> (amplitude * sin(2 * PI * hz * (i + from) / rate)).toFloat() }

    private fun silence() = FloatArray(n)

    private fun loudestBand(frame: PulseFrame): Int =
        frame.bands.indices.maxByOrNull { frame.bands[it] } ?: 0

    @Test
    fun `band edges rise and stay inside the spectrum`() {
        val a = PulseAnalyzer()
        assertEquals(PulseAnalyzer.BANDS + 1, a.bandEdges.size)
        for (i in 1 until a.bandEdges.size) assertTrue("edge $i ${a.bandEdges[i]}", a.bandEdges[i] > a.bandEdges[i - 1])
        assertTrue(a.bandEdges.first() >= 1)
        assertTrue(a.bandEdges.last() <= n / 2)
    }

    @Test
    fun `band centres run from the bass to the treble`() {
        val a = PulseAnalyzer()
        assertTrue(a.bandHz(0) < 120.0)
        assertTrue(a.bandHz(PulseAnalyzer.BANDS - 1) > 6_000.0)
        for (i in 1 until PulseAnalyzer.BANDS) assertTrue(a.bandHz(i) > a.bandHz(i - 1))
    }

    @Test
    fun `a 1 kHz tone lands in the band that contains 1 kHz`() {
        val a = PulseAnalyzer()
        val frame = a.analyse(sine(1_000.0))
        val band = loudestBand(frame)
        assertTrue("band $band at ${a.bandHz(band)} Hz", 800.0 < a.bandHz(band) && a.bandHz(band) < 1_600.0)
    }

    @Test
    fun `a 60 Hz tone peaks in the lowest band`() {
        val a = PulseAnalyzer()
        assertEquals(0, loudestBand(a.analyse(sine(60.0))))
    }

    @Test
    fun `a 6 kHz tone is far above a 1 kHz one in the band scale`() {
        val a = PulseAnalyzer()
        val low = loudestBand(a.analyse(sine(1_000.0)))
        val high = loudestBand(a.analyse(sine(6_000.0)))
        assertTrue("low $low high $high", high > low + 1)
    }

    @Test
    fun `silence reads as nothing at all`() {
        val frame = PulseAnalyzer().analyse(silence())
        assertEquals(0f, frame.level, 0f)
        assertTrue(frame.bands.all { it == 0f })
        assertEquals(0f, frame.flux, 0f)
    }

    @Test
    fun `a full-scale sine reads near the top of the scale`() {
        val a = PulseAnalyzer()
        a.analyse(sine(1_000.0, amplitude = 1.0))
        // A full-scale sine is −3 dB RMS: three decibels under the 0 dB top of the scale.
        assertEquals(-3.0, a.lastLevelDb(), 0.3)
        assertTrue(a.lastLevelDb() > PulseAnalyzer.FLOOR_DB + 60)
    }

    @Test
    fun `half amplitude is about six decibels down`() {
        val a = PulseAnalyzer()
        val loud = a.analyse(sine(440.0, amplitude = 1.0)).level
        val half = a.analyse(sine(440.0, amplitude = 0.5)).level
        // 6 dB is 6/75 of the 0..1 scale.
        assertEquals(loud - half, 6f / 75f, 0.02f)
    }

    @Test
    fun `push yields one frame per hop after the first window`() {
        val a = PulseAnalyzer()
        val frames = ArrayList<PulseFrame>()
        frames += a.push(FloatArray(n))
        assertEquals(1, frames.size)
        frames += a.push(FloatArray(PulseAnalyzer.HOP - 1))
        assertEquals(1, frames.size)
        frames += a.push(FloatArray(1))
        assertEquals(2, frames.size)
        frames += a.push(FloatArray(PulseAnalyzer.HOP * 3))
        assertEquals(5, frames.size)
        assertEquals(listOf(0L, 1L, 2L, 3L, 4L), frames.map { it.index })
    }

    @Test
    fun `flux jumps at an onset and settles on a steady tone`() {
        val a = PulseAnalyzer()
        assertEquals(0f, a.analyse(silence()).flux, 0f)
        val onset = a.analyse(sine(1_000.0))
        assertTrue("onset flux ${onset.flux}", onset.flux > 0.3f)
        val steady = a.analyse(sine(1_000.0))
        assertTrue("steady flux ${steady.flux}", steady.flux < 0.02f)
    }

    @Test
    fun `a timbre change is heard as flux, a level change of the same tone less so`() {
        val a = PulseAnalyzer()
        a.analyse(sine(300.0, amplitude = 0.6))
        val recall = a.analyse(sine(300.0, amplitude = 0.7))
        a.analyse(sine(300.0, amplitude = 0.6))
        val change = a.analyse(sine(3_000.0, amplitude = 0.6))
        assertTrue("change ${change.flux} vs recall ${recall.flux}", change.flux > recall.flux * 3)
    }

    @Test
    fun `the analyser refuses sizes it cannot transform`() {
        val bad = runCatching { PulseAnalyzer(fftSize = 1000) }.isFailure
        assertTrue(bad)
    }
}
