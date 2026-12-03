package com.music.spotui.audio.capture

import app.myspoti.automix.Fft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * One analysis frame of the sound being played: the level, the energy of [PulseAnalyzer.BANDS]
 * log-spaced bands and the spectral flux (how much the sound changed since the frame before).
 * Levels are 0..1 with 0 at [PulseAnalyzer.FLOOR_DB] and 1 at a full-scale sine, ready for a
 * visualiser.
 */
class PulseFrame(
    val index: Long,
    val level: Float,
    val bands: FloatArray,
    val flux: Float,
)

/**
 * The FFT behind Show mode: a 2048-point transform at a ~10 ms hop (44.1 kHz, 441 samples),
 * Hann-windowed, into band energies and spectral flux.
 *
 * [analyse] takes one window; [push] keeps a sliding window for callers that feed samples in
 * chunks. Both run on the caller's thread: this class owns the arithmetic only, which is what the
 * unit tests exercise without a device. The transform is [app.myspoti.automix.Fft], the one AutoMix
 * analyses songs with.
 */
class PulseAnalyzer(
    private val sampleRate: Int = SAMPLE_RATE,
    private val fftSize: Int = FFT_SIZE,
    private val hop: Int = HOP,
) {
    init {
        require(sampleRate > 0) { "sampleRate $sampleRate" }
        require(fftSize >= 64 && fftSize and (fftSize - 1) == 0) { "fftSize $fftSize" }
        require(hop in 1..fftSize) { "hop $hop" }
    }

    private val fft = Fft(fftSize)
    private val window = DoubleArray(fftSize) { 0.5 - 0.5 * cos(2 * PI * it / fftSize) }
    private val binHz = sampleRate.toDouble() / fftSize

    /** Edges of the bands in bins, [BANDS] + 1 rising values: 40 Hz to 16 kHz, log-spaced. */
    val bandEdges: IntArray = run {
        val top = minOf(fftSize / 2, (16_000.0 / binHz).roundToInt())
        val edges = IntArray(BANDS + 1) { i ->
            val hz = LOW_HZ * (16_000.0 / LOW_HZ).pow(i.toDouble() / BANDS)
            (hz / binHz).roundToInt().coerceIn(1, top)
        }
        for (i in 1..BANDS) if (edges[i] <= edges[i - 1]) edges[i] = minOf(edges[i - 1] + 1, top)
        edges
    }

    /** Centre frequency of a band, for a legend or a test. */
    fun bandHz(band: Int): Double = (bandEdges[band] + bandEdges[band + 1]) / 2.0 * binHz

    /** A full-scale sine in one band reads 0 dB: the Hann window sums to n/2, halved one-sided. */
    private val powerNorm = (fftSize / 4.0).pow(2)

    private val scratch = DoubleArray(fftSize)
    private val re = DoubleArray(fftSize)
    private val im = DoubleArray(fftSize)
    private val mag = DoubleArray(fftSize / 2 + 1)
    private val previous = DoubleArray(BANDS) { NO_ENERGY }

    private val slide = FloatArray(fftSize)
    private var filled = 0
    private var produced = 0L
    private var lastLevelDb = FLOOR_DB

    /** One frame from a full window (its first [fftSize] samples). */
    fun analyse(window: FloatArray): PulseFrame {
        for (i in 0 until fftSize) scratch[i] = if (i < window.size) window[i].toDouble() else 0.0
        return frame(scratch, produced++)
    }

    /**
     * Feeds [count] mono samples and returns the frames they completed (none, or one every [hop]
     * samples). The first frame completes once [fftSize] samples are in.
     */
    fun push(mono: FloatArray, count: Int = mono.size): List<PulseFrame> {
        val out = ArrayList<PulseFrame>(2)
        var at = 0
        val n = minOf(count, mono.size)
        while (at < n) {
            val take = minOf(n - at, fftSize - filled)
            System.arraycopy(mono, at, slide, filled, take)
            filled += take
            at += take
            if (filled == fftSize) {
                for (i in 0 until fftSize) scratch[i] = slide[i].toDouble()
                out += frame(scratch, produced++)
                // Slide by one hop: the window overlaps itself by fftSize − hop.
                System.arraycopy(slide, hop, slide, 0, fftSize - hop)
                filled = fftSize - hop
            }
        }
        return out
    }

    private fun frame(samples: DoubleArray, index: Long): PulseFrame {
        var energy = 0.0
        for (i in 0 until fftSize) {
            val sample = samples[i]
            energy += sample * sample
            scratch[i] = sample * window[i]
        }
        fft.magnitudes(scratch, mag, re, im)

        val bands = FloatArray(BANDS)
        var flux = 0.0
        for (b in 0 until BANDS) {
            var power = 0.0
            for (k in bandEdges[b] until bandEdges[b + 1]) power += mag[k] * mag[k]
            val db = 10 * log10(power / powerNorm + 1e-12)
            bands[b] = normalise(db)
            // Kept continuous below the floor: a band clamped the moment it crosses the floor
            // would look like an onset every time a quiet hi-hat enters.
            val log = maxOf(db, NO_ENERGY)
            val rise = log - previous[b]
            if (rise > 0) flux += rise
            previous[b] = log
        }

        // Time-domain level: RMS of the window, in dB. A full-scale sine is −3 dB, so a mix that
        // clips only just reaches 1.
        val rms = sqrt(energy / fftSize)
        lastLevelDb = 20 * log10(rms + 1e-9)
        val level = normalise(lastLevelDb)

        return PulseFrame(
            index = index,
            level = level,
            bands = bands,
            // The first frame has nothing to compare with: no attack is drawn out of nothing.
            flux = if (index == 0L) 0f else (flux / (BANDS * FLUX_REFERENCE_DB)).toFloat().coerceIn(0f, 1f),
        )
    }

    private fun normalise(db: Double): Float = ((db - FLOOR_DB) / -FLOOR_DB).toFloat().coerceIn(0f, 1f)

    /** The last frame's level in dB, for a log line; [FLOOR_DB] before the first frame. */
    fun lastLevelDb(): Double = lastLevelDb

    companion object {
        const val SAMPLE_RATE = 44_100
        const val FFT_SIZE = 2048
        const val HOP = 441
        const val BANDS = 8
        const val LOW_HZ = 40.0
        /** Everything under this reads as nothing: below the noise of a phone's own output. */
        const val FLOOR_DB = -75.0
        /** Band rise, in dB per band, that counts as a full-scale flux. */
        const val FLUX_REFERENCE_DB = 24.0
        /** The lowest a band's log energy is held at, so below-floor bands still change smoothly. */
        private const val NO_ENERGY = -120.0
    }
}
