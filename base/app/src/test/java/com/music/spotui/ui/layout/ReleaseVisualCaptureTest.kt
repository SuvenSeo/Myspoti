/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.layout

import android.media.AudioManager
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.navigation.compose.rememberNavController
import app.myspoti.engine.R
import com.github.takahirom.roborazzi.captureRoboImage
import com.music.spotui.data.DataSaver
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.preferences.AppFont
import com.music.spotui.data.preferences.AppFontPref
import com.music.spotui.data.preferences.ImmersiveGlassRefreshPref
import com.music.spotui.data.preferences.Look
import com.music.spotui.data.preferences.PlayerStyle
import com.music.spotui.data.preferences.PlayerStylePref
import com.music.spotui.di.SongPlayer
import com.music.spotui.ui.components.AboutSheet
import com.music.spotui.ui.immersive.Immersive
import com.music.spotui.ui.immersive.player.ImmersivePlayer
import com.music.spotui.ui.immersive.player.ImmersivePlayerActions
import com.music.spotui.ui.immersive.player.ImmersivePlayerState
import com.music.spotui.ui.look.LocalLook
import java.io.File
import java.time.Duration
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = app.myspoti.MyspotiApplication::class)
class ReleaseVisualCaptureTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = RuntimeEnvironment.getApplication()
    private val output = "build/outputs/roborazzi"

    @Test fun playerWithOverexposedCover() {
        val cover = File(app.cacheDir, "overexposed-release-preview.jpg")
        requireNotNull(javaClass.getResourceAsStream("/preview/overexposed-release-preview.jpg")).use { input ->
            cover.outputStream().use { input.copyTo(it) }
        }
        val url = "file://" + cover.absolutePath
        DataSaver.set(true)
        AppFontPref.set(app, AppFont.CAL_SANS)
        PlayerStylePref.set(app, PlayerStyle.FULL_BLEED)
        ImmersiveGlassRefreshPref.set(app, true)
        val audio = requireNotNull(app.getSystemService(AudioManager::class.java))
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 3, 0)
        @Suppress("UNCHECKED_CAST")
        val now = SongPlayer.nowPlaying as MutableState<SongPlayer.NowPlaying>
        now.value = SongPlayer.NowPlaying(uri = "local:visual-daylight", contextName = "Overexposed")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalLook provides Look.IMMERSIVE) {
                ImmersivePlayer(
                    state = ImmersivePlayerState(
                        title = "Daylight", artist = "Maroon 5", album = "Overexposed",
                        coverUrl = url, playing = false, positionMs = { 114_000L }, durationMs = 226_000L,
                        song = SongsModel(1, "Daylight", "Overexposed", "Maroon 5", url, "local:visual-daylight"),
                    ),
                    actions = ImmersivePlayerActions(),
                    modifier = Modifier.fillMaxSize(),
                    navController = rememberNavController(),
                )
            }
        }
        rule.mainClock.advanceTimeBy(600)
        var visibleArtwork = false
        for (attempt in 1..35) {
            Thread.sleep(40)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(12))
            rule.mainClock.advanceTimeByFrame()
            val image = rule.onRoot().captureToImage()
            val pixels = image.toPixelMap()
            val vivid = (1..7).sumOf { x ->
                (1..6).count { y ->
                    val c = pixels[image.width * x / 8, image.height * y / 16]
                    maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue) > 0.36f
                }
            }
            if (vivid > 6) { visibleArtwork = true; break }
        }
        assertTrue("The real album cover must be visible in the screenshot", visibleArtwork)
        rule.onNodeWithText("Daylight").assertIsDisplayed()
        rule.onRoot().captureRoboImage("$output/myspoti-12.1.0-player.png")
    }

    @Test fun simplifiedImmersiveAboutSheet() {
        AppFontPref.set(app, AppFont.CAL_SANS)
        rule.setContent {
            CompositionLocalProvider(LocalLook provides Look.IMMERSIVE) {
                Box(Modifier.fillMaxSize().background(Immersive.Page))
                AboutSheet(onDismiss = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText(app.getString(R.string.updates_check)).assertIsDisplayed()
        rule.onNodeWithText("12.1.0", substring = true).assertIsDisplayed()
        rule.onNode(isDialog()).captureRoboImage("$output/myspoti-12.1.0-about.png")
    }
}
