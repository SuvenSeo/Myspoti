package com.music.spotui.ui.immersive.launch

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.myspoti.engine.R
import com.github.takahirom.roborazzi.captureRoboImage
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
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi", application = Application::class)
class EmeraldLaunchArtworkTest {
    @get:Rule val rule = createComposeRule()

    @Test fun androidDrawsTheGreenMarkAndHandsTheSameSurfaceBackToHome() {
        val motion = EmeraldLaunchMotion()
        val frame = mutableStateOf(motion.frame(740, false))
        val homeColor = Color(0xFF302542)
        rule.setContent {
            Box(Modifier.fillMaxSize().background(homeColor)) {
                EmeraldLaunchArtwork(ImageBitmap.imageResource(R.drawable.emerald_launch_plate)) { frame.value }
            }
        }
        val root = rule.onRoot()
        val full = root.captureToImage().toPixelMap()
        var ink = 0
        for (y in full.height * 42 / 100 until full.height * 58 / 100) {
            for (x in full.width * 39 / 100 until full.width * 61 / 100) {
                val p = full[x, y]
                if (p.red < 0.1f && p.green > 0.80f && p.blue in 0.25f..0.40f) ink++
            }
        }
        assertTrue("Full green signature did not render", ink > 240)
        root.captureRoboImage("build/outputs/roborazzi/emerald-intro.png")

        rule.runOnIdle {
            motion.frame(780, true)
            frame.value = motion.frame(1060, true)
        }
        root.captureRoboImage("build/outputs/roborazzi/emerald-handoff.png")

        rule.runOnIdle { frame.value = motion.frame(1270, true) }
        val end = root.captureToImage().toPixelMap()
        assertEquals(homeColor, end[end.width / 2, end.height / 2])
    }
}
