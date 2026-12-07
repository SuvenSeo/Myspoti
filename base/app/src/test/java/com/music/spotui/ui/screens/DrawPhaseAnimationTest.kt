/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.screens

import android.app.Application
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Welcome screen's glow turns forever: its phase must be read where the light is drawn, so the
 * turn redraws and recomposes nothing. Read while composing instead, it recomposed the screen at
 * the frame rate for as long as the screen was up (the first test shows what that costs, the second
 * that the glow no longer pays it while its light still drifts).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi", application = Application::class)
class DrawPhaseAnimationTest {
    @get:Rule val rule = createComposeRule()

    /** A control: an infinite animation read while composing recomposes on every frame. */
    @Test
    fun anAnimationReadWhileComposingRecomposesEveryFrame() {
        var compositions = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val t = rememberInfiniteTransition(label = "test")
            val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(200, easing = LinearEasing)), label = "a")
            compositions++
            if (a < 0f) compositions = -1
        }
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue("the clock must drive recompositions for this test to mean anything", compositions > 10)
    }

    /** The glow: read while drawing, so a second of its drift composes once, and it still moves. */
    @Test
    fun theGlowDriftsWithoutRecomposing() {
        var compositions = 0
        var first = -1f
        var last = -1f
        rule.mainClock.autoAdvance = false
        rule.setContent {
            compositions++
            val phase = rememberGlowPhase(reduce = false)
            Canvas(Modifier.size(80.dp)) {
                val p = phase()
                if (first < 0f) first = p
                last = p
            }
        }
        // Drawing is what reads the phase: a pixel caught here forces the frame the screen would draw.
        rule.mainClock.advanceTimeBy(16)
        rule.onRoot().captureToImage()
        rule.mainClock.advanceTimeBy(500)
        rule.onRoot().captureToImage()
        assertTrue("the light stopped drifting", first >= 0f && last > first)
        assertEquals("the glow recomposed while it drifted", 1, compositions)
    }

    /** "Remove animations": the light stays still, and so does the composition. */
    @Test
    fun theGlowHoldsStillUnderReduceMotion() {
        var compositions = 0
        var at = -1f
        rule.mainClock.autoAdvance = false
        rule.setContent {
            compositions++
            val phase = rememberGlowPhase(reduce = true)
            Canvas(Modifier.size(80.dp)) { at = phase() }
        }
        rule.mainClock.advanceTimeBy(500)
        rule.onRoot().captureToImage()
        assertEquals(0f, at)
        assertEquals(1, compositions)
        assertNotEquals(-1f, at)
    }
}
