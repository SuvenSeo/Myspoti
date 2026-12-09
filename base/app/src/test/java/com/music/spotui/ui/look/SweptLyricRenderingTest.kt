package com.music.spotui.ui.look

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.LyricWord
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = app.myspoti.MyspotiApplication::class)
class SweptLyricRenderingTest {
    @get:Rule val rule = createComposeRule()

    @Test fun realRendererFillsTheCurrentWordBeforeAdvancingToTheNext() {
        val time = mutableLongStateOf(1_100L)
        val line = LyricLine(1_000, "GLOW RISE", listOf(
            LyricWord(1_000, 2_000, "GLOW"), LyricWord(2_300, 3_300, "RISE"),
        )).toSourceTimedSweep(enabled = true)
        rule.setContent {
            Box(Modifier.size(280.dp, 95.dp).background(Color.Black), contentAlignment = Alignment.Center) {
                SweptLyricLine(line, time, TextStyle(fontFamily = FontFamily.Monospace, fontSize = 33.sp),
                    dimAlpha = 0.6f, feather = false, rise = false, sourceTimedOnsets = true)
            }
        }
        fun bright(at: Long, name: String): Int {
            rule.runOnIdle { time.longValue = at }
            val root = rule.onRoot()
            root.captureRoboImage("build/outputs/roborazzi/immersive-word-timing-$name.png")
            val pm = root.captureToImage().toPixelMap()
            return (0 until pm.width).sumOf { x -> (0 until pm.height).count { y -> pm[x, y].red > 0.9f } }
        }
        val start = bright(1_100L, "early")
        val insideWord = bright(1_600L, "midword")
        val pause = bright(2_200L, "pause")
        val complete = bright(3_350L, "complete")
        assertTrue("brightness must advance within a single long word", start < insideWord && insideWord < pause)
        assertTrue("next word stays dim until its own interval", pause < complete)
    }
}
