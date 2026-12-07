package com.music.spotui.data.preferences

import com.music.spotui.data.preferences.AutoEq.Filter
import com.music.spotui.di.EqBands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reading AutoEq profiles and mapping them onto the ten bands without clipping. */
class AutoEqTest {
    private val parametric = """
        Preamp: -6.2 dB
        Filter 1: ON PK Fc 105 Hz Gain 5.5 dB Q 0.70
        Filter 2: ON LSC Fc 105 Hz Gain 5.5 dB Q 0.70
        Filter 3: ON HSC Fc 10000 Hz Gain -4.0 dB Q 0.70
        Filter 4: ON PK Fc 3100 Hz Gain -3.0 dB Q 2.00
        Filter 5: ON HPQ Fc 20 Hz Gain 0.0 dB Q 0.70
    """.trimIndent()

    private fun near(expected: Float, actual: Float, tolerance: Float = 0.15f) =
        assertTrue("expected $expected, got $actual", kotlin.math.abs(expected - actual) <= tolerance)

    // ── Parsing ──

    @Test fun aParametricProfileReadsEveryFilterAndItsPreamp() {
        val p = AutoEq.parseParametric(parametric)!!
        assertEquals(-6.2f, p.preampDb, 0.001f)
        assertEquals(4, p.filters.size)
        assertEquals(Filter.Type.PEAK, p.filters[0].type)
        assertEquals(105f, p.filters[0].hz, 0.01f)
        assertEquals(5.5f, p.filters[0].gainDb, 0.01f)
        assertEquals(Filter.Type.HIGH_SHELF, p.filters[2].type)
        // The high-pass is not a peak or a shelf: counted, not silently dropped.
        assertEquals(1, p.unsupported)
    }

    @Test fun anOffFilterIsNotApplied() {
        val p = AutoEq.parseParametric("Filter 1: OFF PK Fc 100 Hz Gain 9.0 dB Q 1.0\nFilter 2: ON PK Fc 200 Hz Gain 1.0 dB Q 1.0")!!
        assertEquals(1, p.filters.size)
        assertEquals(200f, p.filters.single().hz, 0.01f)
    }

    @Test fun textWithoutFiltersIsNoProfile() {
        assertNull(AutoEq.parseParametric("Preamp: -3 dB\nnothing else"))
        assertNull(AutoEq.parse("just some words"))
    }

    @Test fun aGraphicEqLineReadsItsPointsInOrder() {
        val points = AutoEq.parseFixedBands("GraphicEQ: 20 -1.4; 100 -0.2; 1000 2.0; 10000 -3.0")
        assertEquals(listOf(20f, 100f, 1000f, 10000f), points.map { it.first })
        assertEquals(listOf(-1.4f, -0.2f, 2.0f, -3.0f), points.map { it.second })
    }

    @Test fun oneBandPerLineIsReadToo() {
        val points = AutoEq.parseFixedBands("31 Hz  -3.0 dB\n62 Hz  -2.0 dB\n125 Hz 0.0 dB")
        assertEquals(listOf(31f, 62f, 125f), points.map { it.first })
        assertEquals(-3.0f, points.first().second, 0.01f)
    }

    @Test fun aTwoColumnCsvReadsAsACurve() {
        val m = AutoEq.parse("frequency,gain\n31,3.0\n1000,6.0\n16000,-2.0")!!
        near(3f, m.gains[0])
        near(6f, m.gains[5])   // 1 kHz
        near(-2f, m.gains[9])
    }

    @Test fun aThreeColumnCsvReadsAsPeakingFilters() {
        // The plain "frequency, gain, Q" list: the Q makes it a bell, summed at the band centres.
        val m = AutoEq.parse("100,0.0,1.0\n1000,6.0,1.41\n4000,0.0,1.0")!!
        near(6f, m.gains[5])
        assertTrue(m.gains[4] < m.gains[5] && m.gains[4] > 1f)
    }

    @Test fun autoEqsOwnCsvTakesItsSmoothedColumnAndNeverItsError() {
        // frequency,raw,smoothed,error: the correction is "smoothed"; "error" is not a Q.
        val text = "frequency,raw,smoothed,error\n500,0.0,0.0,0.0\n1000,5.0,-3.0,0.5\n2000,0.0,0.0,0.0"
        val m = AutoEq.parse(text)!!
        near(-3f, m.gains[5])
        // A Q of 0.5, read by mistake, would have made a much wider bell.
        near(0f, m.gains[3], 0.3f)
    }

    @Test fun aHeaderlessTwoColumnCsvReadsToo() {
        val points = AutoEq.parseCsv("31,-2.0\n62,-1.0")
        assertNotNull(points)
        near(-2f, points!!.gains[0])
    }

    @Test fun aTableWithOneRowIsNoProfile() {
        assertNull(AutoEq.parseCsv("frequency,gain\n1000,3.0"))
    }

    // ── Mapping a parametric profile ──

    @Test fun aBandBoostLandsOnTheNearestBand() {
        val p = AutoEq.parseParametric("Filter 1: ON PK Fc 1000 Hz Gain 6.0 dB Q 1.41")!!
        val m = AutoEq.map(p)
        near(6f, m.gains[5])            // 1 kHz
        near(0f, m.gains[0], 0.05f)     // 31 Hz, far away
    }

    @Test fun theMapIsTheResponseAtTheBandCentresNotAStraightCopy() {
        val p = AutoEq.parseParametric("Filter 1: ON PK Fc 500 Hz Gain 9.0 dB Q 1.0")!!
        val m = AutoEq.map(p)
        // 500 Hz is band 4; a one-octave bell lifts 250 Hz and 1 kHz by far less, and 62 Hz barely.
        assertTrue(m.gains[3] < m.gains[4] && m.gains[3] > 2f)
        assertTrue(m.gains[5] < m.gains[4] && m.gains[5] > 2f)
        assertTrue(m.gains[1] < 2f)
    }

    @Test fun aFilterOutsideTheBandsIsLeftOutAndSaidSo() {
        val p = AutoEq.parseParametric("Filter 1: ON PK Fc 19000 Hz Gain -8.0 dB Q 1.0\nFilter 2: ON PK Fc 1000 Hz Gain 2.0 dB Q 1.0")!!
        val m = AutoEq.map(p)
        assertTrue(m.notes.any { it.contains("outside 31 Hz–16 kHz") })
        near(2f, m.gains[5])
    }

    @Test fun aNarrowFilterIsWidenedAndSaidSo() {
        val p = AutoEq.parseParametric("Filter 1: ON PK Fc 6300 Hz Gain -9.0 dB Q 8.0")!!
        val m = AutoEq.map(p)
        assertTrue(m.notes.any { it.contains("narrow filter") })
    }

    // ── Headroom ──

    @Test fun thePreampIsAlwaysEnoughHeadroomAndNeverABoost() {
        val p = AutoEq.parseParametric("Filter 1: ON PK Fc 100 Hz Gain 8.0 dB Q 1.0")!!
        val m = AutoEq.map(p)
        // The headroom is the realised band maximum, not the filter's printed gain.
        assertEquals(-(m.gains.maxOrNull() ?: 0f), m.preamp, 0.001f)
        assertTrue(m.preamp <= -5f)
        assertFalse(AutoEq.clips(m.gains, m.preamp))
    }

    @Test fun aCutOnlyCurveNeedsNoPreamp() {
        val p = AutoEq.parseParametric("Filter 1: ON PK Fc 100 Hz Gain -6.0 dB Q 1.0")!!
        assertEquals(0f, AutoEq.map(p).preamp, 0.001f)
    }

    @Test fun thePrintedPreampIsReportedWhenItLeavesMoreRoomThanNeeded() {
        val p = AutoEq.parseParametric("Preamp: -9.0 dB\nFilter 1: ON PK Fc 100 Hz Gain 3.0 dB Q 1.0")!!
        val m = AutoEq.map(p)
        assertTrue(m.notes.any { it.contains("AutoEq's own preamp") })
        assertEquals(-(m.gains.maxOrNull() ?: 0f), m.preamp, 0.001f)
    }

    @Test fun clippingIsDetectedFromTheCurveAndThePreamp() {
        val gains = floatArrayOf(0f, 6f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        assertTrue(AutoEq.clips(gains, 0f))
        assertTrue(AutoEq.clips(gains, -3f))
        assertFalse(AutoEq.clips(gains, -6f))
        assertFalse(AutoEq.clips(floatArrayOf(0f, -6f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0f))
    }

    @Test fun headroomIsCappedAtTheSmallestPreampTheAppHas() {
        val hot = FloatArray(EqBands.COUNT) { EqBands.MAX_DB }
        assertEquals(EqBands.PREAMP_MIN_DB, AutoEq.headroomFor(hot), 0.001f)
    }

    // ── Fixed bands ──

    @Test fun fixedBandsAreInterpolatedAtTheBandCentres() {
        val m = AutoEq.mapPoints(listOf(31f to 0f, 16000f to 0f, 1000f to 6f))
        near(6f, m.gains[5])
        assertTrue(m.gains[3] > 0f && m.gains[3] < 6f)
        assertTrue(m.notes.any { it.contains("interpolated") })
    }

    @Test fun aCurveNarrowerThanTheBandsSaysTheEndsAreHeld() {
        val m = AutoEq.mapPoints(listOf(100f to 2f, 5000f to -2f))
        assertTrue(m.notes.any { it.contains("follow its ends") })
        assertEquals(2f, m.gains[0], 0.001f)
    }

    @Test fun aProfileReadFromOneTextPicksTheRightForm() {
        assertEquals(com.music.spotui.di.EqBands.COUNT, AutoEq.parse(parametric)!!.gains.size)
        val fixed = AutoEq.parse("GraphicEQ: 31 0; 62 1; 125 2; 250 3; 500 3; 1000 2; 2000 1; 4000 0; 8000 -1; 16000 -2")
        assertNotNull(fixed)
        near(3f, fixed!!.gains[3])
        near(-2f, fixed.gains[9])
    }

    @Test fun bandsPastTheRangeAreClampedAndSaidSo() {
        val m = AutoEq.mapPoints(listOf(31f to 20f, 62f to 20f, 16000f to 20f))
        assertEquals(EqBands.MAX_DB, m.gains[0], 0.001f)
        assertTrue(m.notes.any { it.contains("clamped") })
    }
}
