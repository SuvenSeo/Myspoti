package com.music.spotui.ui.immersive.lyrics

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ImmersiveLyricClockTest {
    @get:Rule val rule = createComposeRule()

    @Test fun acceptsForwardCorrectionAndPausedSeekWithoutMovingAnotherPanelsClock() {
        val playing = mutableStateOf(true)
        var position = 1000L
        var outgoing = 8500L
        val readMain = { position }
        val readOutgoing = { outgoing }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val main = rememberLyricsPlayhead("main", playing.value, readMain)
            val fade = rememberLyricsPlayhead("outgoing", playing.value, readOutgoing)
            Column {
                Text("Main ${main.clock.longValue}")
                Text("Outgoing ${fade.clock.longValue}")
            }
        }
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithText("Main 1000").assertIsDisplayed()
        rule.runOnIdle { position = 1450L }
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("Main 1450").assertIsDisplayed()
        rule.onNodeWithText("Outgoing 8500").assertIsDisplayed()
        rule.runOnIdle {
            playing.value = false
            position = 1100L
            outgoing = 8550L
        }
        rule.mainClock.advanceTimeBy(200)
        rule.onNodeWithText("Main 1100").assertIsDisplayed()
        rule.onNodeWithText("Outgoing 8550").assertIsDisplayed()
    }
}
