/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive.lyrics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.viewmodel.compose.viewModel
import app.myspoti.engine.R
import com.github.takahirom.roborazzi.captureRoboImage
import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.LyricWord
import com.music.spotui.data.entity.Lyrics
import com.music.spotui.data.preferences.ImmersiveEditionPref
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.look.LocalReduceMotion
import com.music.spotui.ui.viewmodel.LyricsViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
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
class LyricsListeningFocusRenderingTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()

    @After fun reset() { ImmersiveEditionPref.set(app, false) }

    @Test fun sameLyricPanelAndTalkBackTargetWithFocusEnabled() {
        ImmersiveEditionPref.set(app, false)
        val title = "Evening Signal"
        rule.setContent {
            val vm: LyricsViewModel = viewModel()
            remember(vm) {
                (vm.state as MutableStateFlow<LyricsViewModel.State>).value = LyricsViewModel.State.Loaded(
                    Lyrics(
                        listOf(
                            LyricLine(0L, title, listOf(LyricWord(0, 1_000, "Evening"), LyricWord(1_100, 2_900, "Signal"))),
                            LyricLine(20_000L, "Only the harbor lights remain"),
                            LyricLine(25_000L, "We wait between the waves"),
                        ),
                        synced = true,
                        language = "en",
                    ),
                )
            }
            CompositionLocalProvider(LocalReduceMotion provides true) {
                Box(Modifier.fillMaxSize().background(Immersive.Page)) {
                    ImmersiveLyricsPanel(Modifier.fillMaxSize())
                }
            }
        }

        val line = rule.onNodeWithContentDescription(app.getString(R.string.immersive_lyrics_line_a11y, title, 1, 3))
        line.assertIsDisplayed()
        val bounds = line.fetchSemanticsNode().boundsInRoot
        val root = rule.onRoot()
        root.captureRoboImage("build/outputs/roborazzi/lyrics-focus-off.png")
        val off = root.captureToImage().toPixelMap()
        rule.runOnIdle { ImmersiveEditionPref.set(app, true) }
        line.assertIsDisplayed()
        assertEquals(bounds, line.fetchSemanticsNode().boundsInRoot)
        root.captureRoboImage("build/outputs/roborazzi/lyrics-focus-on.png")
        val focused = root.captureToImage().toPixelMap()
        val changedSamples = (0 until focused.height step 9).sumOf { y ->
            (0 until focused.width step 9).count { x -> focused[x, y] != off[x, y] }
        }
        assertTrue("The optional treatment should change pixels without moving the lyric row", changedSamples > 50)
    }
}
