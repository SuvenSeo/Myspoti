package com.music.spotui.audio.capture

import app.myspoti.automix.BeatTracker
import app.myspoti.automix.Features
import app.myspoti.automix.Grid

/**
 * The tempo the sound is at, its phase and how much the analysis believes itself.
 *
 * [confidence] is 0..1 and [trusted] is the one place that decides whether the UI may print the
 * number as a fact: a phone playing something with no steady beat (speech, a fade, a pad) still
 * fits a grid to the noise, and a BPM shown as certain would be a lie.
 */
data class Tempo(
    val bpm: Double,
    val phaseSec: Double,
    val confidence: Float,
    val beats: Int,
    val steadiness: Double,
    val driftMs: Double,
) {
    val trusted get() = confidence >= TRUSTED

    /** Whole beats per minute, rounded, for display next to a confidence mark. */
    val bpmText get() = if (trusted) "%.0f".format(java.util.Locale.ROOT, bpm) else "~%.0f".format(java.util.Locale.ROOT, bpm)

    companion object {
        /** Below this nothing is shown as the tempo; the analyser still tracks it. */
        const val TRUSTED = 0.55f
    }
}

/**
 * Tempo from the captured sound, on AutoMix's own feature extraction ([Features]) and beat
 * tracker ([BeatTracker]): the same code that decides where a song's beats are decides where the
 * live sound's are. Nothing new was written for the analysis itself, only for the confidence.
 */
object TempoTracker {
    /** Samples the automix features are built at (Features.RATE). */
    const val RATE = Features.RATE

    /** The shortest run of sound worth a tempo: a tempo needs several bars to be believed. */
    const val MIN_SECONDS = 4.0

    /**
     * Downmixes [mono] at [sourceRate] to [RATE] mono, averaging each pair of samples when the
     * source is 44.1 kHz (a plain drop of every second sample would alias cymbals into the bass).
     */
    fun toAnalysisRate(mono: FloatArray, sourceRate: Int = PulseAnalyzer.SAMPLE_RATE): FloatArray {
        if (sourceRate == RATE) return mono.copyOf()
        val ratio = sourceRate.toDouble() / RATE
        val out = FloatArray((mono.size / ratio).toInt().coerceAtLeast(1))
        for (i in out.indices) {
            val from = i * ratio
            val to = minOf((i + 1) * ratio, mono.size.toDouble())
            var sum = 0.0
            var at = from
            var n = 0
            while (at < to) { sum += mono[at.toInt()]; at += 1.0; n++ }
            out[i] = (sum / n.coerceAtLeast(1)).toFloat()
        }
        return out
    }

    /**
     * The tempo of [mono] (at [sourceRate]), or null when there is too little sound or no beat
     * grid fits it. Runs off the audio thread: it allocates a Features and a few autocorrelation
     * passes over the whole window.
     */
    fun analyse(mono: FloatArray, sourceRate: Int = PulseAnalyzer.SAMPLE_RATE): Tempo? {
        if (mono.size < MIN_SECONDS * sourceRate) return null
        val audio = toAnalysisRate(mono, sourceRate)
        if (audio.size < Features.N * 4) return null
        val features = Features.of(audio, null)
        if (features.frames < 16) return null
        val envelope = BeatTracker.envelope(features)
        val period = BeatTracker.period(envelope, 0, envelope.size)
        val grid = BeatTracker.fit(envelope, 0, envelope.size - 1, period) ?: return null
        return Tempo(
            bpm = grid.bpm,
            phaseSec = grid.first,
            confidence = confidence(grid),
            beats = grid.count,
            steadiness = grid.steadiness,
            driftMs = grid.driftMs,
        )
    }

    /**
     * How much a fitted grid can be believed: mostly how many of its beats sat on an onset
     * (steadiness), then how little the grid drifted, how much louder the beats are than the gaps
     * (contrast) and how many beats there were to judge. A grid on noise scores near zero.
     */
    fun confidence(grid: Grid): Float = confidence(grid.steadiness, grid.driftMs, grid.count, grid.contrast)

    /** The same, from the measured parts, so the gate is testable without a whole song. */
    fun confidence(steadiness: Double, driftMs: Double, beats: Int, contrast: Double): Float {
        if (beats < 8) return 0f
        val steady = steadiness.coerceIn(0.0, 1.0)
        val drift = (1.0 - driftMs / 60.0).coerceIn(0.0, 1.0)
        // Contrast 1 is "as loud off the beat as on it": no beat at all.
        val onBeat = ((contrast - 1.0) / 2.0).coerceIn(0.0, 1.0)
        val enough = (beats / 32.0).coerceIn(0.0, 1.0)
        return (0.45 * steady + 0.25 * drift + 0.2 * onBeat + 0.1 * enough).toFloat().coerceIn(0f, 1f)
    }
}
