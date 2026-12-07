package com.music.spotui.audio.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.sin
import kotlin.random.Random

class PitchDetectorTest {
    private val rate = PitchDetector.SAMPLE_RATE

    /** Frames of a sine at [hz], 40 ms at [amp], with [noise] of white noise added on top. */
    private fun sine(hz: Double, amp: Double = 0.3, noise: Double = 0.0, seed: Int = 1): FloatArray {
        val random = Random(seed)
        return FloatArray(PitchDetector.FRAME_SAMPLES) { i ->
            val clean = amp * sin(2 * PI * hz * i / rate)
            (clean + noise * (random.nextDouble() * 2 - 1)).toFloat()
        }
    }

    private fun cents(measured: Double, expected: Double): Double = 1200 * log2(measured / expected)

    @Test
    fun findsThePitchOfAPureSine() {
        for (hz in listOf(110.0, 146.83, 220.0, 440.0, 659.26, 880.0)) {
            val frame = PitchDetector.detect(sine(hz))
            assertNotNull("no pitch for $hz Hz", frame)
            assertTrue(
                "expected $hz Hz, heard ${frame!!.hz}",
                abs(cents(frame.hz, hz)) < 10.0,
            )
            assertTrue("clarity of a pure sine: ${frame.clarity}", frame.clarity > 0.9)
        }
    }

    @Test
    fun coversTheEdgesOfTheVocalRange() {
        val low = PitchDetector.detect(sine(72.0)) ?: error("no pitch at the bottom of the range")
        assertTrue("72 Hz read as ${low.hz}", abs(cents(low.hz, 72.0)) < 30.0)
        val high = PitchDetector.detect(sine(950.0)) ?: error("no pitch at the top of the range")
        assertTrue("950 Hz read as ${high.hz}", abs(cents(high.hz, 950.0)) < 30.0)
    }

    @Test
    fun keepsTheFundamentalRatherThanAHarmonic() {
        // Two harmonics: the second is louder, which is where a plain autocorrelation picks an octave up.
        val random = Random(3)
        val frame = FloatArray(PitchDetector.FRAME_SAMPLES) { i ->
            val t = 2 * PI * 196.0 * i / rate
            (0.1 * sin(t) + 0.25 * sin(2 * t) + 0.02 * (random.nextDouble() * 2 - 1)).toFloat()
        }
        val pitch = PitchDetector.detect(frame) ?: error("no pitch for a voiced frame")
        assertTrue("heard ${pitch.hz}, wanted 196", abs(cents(pitch.hz, 196.0)) < 20.0)
    }

    @Test
    fun hearsThroughNoise() {
        val frame = PitchDetector.detect(sine(220.0, amp = 0.25, noise = 0.08, seed = 7))
        assertNotNull(frame)
        assertTrue("noisy 220 Hz read as ${frame!!.hz}", abs(cents(frame.hz, 220.0)) < 50.0)
        assertTrue("clarity in noise should drop below a pure tone: ${frame.clarity}", frame.clarity < 0.99)
    }

    @Test
    fun refusesWhiteNoise() {
        for (seed in 11..20) {
            assertNull("seed $seed came back as a pitch", PitchDetector.detect(sine(0.0, amp = 0.0, noise = 0.25, seed = seed)))
        }
    }

    @Test
    fun refusesSilenceAndTheRoom() {
        assertNull(PitchDetector.detect(FloatArray(PitchDetector.FRAME_SAMPLES)))
        // A whisper of a hum: under the silence floor, so nothing is scored as a held note.
        assertNull(PitchDetector.detect(sine(200.0, amp = 0.0015)))
        assertNull(PitchDetector.detect(FloatArray(8)))
    }
}
