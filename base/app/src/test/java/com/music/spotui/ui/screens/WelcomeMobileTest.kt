/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.screens

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.music.spotui.ui.look.LocalReduceMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-rUS-w411dp-h891dp-xhdpi", application = Application::class)
class WelcomeMobileTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun primaryUsesExistingLoginEntryAndAboutIsLocalAndDismissible() {
        var openedLogin = 0
        compose.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                WelcomeScreen { openedLogin++ }
            }
        }
        compose.onNodeWithText("What is Spotless?").performClick()
        compose.onNodeWithText("Done").assertExists().performClick()
        compose.runOnIdle { assertEquals(0, openedLogin) }
        compose.onNodeWithText("Continue with Spotify").performClick()
        compose.runOnIdle { assertEquals(1, openedLogin) }
    }

    @Test
    fun coverPhaseWrapsAfterCompleteCycleAndAlternatesDirection() {
        val start = 0.47f
        assertEquals(start, welcomeMarqueePhase(0f, start, reversing = false), 0.0001f)
        assertEquals(start, welcomeMarqueePhase(1f, start, reversing = false), 0.0001f)
        assertEquals(start, welcomeMarqueePhase(1f, start, reversing = true), 0.0001f)
        assertTrue(welcomeMarqueePhase(0.1f, start, reversing = false) > start)
        assertTrue(welcomeMarqueePhase(0.1f, start, reversing = true) < start)
        assertTrue(welcomeMarqueePhase(0.9f, start, reversing = true) in 0f..<1f)
    }
}
