package com.music.spotui.ui.immersive.lyrics

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.Lyrics
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The karaoke stage drawn on the computer at phone size with made-up lyrics, so the layout can be
 * looked at without a phone: run with `./gradlew :app:testDebugUnitTest --tests '*KaraokeScreenshotTest*'`,
 * the images land in app/build/outputs/roborazzi/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class KaraokeScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val lyrics = Lyrics(
        listOf(
            LyricLine(0, "Is this the real life", voice = 1),
            LyricLine(4_000, "is this just fantasy", voice = 2),
            LyricLine(9_000, "Caught in a landslide", voice = 1),
            LyricLine(14_000, "no escape from reality", voice = 2),
        ),
        synced = true,
    )
    private val lines = karaokeLines(lyrics)

    private fun shoot(name: String, at: Long, active: Int) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0D))) {
                KaraokeStage(
                    lines = lines,
                    clock = LyricsPlayhead(at),
                    active = active,
                    duet = true,
                    highlight = Color(0xFF1ED760),
                    modifier = Modifier.fillMaxSize(),
                    style = TextStyle(fontSize = 42.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, color = Color.White),
                    ghostStyle = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, color = Color.White),
                    gutterDp = 20.dp,
                )
            }
        }
        rule.mainClock.advanceTimeBy(100)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/karaoke-$name.png")
    }

    @Test
    fun firstSinger() = shoot("stage-first", 10_700, 2)

    @Test
    fun secondSinger() = shoot("stage-second", 15_000, 3)
}
