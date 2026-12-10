/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive.pages

import android.content.Context
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.compose.rememberNavController
import app.myspoti.engine.R
import com.music.spotui.data.preferences.EqualizerPref
import com.music.spotui.di.Loudness
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = app.myspoti.MyspotiApplication::class)
class EqualizerNormalizationEntryTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()
    private val prefs get() = app.getSharedPreferences("equalizer_prefs", Context.MODE_PRIVATE)

    @After fun reset() {
        EqualizerPref.setLoudness(app, false)
        prefs.edit().remove("loudness").remove("loudness_level").remove("loudness_opt_in").commit()
    }

    @Test fun oldEnabledValueStartsOffAndOnlyEqualizerSwitchReenablesIt() {
        prefs.edit().putBoolean("loudness", true).putString("loudness_level", "LOUD").commit()
        rule.setContent { ImmersiveEqualizerScreen(rememberNavController()) }

        val title = app.getString(R.string.loudness_enable)
        rule.onNode(hasScrollAction()).performScrollToNode(hasText(title))
        val switch = rule.onNodeWithText(title)
        switch.assertIsOff()
        assertNull(Loudness.level)
        switch.performClick().assertIsOn()
        assertEquals(EqualizerPref.loudnessLevel, Loudness.level)
        assertEquals("LOUD", prefs.getString("loudness_level", null))
        assertTrue(prefs.getBoolean("loudness_opt_in", false))
        switch.performClick().assertIsOff()
        assertNull(Loudness.level)
    }
}
