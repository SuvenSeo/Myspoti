package com.music.spotui.di

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin

/** The crossfeed's maths against known values, and the stage's stream handling. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class CrossfeedTest {
    private val rate = 44_100

    // ── The maths ──

    @Test fun theHeadShadowIsAButterworthLowPassAt700Hz() {
        val b = CrossfeedMath.lowPass(rate)
        // Unity at the bass, -3 dB at the corner, 12 dB an octave plus higher.
        assertEquals(1.0, CrossfeedMath.magnitude(b, 20f, rate), 0.001)
        assertEquals(0.7071, CrossfeedMath.magnitude(b, CrossfeedMath.CUTOFF_HZ, rate), 0.0005)
        // 12.3 dB down at twice the corner (the bilinear's own value, 0.2414, not the analog 0.2425).
        assertEquals(0.2414, CrossfeedMath.magnitude(b, 2 * CrossfeedMath.CUTOFF_HZ, rate), 0.001)
    }

    @Test fun theDelayIsTheInterauralTimeDifferenceInSamples() {
        // 270 µs: 13 samples at 48 kHz, 12 at 44.1 kHz, 6 at 22.05 kHz.
        assertEquals(13, CrossfeedMath.delaySamples(48_000))
        assertEquals(12, CrossfeedMath.delaySamples(44_100))
        assertEquals(6, CrossfeedMath.delaySamples(22_050))
        assertEquals(1, CrossfeedMath.delaySamples(100))
    }

    @Test fun theBlendRunsFromSilenceToSixDecibels() {
        assertEquals(0f, CrossfeedMath.crossGain(0f), 0f)
        assertEquals(0.25f, CrossfeedMath.crossGain(0.5f), 1e-6f)
        assertEquals(CrossfeedMath.MAX_CROSS, CrossfeedMath.crossGain(1f), 0f)
        // A strength past 1 is the strongest blend, not more.
        assertEquals(CrossfeedMath.MAX_CROSS, CrossfeedMath.crossGain(4f), 0f)
    }

    @Test fun aCentreSoundKeepsItsLevelAtTheBass() {
        // The direct and the cross paths add up to one where they are in phase.
        val cross = CrossfeedMath.crossGain(1f)
        assertEquals(1f, CrossfeedMath.directGain(cross) * (1f + cross), 1e-6f)
        assertEquals(2f / 3f, CrossfeedMath.directGain(cross), 1e-6f)
    }

    // ── The stage ──

    private fun processor(strength: Float?, encoding: Int = C.ENCODING_PCM_16BIT) =
        CrossfeedProcessor { strength }.also {
            it.configure(AudioProcessor.AudioFormat(rate, 2, encoding))
            it.flush()
        }

    private fun run(p: CrossfeedProcessor, input: ShortArray): ShortArray {
        val out = ArrayList<Short>(input.size)
        var at = 0
        while (at < input.size) {
            val n = minOf(4096 * 2, input.size - at)
            val buf = ByteBuffer.allocateDirect(n * 2).order(ByteOrder.nativeOrder())
            for (i in 0 until n) buf.putShort(input[at + i])
            buf.flip()
            p.queueInput(buf)
            assertFalse("all input consumed", buf.hasRemaining())
            val o = p.output
            while (o.hasRemaining()) out += o.short
            at += n
        }
        return out.toShortArray()
    }

    private fun noise(n: Int): ShortArray {
        val r = java.util.Random(11)
        return ShortArray(n) { (r.nextInt(65536) - 32768).toShort() }
    }

    private fun rms(s: ShortArray, fromFrame: Int, channels: Int = 2): Double {
        var sum = 0.0
        var n = 0
        for (i in fromFrame * channels until s.size) { sum += s[i].toDouble() * s[i]; n++ }
        return Math.sqrt(sum / n)
    }

    private fun channelRms(s: ShortArray, channel: Int, fromFrame: Int): Double {
        var sum = 0.0
        var n = 0
        var i = fromFrame * 2 + channel
        while (i < s.size) { sum += s[i].toDouble() * s[i]; n++; i += 2 }
        return Math.sqrt(sum / n)
    }

    private fun tone(hz: Double, amplitude: Double, frames: Int, lOnly: Boolean = false): ShortArray =
        ShortArray(frames * 2) { i ->
            val frame = i / 2
            val left = (amplitude * 32767 * sin(2 * PI * hz * frame / rate)).roundToInt().toShort()
            if (i % 2 == 0) left else if (lOnly) 0 else left
        }

    @Test fun offIsAnExactCopy() {
        val input = noise(2 * 20_000)
        assertArrayEquals(input, run(processor(null), input))
        assertArrayEquals(input, run(processor(0f), input))
    }

    @Test fun floatOffIsAnExactCopy() {
        val p = processor(null, encoding = C.ENCODING_PCM_FLOAT)
        val r = java.util.Random(5)
        val values = FloatArray(2000) { r.nextFloat() * 2 - 1 }
        val buf = ByteBuffer.allocateDirect(4 * values.size).order(ByteOrder.nativeOrder())
        values.forEach(buf::putFloat); buf.flip()
        p.queueInput(buf)
        val o = p.output
        val back = FloatArray(values.size) { o.float }
        assertArrayEquals(values, back, 0f)
    }

    @Test fun aCentredToneKeepsItsLevel() {
        val input = tone(200.0, 0.5, 44_100)
        val out = run(processor(1f), input)
        val before = rms(input, 2_000)
        val after = rms(out, 22_050)
        // Within a decibel: the two paths cover each other where their phases differ by a few degrees.
        assertTrue("level changed by ${20 * log10(after / before)} dB", abs(20 * log10(after / before)) < 1.0)
    }

    @Test fun aHardLeftToneReachesTheRightEar() {
        val input = tone(200.0, 0.4, 44_100, lOnly = true)
        val out = run(processor(1f), input)
        val rightBefore = channelRms(input, 1, 0)
        val rightAfter = channelRms(out, 1, 22_050)
        assertEquals(0.0, rightBefore, 1.0)
        // direct (1/1.5) × blend (0.5) × the low pass's gain at 200 Hz (0.96) of 0.4.
        val expected = 0.4 * 32767 * (1.0 / 1.5) * 0.5 * 0.96 / Math.sqrt(2.0)
        assertEquals(expected, rightAfter, expected * 0.08)
        // The left ear keeps almost all of its own channel.
        assertTrue(channelRms(out, 0, 22_050) > 0.6 * 0.4 * 32767 / Math.sqrt(2.0))
    }

    @Test fun theStereoImageStaysSymmetrical() {
        val input = tone(1000.0, 0.3, 22_050)
        val out = run(processor(0.6f), input)
        assertEquals(channelRms(out, 0, 11_000), channelRms(out, 1, 11_000), 1.0)
    }

    @Test fun aFullScaleToneDoesNotClip() {
        val values = FloatArray(44_100 * 2) { i -> (0.99 * sin(2 * PI * 60.0 * (i / 2) / rate)).toFloat() }
        val p = processor(1f, encoding = C.ENCODING_PCM_FLOAT)
        var peak = 0f
        var at = 0
        while (at < values.size) {
            val n = minOf(4096 * 2, values.size - at)
            val buf = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder())
            for (i in at until at + n) buf.putFloat(values[i])
            buf.flip()
            p.queueInput(buf)
            val o = p.output
            while (o.hasRemaining()) peak = maxOf(peak, abs(o.float))
            at += n
        }
        // The blend is normalised: a mono tone cannot come out above what went in.
        assertTrue("peak $peak", peak <= 0.99f + 0.0005f)
    }
}
