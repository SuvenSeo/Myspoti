/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.preferences

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LoudnessOptInTest {
    private val prefs get() = RuntimeEnvironment.getApplication().getSharedPreferences("loudness-opt-in-test", Context.MODE_PRIVATE)

    @Test fun cleanAndUpgradedInstallsStartOff() {
        prefs.edit().clear().commit()
        assertFalse(LoudnessOptIn.read(prefs))
        prefs.edit().putBoolean("loudness", true).putString("loudness_level", "LOUD").putBoolean("enabled", true).commit()
        assertFalse(LoudnessOptIn.read(prefs))
        assertEquals("LOUD", prefs.getString("loudness_level", null))
        assertTrue(prefs.getBoolean("enabled", false))
    }

    @Test fun explicitPostUpgradeChoicePersists() {
        prefs.edit().clear().commit()
        LoudnessOptIn.write(prefs, true)
        assertTrue(LoudnessOptIn.read(prefs))
        LoudnessOptIn.write(prefs, false)
        assertFalse(LoudnessOptIn.read(prefs))
    }
}
