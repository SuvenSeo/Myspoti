/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti.automix

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.tan

/**
 * Program loudness to BS.1770-4 (EBU R128): integrated LUFS, the figure a player levels songs to.
 *
 * The signal is K-weighted first: a high shelf (+4 dB above 1.7 kHz) and a high pass (38 Hz) in
 * series, the ear's own weighting. Its mean square over 400 ms blocks, the blocks 100 ms apart, is
 * a block's loudness; the blocks under -70 LUFS are dropped, then those more than 10 LU below the
 * mean of the rest, and what is left averages to the integrated loudness. The gates keep silence
 * and a quiet intro from pulling a loud master down, which plain RMS cannot.
 */
object Loudness {
    /** Block length to the measure: 400 ms, stepped every 100 ms (75 % overlap). */
    private const val BLOCK_SEC = 0.4
    private const val STEP_SEC = 0.1
    /** Blocks under this loudness are silence and never count. */
    const val ABSOLUTE_GATE_LUFS = -70.0
    /** Blocks this far under the rest's mean loudness never count either. */
    const val RELATIVE_GATE_LU = -10.0
    /** What a full-scale sine reads: the offset of the measure's calibration. */
    private const val OFFSET = -0.691

    /**
     * Integrated loudness in LUFS of a song given as its mid (L+R)/2 and side (L-R)/2 (null when
     * mono) at [rate] Hz. NaN when nothing audible was measured (silence, or a song shorter than a
     * block). About 100 ms per minute of audio.
     */
    fun integrated(mid: FloatArray, side: FloatArray?, rate: Int, cancelled: () -> Boolean = { false }): Double {
        val block = (rate * BLOCK_SEC).toInt()
        val step = (rate * STEP_SEC).toInt()
        if (block < 16 || step < 4 || mid.size < block) return Double.NaN
        val midFilter = KWeighting(rate)
        val other = side?.let { KWeighting(rate) to it }
        // A block's energy is the sum of its four quarters: a quarter's mean square is kept, and the
        // block means those four, so the filter runs once over the song whatever the overlap.
        val hz = DoubleArray(4)
        val energies = ArrayList<Double>(mid.size / step + 1)
        var quarter = 0.0
        var filled = 0
        var taken = 0
        for (n in mid.indices) {
            val m = midFilter.process(mid[n].toDouble())
            val s = if (other != null) other.first.process(other.second[n].toDouble()) else 0.0
            // L = mid + side and R = mid - side: their squares sum to twice mid's and side's.
            quarter += 2.0 * (m * m + s * s)
            taken++
            if (taken < step) continue
            taken = 0
            hz[filled and 3] = quarter / step
            quarter = 0.0
            filled++
            if (filled < 4) continue
            if ((filled and 255) == 0 && cancelled()) throw InterruptedException("analysis cancelled")
            // A block is four quarters: their means averaged, the shared factor of their lengths taken out.
            energies.add((hz[0] + hz[1] + hz[2] + hz[3]) * step / block)
        }
        if (energies.isEmpty()) return Double.NaN
        // The absolute gate first, then the relative one against the mean of what it left.
        var keep = 0.0
        var kept = 0
        for (z in energies) if (z > 0 && loudness(z) > ABSOLUTE_GATE_LUFS) { keep += z; kept++ }
        if (kept == 0) return Double.NaN
        val relative = loudness(keep / kept) + RELATIVE_GATE_LU
        var gated = 0.0
        var all = 0
        for (z in energies) {
            // Both gates have to pass: the absolute one first, then the relative one.
            if (z <= 0 || loudness(z) <= ABSOLUTE_GATE_LUFS) continue
            if (loudness(z) <= relative) continue
            gated += z; all++
        }
        return if (all == 0) Double.NaN else loudness(gated / all)
    }

    private fun loudness(energy: Double): Double = OFFSET + 10 * log10(energy)

    /**
     * The two sections of the K-weighting pre-filter, at [rate] Hz. Their shape is the one in the
     * standard (designed there at 48 kHz); the cut-offs are placed in the analog domain and turned
     * into biquads at whatever rate the analysis signal runs at.
     */
    private class KWeighting(rate: Int) {
        private val shelf = Biquad()
        private val highPass = Biquad()

        init {
            // The high shelf: +4 dB, its corner at 1.68 kHz.
            val k = tan(Math.PI * SHELF_HZ / rate)
            val vh = 10.0.pow(SHELF_GAIN_DB / 20.0)
            val vb = vh.pow(0.4996667741545416)
            val a0 = 1.0 + k / SHELF_Q + k * k
            shelf.set(
                (vh + vb * k / SHELF_Q + k * k) / a0,
                2.0 * (k * k - vh) / a0,
                (vh - vb * k / SHELF_Q + k * k) / a0,
                2.0 * (k * k - 1.0) / a0,
                (1.0 - k / SHELF_Q + k * k) / a0,
            )
            // The high pass: 38 Hz, one pole pair.
            val kh = tan(Math.PI * HIGH_PASS_HZ / rate)
            val ah0 = 1.0 + kh / HIGH_PASS_Q + kh * kh
            highPass.set(1.0, -2.0, 1.0, 2.0 * (kh * kh - 1.0) / ah0, (1.0 - kh / HIGH_PASS_Q + kh * kh) / ah0)
        }

        /** The sample through both sections; the pair keeps its own state, so one per signal. */
        fun process(x: Double): Double = highPass.process(shelf.process(x))
    }

    /** A biquad in direct form I. */
    private class Biquad {
        private var b0 = 1.0; private var b1 = 0.0; private var b2 = 0.0
        private var a1 = 0.0; private var a2 = 0.0
        private var x1 = 0.0; private var x2 = 0.0
        private var y1 = 0.0; private var y2 = 0.0

        fun set(b0: Double, b1: Double, b2: Double, a1: Double, a2: Double) {
            this.b0 = b0; this.b1 = b1; this.b2 = b2; this.a1 = a1; this.a2 = a2
        }

        fun process(x: Double): Double {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            return y
        }
    }

    private const val SHELF_HZ = 1681.974450955533
    private const val SHELF_GAIN_DB = 3.999843853973347
    private const val SHELF_Q = 0.7071752369554196
    private const val HIGH_PASS_HZ = 38.13547087602444
    private const val HIGH_PASS_Q = 0.5003270373238773
}
