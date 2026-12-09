/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive.player

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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
@Config(sdk = [35], qualifiers = "en-w392dp-h830dp-xxhdpi", application = Application::class)
class FullBleedQueueHostTest {
    @get:Rule val rule = createComposeRule()

    private var playerStarts = 0

    private fun content(reduce: Boolean) {
        rule.setContent {
            var open by remember { mutableStateOf(false) }
            CompositionLocalProvider(LocalReduceMotion provides reduce) {
                FullBleedQueueHost(
                    open = open,
                    onClose = {
                        open = false
                        Snapshot.sendApplyNotifications()
                    },
                    queue = { Text("Queue example", Modifier.padding(top = 80.dp)) },
                ) {
                    val identity = remember { ++playerStarts }
                    Box(Modifier.fillMaxSize()) {
                        Text("Player $identity", Modifier.clickable {
                            open = true
                            Snapshot.sendApplyNotifications()
                        })
                    }
                }
            }
        }
    }

    private fun queueTop(): Float {
        // Android draws graphicsLayer transforms outside Compose's test clock. Render the frame
        // before reading the bounds so the assertion tracks the displayed position.
        rule.onRoot().captureToImage()
        return rule.onNodeWithText("Queue example", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.top
    }

    @Test fun queueSlidesUpAndDownWithoutRecreatingPlayer() {
        content(reduce = false)
        rule.onNodeWithText("Queue example").assertDoesNotExist()
        rule.mainClock.autoAdvance = false

        rule.onNodeWithText("Player 1").performClick()
        rule.mainClock.advanceTimeBy(128)
        val rising = queueTop()
        rule.mainClock.advanceTimeBy(400)
        val atRest = queueTop()
        assertTrue("queue must still be below its settled position mid-enter", rising > atRest)

        rule.onNodeWithContentDescription("Close the queue").performClick()
        rule.mainClock.advanceTimeBy(144)
        val falling = queueTop()
        assertTrue("queue must move downward and remain mounted mid-exit", falling > atRest)
        rule.mainClock.advanceTimeBy(350)
        rule.onNodeWithText("Queue example").assertDoesNotExist()
        rule.onNodeWithText("Player 1").assertIsDisplayed()
        assertEquals(1, playerStarts)
    }

    @Test fun reduceMotionDoesNotMoveTheQueue() {
        content(reduce = true)
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Player 1").performClick()
        rule.mainClock.advanceTimeBy(64)
        val first = queueTop()
        rule.mainClock.advanceTimeBy(400)
        assertEquals(first, queueTop(), 0.01f)
        rule.onNodeWithContentDescription("Close the queue").performClick()
        rule.mainClock.advanceTimeBy(64)
        rule.onNodeWithText("Queue example").assertDoesNotExist()
    }
}
