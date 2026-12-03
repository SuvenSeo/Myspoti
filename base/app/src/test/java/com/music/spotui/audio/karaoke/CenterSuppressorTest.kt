package com.music.spotui.audio.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class CenterSuppressorTest {
    private val rate = 44_100
    private val frames = 44_100
    private val warmUp = 4_096

    private fun tone(hz: Double, amplitude: Float = 0.5f): FloatArray =
        FloatArray(frames) { i -> (amplitude * sin(2.0 * PI * hz * i / rate)).toFloat() }

    private fun rms(samples: FloatArray, from: Int = warmUp): Double {
        var sum = 0.0
        for (i in from until samples.size) sum += samples[i].toDouble() * samples[i]
        return sqrt(sum / (samples.size - from))
    }

    @Test
    fun centredVoiceIsRemoved() {
        val left = tone(2_000.0)
        val right = left.copyOf()
        val before = rms(left)
        CenterSuppressor(rate).process(left, right, frames, 0.9f)
        assertTrue("centred tone should drop hard, was ${rms(left) / before}", rms(left) / before < 0.25)
    }

    @Test
    fun centredBassSurvives() {
        val left = tone(50.0)
        val right = left.copyOf()
        val before = rms(left)
        CenterSuppressor(rate).process(left, right, frames, 1f)
        assertTrue("centred bass should stay, was ${rms(left) / before}", rms(left) / before > 0.9)
    }

    @Test
    fun hardPannedToneSurvives() {
        val left = tone(2_000.0)
        val right = FloatArray(frames)
        val before = rms(left)
        CenterSuppressor(rate).process(left, right, frames, 1f)
        assertTrue("a hard-panned tone must stay, was ${rms(left) / before}", rms(left) / before > 0.35)
        assertTrue("and must stay in both channels", rms(right) > 0.01)
    }

    @Test
    fun hardPannedBassSurvives() {
        val left = tone(50.0)
        val right = FloatArray(frames)
        val before = rms(left)
        CenterSuppressor(rate).process(left, right, frames, 1f)
        assertTrue("hard-panned bass should stay, was ${rms(left) / before}", rms(left) / before > 0.45)
    }

    @Test
    fun zeroAmountLeavesTheSignalAlone() {
        val left = tone(440.0)
        val right = tone(660.0)
        val l = left.copyOf()
        val r = right.copyOf()
        CenterSuppressor(rate).process(left, right, frames, 0f)
        assertTrue(left.contentEquals(l))
        assertTrue(right.contentEquals(r))
    }

    @Test
    fun amountAboveOneIsTreatedAsOne() {
        val a = tone(2_000.0)
        val b = a.copyOf()
        val c = a.copyOf()
        val d = a.copyOf()
        CenterSuppressor(rate).process(a, b, frames, 1f)
        CenterSuppressor(rate).process(c, d, frames, 5f)
        assertTrue(a.contentEquals(c))
        assertTrue(b.contentEquals(d))
    }

    @Test
    fun theStageAddsNoLatency() {
        val left = FloatArray(frames)
        val right = FloatArray(frames)
        left[0] = 1f
        CenterSuppressor(rate).process(left, right, frames, 1f)
        assertTrue("the dry sample must come out at its own place", abs(left[0]) > 0.1f)
    }

    @Test
    fun aCentredSignalStaysCentred() {
        val left = tone(2_000.0)
        val right = left.copyOf()
        CenterSuppressor(rate).process(left, right, frames, 0.8f)
        for (i in 0 until frames) {
            assertEquals("both channels are treated alike", left[i], right[i], 1e-6f)
        }
    }
}
