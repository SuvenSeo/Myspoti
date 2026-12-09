/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive.player

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h830dp-xxhdpi", application = Application::class)
class PlayerTintRenderingTest {
    @get:Rule val rule = createComposeRule()

    private fun discPixel(): Color {
        val pixels = rule.onNodeWithTag("disc").captureToImage().toPixelMap()
        // Within the circle, outside the centred 19 dp glyph.
        return pixels[pixels.width / 8, pixels.height / 2]
    }

    @Test fun glyphRetainsDiscOpacityAndRespondsToTintChanges() {
        val tint = mutableStateOf(Color.White)
        val active = mutableStateOf(false)
        rule.setContent {
            CompositionLocalProvider(LocalPlayerTint provides tint) {
                Box(Modifier.size(34.dp).background(Color.Black).testTag("disc")) {
                    CircleGlyph(Icons.Rounded.Star, "Track favorite", onClick = {}, active = active.value)
                }
            }
        }
        rule.onNodeWithContentDescription("Track favorite").assertIsDisplayed()
        assertEquals(0.18f, discPixel().red, 0.025f)

        rule.runOnIdle {
            active.value = true
            Snapshot.sendApplyNotifications()
        }
        assertEquals(0.34f, discPixel().red, 0.025f)

        rule.runOnIdle {
            tint.value = Color.Blue
            Snapshot.sendApplyNotifications()
        }
        val blue = discPixel()
        assertEquals(0f, blue.red, 0.025f)
        assertEquals(0.34f, blue.blue, 0.025f)
    }
}
