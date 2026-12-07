package com.music.spotui.audio.karaoke

import kotlin.math.sqrt

/**
 * One frame's estimate: the fundamental in Hz and how periodic it was (YIN's 1 − aperiodicity,
 * 0..1). A frame of pure noise comes back null rather than as a low-clarity pitch, so the scorer
 * can tell "not singing" from "singing badly".
 */
data class PitchFrame(val hz: Double, val clarity: Double)

/**
 * YIN on 40 ms frames of the microphone's 16 kHz mono stream: the same pitch step the app's own
 * karaoke stage needs, with nothing bundled and no library. The cumulative mean normalised
 * difference takes the place of an autocorrelation peak so an octave is not picked by a strong
 * harmonic, and the first dip under [THRESHOLD] is refined parabolically, which is worth a few
 * cents on the frames that matter.
 *
 * It is deliberately tiny: a frame costs about 100 k multiply-adds, so 25 frames a second are a
 * fraction of one core. Below [MIN_HZ] (a man's low chest voice) and above [MAX_HZ] (a soprano's
 * top note) it does not look — a vocal that leaves that band is out of the stage's reach.
 */
object PitchDetector {
    const val SAMPLE_RATE = 16_000

    /** 40 ms: two periods of the lowest tracked note, enough for YIN's half-window to be honest. */
    const val FRAME_SAMPLES = 640

    const val MIN_HZ = 70.0
    const val MAX_HZ = 1_000.0

    /** The first dip below this is the period of the frame; above it the frame is not periodic enough. */
    const val THRESHOLD = 0.15

    /** Quieter than this RMS (about −48 dBFS) the frame is the room, not a voice. */
    const val SILENCE_RMS = 0.004

    /** The deepest dip still called a pitch when nothing crossed [THRESHOLD]. */
    private const val FALLBACK_DIP = 0.35

    /** The pitch of [frame] (mono floats in −1..1), or null when it is silent or unpitched. */
    fun detect(frame: FloatArray, sampleRate: Int = SAMPLE_RATE): PitchFrame? {
        val n = frame.size
        val window = n / 2
        if (window < 32) return null
        val minLag = (sampleRate / MAX_HZ).toInt().coerceAtLeast(2)
        val maxLag = (sampleRate / MIN_HZ).toInt().coerceAtMost(window - 1)
        if (maxLag <= minLag || n < window + maxLag) return null
        if (rms(frame) < SILENCE_RMS) return null

        val difference = DoubleArray(maxLag + 1)
        for (tau in 1..maxLag) {
            var sum = 0.0
            var j = 0
            while (j < window) {
                val delta = frame[j] - frame[j + tau]
                sum += delta * delta
                j++
            }
            difference[tau] = sum
        }

        // d'(tau) = d(tau) / ((1/tau) * sum of d(1..tau)): the difference shrinks with tau on its
        // own, and this takes that out so a minimum is a period and not just a longer lag.
        val normalised = DoubleArray(maxLag + 1) { 1.0 }
        var running = 0.0
        for (tau in 1..maxLag) {
            running += difference[tau]
            normalised[tau] = if (running <= 1e-12) 1.0 else difference[tau] * tau / running
        }

        var dip = -1
        var tau = minLag
        while (tau <= maxLag) {
            if (normalised[tau] < THRESHOLD) {
                while (tau + 1 <= maxLag && normalised[tau + 1] < normalised[tau]) tau++
                dip = tau
                break
            }
            tau++
        }
        if (dip < 0) {
            var best = minLag
            for (t in minLag..maxLag) if (normalised[t] < normalised[best]) best = t
            if (normalised[best] > FALLBACK_DIP) return null
            dip = best
        }

        val left = normalised[(dip - 1).coerceAtLeast(0)]
        val centre = normalised[dip]
        val right = normalised[(dip + 1).coerceAtMost(maxLag)]
        val denominator = 2 * (left - 2 * centre + right)
        val shift = if (denominator == 0.0) 0.0 else ((left - right) / denominator).coerceIn(-0.5, 0.5)
        val period = dip + shift
        if (period <= 0.0) return null
        val hz = sampleRate / period
        if (hz < MIN_HZ * 0.9 || hz > MAX_HZ * 1.1) return null
        return PitchFrame(hz, 1 - centre)
    }

    /** Root-mean-square of [frame], 0..1, for the level the listening indicator follows. */
    fun rms(frame: FloatArray): Double {
        if (frame.isEmpty()) return 0.0
        var sum = 0.0
        for (v in frame) sum += v * v
        return sqrt(sum / frame.size)
    }
}
