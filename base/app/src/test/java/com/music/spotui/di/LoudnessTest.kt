package com.music.spotui.di

import org.junit.Assert.assertEquals
import org.junit.Test

/** The gain replay-gain-style normalisation applies: the target minus the measured loudness, bounded. */
class LoudnessTest {
    @Test fun theGainIsTheTargetMinusTheMeasurement() {
        assertEquals(6f, Loudness.gainDb(-20f, Loudness.Level.NORMAL), 1e-4f)
        assertEquals(-6f, Loudness.gainDb(-8f, Loudness.Level.NORMAL), 1e-4f)
        assertEquals(9f, Loudness.gainDb(-20f, Loudness.Level.LOUD), 1e-4f)
        assertEquals(-10f, Loudness.gainDb(-8f, Loudness.Level.QUIET), 1e-4f)
    }

    @Test fun aSongAtTheTargetIsPassedAsItCame() {
        assertEquals(0f, Loudness.gainDb(-14f, Loudness.Level.NORMAL), 0f)
    }

    @Test fun theGainNeverGoesPastTheLimit() {
        // A very quiet field recording would want +26 dB: bounded at 12, where it stops being music.
        assertEquals(Loudness.GAIN_LIMIT_DB, Loudness.gainDb(-40f, Loudness.Level.NORMAL), 0f)
        assertEquals(-Loudness.GAIN_LIMIT_DB, Loudness.gainDb(5f, Loudness.Level.NORMAL), 0f)
    }

    @Test fun nothingKnownIsNoChange() {
        assertEquals(0f, Loudness.gainDb(null, Loudness.Level.NORMAL), 0f)
        assertEquals(0f, Loudness.gainDb(-20f, null), 0f)
        assertEquals(0f, Loudness.gainDb(Float.NaN, Loudness.Level.NORMAL), 0f)
    }
}
