package com.music.spotui.data.preferences

import com.music.spotui.di.EqBands
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * AutoEq profiles (github.com/jaakkopasanen/AutoEq) read into the app's ten bands.
 *
 * AutoEq publishes a headphone correction as either a parametric set (peaking and shelf filters,
 * each with a centre, a gain and a Q) or a fixed-band curve (`GraphicEQ:` points, or one gain per
 * band). This app's equalizer is the ten octave bands of [EqBands]; a parametric profile is mapped
 * by evaluating its filters at each band centre and summing their responses, so the mapped curve
 * is what the profile does *at* those frequencies, not a list of filters squeezed into ten slots.
 * Narrow, deep corrections (a resonance at 6.3 kHz with Q 8) cannot be reproduced by an octave
 * band, and the notes say so rather than pretending.
 *
 * The preamp is computed as headroom, never as a boost: the mapped curve's highest band sets the
 * attenuation that keeps it under full scale, so an imported profile cannot clip.
 */
object AutoEq {
    /** One filter of a parametric profile. */
    data class Filter(val type: Type, val hz: Float, val gainDb: Float, val q: Float) {
        enum class Type { PEAK, LOW_SHELF, HIGH_SHELF }
    }

    /** A parametric profile: its filters and the headroom AutoEq printed for them. */
    data class Profile(val preampDb: Float, val filters: List<Filter>, val unsupported: Int = 0)

    /** The ten gains, the preamp that keeps them from clipping, and what the mapping could not do. */
    data class Mapping(val gains: FloatArray, val preamp: Float, val notes: List<String>)

    /** The sample rate AutoEq measures at; the curve is evaluated as the filters were designed. */
    private const val SAMPLE_RATE = 48_000f

    // ── Reading a profile ──

    private val PREAMP = Regex("^\\s*Preamp:\\s*(-?[0-9]+(?:\\.[0-9]+)?)\\s*dB", RegexOption.IGNORE_CASE)
    private val FILTER = Regex("^\\s*Filter\\s*\\d+:\\s*(ON|OFF)\\s+([A-Z_]+)(.*)$", RegexOption.IGNORE_CASE)
    private val FC = Regex("Fc\\s+([0-9]+(?:\\.[0-9]+)?)\\s*Hz", RegexOption.IGNORE_CASE)
    private val GAIN = Regex("Gain\\s+(-?[0-9]+(?:\\.[0-9]+)?)\\s*dB", RegexOption.IGNORE_CASE)
    private val Q = Regex("Q\\s+([0-9]+(?:\\.[0-9]+)?)", RegexOption.IGNORE_CASE)

    /** A parametric profile from its text, or null when it holds no filter this app understands. */
    fun parseParametric(text: String): Profile? {
        var preamp = 0f
        val filters = mutableListOf<Filter>()
        var unsupported = 0
        for (raw in text.lineSequence()) {
            PREAMP.find(raw)?.let { preamp = it.groupValues[1].toFloat(); return@let }
            val m = FILTER.find(raw) ?: continue
            if (m.groupValues[1].equals("OFF", true)) continue
            val type = when (m.groupValues[2].uppercase()) {
                "PK", "PEAK", "PKQ" -> Filter.Type.PEAK
                "LS", "LSC", "LSQ" -> Filter.Type.LOW_SHELF
                "HS", "HSC", "HSQ" -> Filter.Type.HIGH_SHELF
                else -> { unsupported++; continue }
            }
            val rest = m.groupValues[3]
            val hz = FC.find(rest)?.groupValues?.get(1)?.toFloatOrNull()
            val gain = GAIN.find(rest)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
            val q = Q.find(rest)?.groupValues?.get(1)?.toFloatOrNull() ?: 0.707f
            if (hz == null || hz <= 0f) { unsupported++; continue }
            filters += Filter(type, hz, gain, q.takeIf { it > 0f } ?: 0.707f)
        }
        if (filters.isEmpty()) return null
        return Profile(preamp, filters, unsupported)
    }

    /** A fixed-band profile as (Hz, dB) points, from `GraphicEQ:` or one `31 Hz -3.0 dB` per line. */
    fun parseFixedBands(text: String): List<Pair<Float, Float>> {
        val points = mutableListOf<Pair<Float, Float>>()
        val graphic = text.lineSequence().firstOrNull { it.trim().startsWith("GraphicEQ:", true) }
        if (graphic != null) {
            graphic.substringAfter(':').split(';').forEach { part ->
                val bits = part.trim().split(Regex("\\s+"))
                val hz = bits.getOrNull(0)?.toFloatOrNull()
                val db = bits.getOrNull(1)?.toFloatOrNull()
                if (hz != null && db != null && hz > 0f) points += hz to db
            }
        } else {
            val line = Regex("^\\s*([0-9]+(?:\\.[0-9]+)?)\\s*(?:Hz\\s*)?[:\\s]\\s*(-?[0-9]+(?:\\.[0-9]+)?)\\s*dB\\s*$", RegexOption.IGNORE_CASE)
            for (raw in text.lineSequence()) {
                val m = line.find(raw) ?: continue
                val hz = m.groupValues[1].toFloat()
                if (hz > 0f) points += hz to m.groupValues[2].toFloat()
            }
        }
        return points.sortedBy { it.first }
    }

    /** A profile's text mapped onto the ten bands, or null when the text holds neither form. */
    fun parse(text: String): Mapping? {
        if (text.contains("Filter 1:", ignoreCase = true)) parseParametric(text)?.let { return map(it) }
        parseCsv(text)?.let { return it }
        val points = parseFixedBands(text)
        return if (points.size >= 2) mapPoints(points) else null
    }

    // ── CSV: one row per frequency ──

    private val NUMBER = Regex("-?[0-9]+(?:\\.[0-9]+)?")
    private const val DEFAULT_ROW_Q = 1f

    /**
     * A comma (or semicolon, or tab) separated table: the plain `frequency, gain, Q` list a
     * parametric set is often written as, or the CSV AutoEq publishes
     * (`frequency, raw, smoothed, error`, whose `smoothed` column is the correction).
     *
     * A row with a Q is read as a peaking filter, and the set mapped like a parametric profile (the
     * filters summed at each band centre); rows without one are a fixed-band curve, interpolated.
     * A header row naming the columns is read by name, so AutoEq's `smoothed` is taken as the gain
     * and its `error` column is never mistaken for a Q. Text without such a table is null.
     */
    fun parseCsv(text: String): Mapping? {
        val rows = mutableListOf<List<String>>()
        var header: List<String>? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val cells = line.split(',', ';', '\t').map { it.trim().trim('"') }
            if (cells.size < 2) continue
            if (header == null && rows.isEmpty() && cells.none { NUMBER.find(it) != null }) {
                header = cells.map { it.lowercase() }
                continue
            }
            rows += cells
        }
        if (rows.isEmpty()) return null

        fun column(vararg names: String): Int = header?.indexOfFirst { h -> names.any { h == it || h.startsWith(it) } } ?: -1
        val hzCol = column("freq", "hz", "f").takeIf { it >= 0 } ?: 0
        val gainCol = column("gain", "db", "smoothed", "correction").takeIf { it >= 0 } ?: 1
        val qCol = column("q")

        val peaks = mutableListOf<Filter>()
        val points = mutableListOf<Pair<Float, Float>>()
        var anyQ = qCol >= 0
        for (row in rows) {
            val hz = number(row.getOrNull(hzCol)) ?: continue
            val gain = number(row.getOrNull(gainCol)) ?: continue
            if (hz <= 0f) continue
            val q = if (qCol >= 0) number(row.getOrNull(qCol)) else if (header == null && row.size == 3) number(row[2]) else null
            if (q != null) anyQ = true
            peaks += Filter(Filter.Type.PEAK, hz, gain, q?.takeIf { it > 0f } ?: DEFAULT_ROW_Q)
            points += hz to gain
        }
        if (points.size < 2) return null
        return if (anyQ) map(Profile(0f, peaks)) else mapPoints(points)
    }

    /** The first number in [cell], its unit ("dB", "Hz") ignored and its quotes trimmed. */
    private fun number(cell: String?): Float? =
        cell?.let { NUMBER.find(it)?.value?.toFloatOrNull() }

    // ── Mapping onto the ten bands ──

    /** [profile]'s response at each of the app's band centres. */
    fun map(profile: Profile): Mapping {
        val notes = mutableListOf<String>()
        val outside = profile.filters.count { it.hz < EqBands.FREQUENCIES.first() || it.hz > EqBands.FREQUENCIES.last() }
        if (outside > 0) notes += "$outside filter(s) sit outside 31 Hz–16 kHz and are left out"
        if (profile.unsupported > 0) notes += "${profile.unsupported} filter(s) are not a peak or shelf, and are left out"
        val narrow = profile.filters.filter { it.type == Filter.Type.PEAK && it.q > 2f && it.hz in EqBands.FREQUENCIES.first()..EqBands.FREQUENCIES.last() }
        if (narrow.isNotEmpty()) notes += "a narrow filter at " + narrow.joinToString(", ") { "${round(it.hz)} Hz" } + " is widened to the nearest band"

        val gains = FloatArray(EqBands.COUNT) { i ->
            profile.filters.sumOf { f ->
                (20.0 * log10(magnitude(f, EqBands.FREQUENCIES[i]))).toDouble()
            }.toFloat()
        }
        return finish(gains, profile.preampDb, notes)
    }

    /** A fixed-band curve read at the app's band centres, interpolated in log frequency. */
    fun mapPoints(points: List<Pair<Float, Float>>): Mapping {
        val notes = mutableListOf<String>()
        // In frequency order whatever the file's order.
        val sorted = points.sortedBy { it.first }
        val low = sorted.first().first
        val high = sorted.last().first
        if (low > EqBands.FREQUENCIES.first() || high < EqBands.FREQUENCIES.last())
            notes += "the profile covers ${round(low)} Hz–${round(high)} Hz; the bands outside it follow its ends"
        val gains = FloatArray(EqBands.COUNT) { i -> interpolate(sorted, EqBands.FREQUENCIES[i]) }
        if (sorted.size != EqBands.COUNT) notes += "the profile's ${sorted.size} points are interpolated onto 10 bands"
        return finish(gains, 0f, notes)
    }

    private fun finish(raw: FloatArray, printedPreamp: Float, notes: List<String>): Mapping {
        val clamped = raw.copyOf()
        val clampedCount = clamped.count { it > EqBands.MAX_DB || it < EqBands.MIN_DB }
        for (i in clamped.indices) clamped[i] = clamped[i].coerceIn(EqBands.MIN_DB, EqBands.MAX_DB)
        val headroom = headroomFor(clamped)
        val out = notes.toMutableList()
        if (clampedCount > 0) out += "$clampedCount band(s) went past ±${EqBands.MAX_DB.toInt()} dB and were clamped"
        if (abs(printedPreamp) > abs(headroom) + 0.05f)
            out += "AutoEq's own preamp (${fmt(printedPreamp)} dB) leaves more headroom than needed here"
        return Mapping(clamped, headroom, out)
    }

    // ── Headroom and clipping ──

    /** The preamp that keeps [gains] under full scale: never a boost, never more than the minimum. */
    fun headroomFor(gains: FloatArray): Float =
        (-max(0f, gains.maxOrNull() ?: 0f)).coerceIn(EqBands.PREAMP_MIN_DB, 0f)

    /** Whether [gains] at [preamp] would push a band past full scale (the crash #137 a limiter only masks). */
    fun clips(gains: FloatArray, preamp: Float): Boolean =
        (gains.maxOrNull() ?: 0f) + preamp > CLIP_MARGIN_DB

    private const val CLIP_MARGIN_DB = 0.1f

    private fun interpolate(points: List<Pair<Float, Float>>, hz: Float): Float {
        if (hz <= points.first().first) return points.first().second
        if (hz >= points.last().first) return points.last().second
        for (i in 1 until points.size) {
            val (f1, g1) = points[i - 1]
            val (f2, g2) = points[i]
            if (hz <= f2) {
                val t = (log2(hz) - log2(f1)) / (log2(f2) - log2(f1))
                return g1 + (g2 - g1) * t
            }
        }
        return points.last().second
    }

    /**
     * |H| at [hz] of one biquad (RBJ cookbook), [SAMPLE_RATE] sampling. The filter is evaluated on
     * the unit circle: z = e^{-jω}, so H = (b0 + b1 z + b2 z²) / (a0 + a1 z + a2 z²).
     */
    internal fun magnitude(f: Filter, hz: Float): Double {
        val w0 = 2.0 * PI * f.hz / SAMPLE_RATE
        val cosW = cos(w0)
        val sinW = sin(w0)
        val a = 10.0.pow(f.gainDb / 40.0)
        var b0: Double; var b1: Double; var b2: Double
        var a0: Double; var a1: Double; var a2: Double
        when (f.type) {
            Filter.Type.PEAK -> {
                val alpha = sinW / (2.0 * f.q)
                b0 = 1 + alpha * a; b1 = -2 * cosW; b2 = 1 - alpha * a
                a0 = 1 + alpha / a; a1 = -2 * cosW; a2 = 1 - alpha / a
            }
            Filter.Type.LOW_SHELF -> {
                val alpha = sinW / 2.0 * sqrt(2.0)
                val twoSqrtAAlpha = 2 * sqrt(a) * alpha
                b0 = a * ((a + 1) - (a - 1) * cosW + twoSqrtAAlpha)
                b1 = 2 * a * ((a - 1) - (a + 1) * cosW)
                b2 = a * ((a + 1) - (a - 1) * cosW - twoSqrtAAlpha)
                a0 = (a + 1) + (a - 1) * cosW + twoSqrtAAlpha
                a1 = -2 * ((a - 1) + (a + 1) * cosW)
                a2 = (a + 1) + (a - 1) * cosW - twoSqrtAAlpha
            }
            else -> {
                val alpha = sinW / 2.0 * sqrt(2.0)
                val twoSqrtAAlpha = 2 * sqrt(a) * alpha
                b0 = a * ((a + 1) + (a - 1) * cosW + twoSqrtAAlpha)
                b1 = -2 * a * ((a - 1) + (a + 1) * cosW)
                b2 = a * ((a + 1) + (a - 1) * cosW - twoSqrtAAlpha)
                a0 = (a + 1) - (a - 1) * cosW + twoSqrtAAlpha
                a1 = 2 * ((a - 1) - (a + 1) * cosW)
                a2 = (a + 1) - (a - 1) * cosW - twoSqrtAAlpha
            }
        }
        val w = 2.0 * PI * hz / SAMPLE_RATE
        // z^-1 = e^{-jw}
        val c1 = cos(-w); val s1 = sin(-w)
        val c2 = cos(-2 * w); val s2 = sin(-2 * w)
        val numRe = b0 + b1 * c1 + b2 * c2
        val numIm = b1 * s1 + b2 * s2
        val denRe = a0 + a1 * c1 + a2 * c2
        val denIm = a1 * s1 + a2 * s2
        val den = denRe * denRe + denIm * denIm
        if (den <= 0.0) return 1.0
        return sqrt((numRe * numRe + numIm * numIm) / den)
    }

    private fun round(v: Float): String = if (v >= 1000) "${(v / 1000).toInt()}k" else v.toInt().toString()

    private fun fmt(v: Float): String = String.format(java.util.Locale.ROOT, "%.1f", v)
}
