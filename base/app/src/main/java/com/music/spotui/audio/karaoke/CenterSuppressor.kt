package com.music.spotui.audio.karaoke

import kotlin.math.cos
import kotlin.math.sin

/**
 * The vocal fader's centre suppression: what is the same in both channels (a voice mixed to the
 * middle) is taken down, what differs (anything panned away from it) is left alone.
 *
 * The centre is the sum of the two channels, run through a fourth-order Butterworth high-pass at
 * [GATE_HZ] and subtracted from both channels at [amount]. The gate is what keeps the bass: a
 * kick and a bass line are centred too, and left in place they keep the song on its feet. Above
 * the gate the centre goes; below it the centre is barely touched.
 *
 * No delay line is used, and none is needed: the same filtered centre is subtracted from both
 * channels, so the two stay in step with each other whatever the filter's own group delay is and
 * the subtraction cannot comb one channel against the other. What the filter does colour is the
 * band around the gate, and it colours it by a couple of dB as its phase turns over — heard as a
 * little more bass rather than as a hole, which is the trade every centre canceller makes.
 *
 * This is a filter, not a stem: a centred voice is turned down, not lifted out, and everything
 * else the middle holds (a centred kick, a mono reverb) goes with it above the gate.
 */
class CenterSuppressor(sampleRate: Int) {
    private val rate = sampleRate.coerceAtLeast(8_000)
    private val biquad = FloatArray(SECTIONS * 5)
    private val x1 = FloatArray(SECTIONS)
    private val x2 = FloatArray(SECTIONS)
    private val y1 = FloatArray(SECTIONS)
    private val y2 = FloatArray(SECTIONS)

    init {
        design()
    }

    /** The fourth-order Butterworth high-pass as two biquads (Q = 0.5412 and 1.3065). */
    private fun design() {
        val q = floatArrayOf(0.5412f, 1.3065f)
        val w0 = 2.0 * Math.PI * GATE_HZ / rate
        val cosine = cos(w0)
        val sine = sin(w0)
        for (s in 0 until SECTIONS) {
            val alpha = sine / (2.0 * q[s])
            val a0 = 1.0 + alpha
            val b0 = (1.0 + cosine) / 2.0
            val b1 = -(1.0 + cosine)
            val b2 = (1.0 + cosine) / 2.0
            val a1 = -2.0 * cosine
            val a2 = 1.0 - alpha
            biquad[s * 5] = (b0 / a0).toFloat()
            biquad[s * 5 + 1] = (b1 / a0).toFloat()
            biquad[s * 5 + 2] = (b2 / a0).toFloat()
            biquad[s * 5 + 3] = (a1 / a0).toFloat()
            biquad[s * 5 + 4] = (a2 / a0).toFloat()
        }
    }

    /** Forget the filters' memory: a seek, a new stream. */
    fun reset() {
        x1.fill(0f); x2.fill(0f); y1.fill(0f); y2.fill(0f)
    }

    /**
     * Takes [frames] samples of [left] and [right] in place. [amount] 0 leaves them exactly as
     * they were; 1 removes the centre as far as the gate allows.
     */
    fun process(left: FloatArray, right: FloatArray, frames: Int, amount: Float) {
        val taken = if (amount.isNaN()) 0f else amount.coerceIn(0f, MAX_AMOUNT)
        if (taken <= 0f) return
        for (n in 0 until frames) {
            var v = (left[n] + right[n]) * 0.5f
            for (s in 0 until SECTIONS) {
                val b0 = biquad[s * 5]
                val b1 = biquad[s * 5 + 1]
                val b2 = biquad[s * 5 + 2]
                val a1 = biquad[s * 5 + 3]
                val a2 = biquad[s * 5 + 4]
                val y = b0 * v + b1 * x1[s] + b2 * x2[s] - a1 * y1[s] - a2 * y2[s]
                x2[s] = x1[s]
                x1[s] = v
                y2[s] = y1[s]
                y1[s] = y
                v = y
            }
            left[n] -= taken * v
            right[n] -= taken * v
        }
    }

    companion object {
        /** The quietest setting the fader offers: enough to hear the voice step back without hollowing the song. */
        const val MIN_AMOUNT = 0.6f
        const val MAX_AMOUNT = 1f
        const val DEFAULT_AMOUNT = 0.85f

        /** What of the centre stays: below this the bass is not touched, above it the centre goes. */
        const val GATE_HZ = 130f

        private const val SECTIONS = 2
    }
}
