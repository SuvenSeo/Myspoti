/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive.player

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.music.spotui.ui.look.LocalReduceMotion
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The panel host's contract: nothing of a panel is composed until one opens, the player stays
 * composed throughout (it is drawn back, not thrown away), and a panel opens and closes with
 * "remove animations" on as well. The slide itself is a frame question, not a tree one: the
 * frames of it were rendered on the computer and read, not asserted here.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h830dp-xxhdpi", application = Application::class)
class ImmersivePanelHostTest {
    @get:Rule val rule = createComposeRule()

    private fun content(panel: () -> Int, reduce: Boolean, onClose: () -> Unit = {}) {
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides reduce) {
                ImmersivePanelHost(
                    panel = panel(),
                    onClose = onClose,
                    panelContent = { shown -> Text(if (shown == 1) "Lyrics" else "Queue") },
                ) {
                    Box(Modifier.fillMaxSize()) { Text("Player") }
                }
            }
        }
    }

    @Test fun nothingOfAPanelUntilOneOpens() {
        content(panel = { 0 }, reduce = false)
        rule.waitForIdle()
        rule.onNodeWithText("Player").assertIsDisplayed()
        rule.onNodeWithText("Lyrics").assertDoesNotExist()
        rule.onNodeWithText("Queue").assertDoesNotExist()
    }

    @Test fun aPanelComesUpAndThePlayerStays() {
        var panel by mutableIntStateOf(0)
        content(panel = { panel }, reduce = false)
        rule.waitForIdle()
        panel = 1
        rule.waitForIdle()
        rule.onNodeWithText("Lyrics").assertIsDisplayed()
        // The player is drawn back a little, not dropped: its composition is the same one.
        rule.onNodeWithText("Player").assertIsDisplayed()
        panel = 0
        rule.waitForIdle()
        rule.onNodeWithText("Lyrics").assertDoesNotExist()
        rule.onNodeWithText("Player").assertIsDisplayed()
    }

    @Test fun anotherPanelReplacesTheFirst() {
        var panel by mutableIntStateOf(0)
        content(panel = { panel }, reduce = false)
        rule.waitForIdle()
        panel = 1
        rule.waitForIdle()
        panel = 2
        rule.waitForIdle()
        rule.onNodeWithText("Queue").assertIsDisplayed()
        rule.onNodeWithText("Lyrics").assertDoesNotExist()
    }

    @Test fun withReduceMotionThePanelStillOpens() {
        var panel by mutableIntStateOf(0)
        content(panel = { panel }, reduce = true)
        rule.waitForIdle()
        panel = 1
        rule.waitForIdle()
        rule.onNodeWithText("Lyrics").assertIsDisplayed()
        panel = 0
        rule.waitForIdle()
        rule.onNodeWithText("Lyrics").assertDoesNotExist()
    }
}
