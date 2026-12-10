/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive.player

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class AppleCoverFadeTest {
    @Test fun coverFadeJoinsBothLayersWithNearlyFlatEnds() {
        assertEquals(0f, smoothCoverFade(0f), 0f)
        assertEquals(1f, smoothCoverFade(1f), 0f)
        assertEquals(0.5f, smoothCoverFade(0.5f), 0f)
        assertTrue(smoothCoverFade(0.03f) < 0.004f)
        assertTrue(smoothCoverFade(0.97f) > 0.996f)
        val frames = (0..100).map { smoothCoverFade(it / 100f) }
        assertTrue(frames.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test fun frozenArtworkBandsFollowTheirOwnHueRatherThanTheGlobalPalette() {
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        for (y in 0 until 20) for (x in 0 until 20) {
            bitmap.setPixel(x, y, if (y < 10) 0xffad4527.toInt() else 0xff244aaf.toInt())
        }
        assertEquals(Color(0xffad4527), frostBand(bitmap, 0.32f))
        assertEquals(Color(0xff244aaf), frostBand(bitmap, 0.76f))
        assertFalse(usesDarkAppleFrost(bitmap))
    }

    @Test fun darkNearBlackArtworkStillKeepsTheProtectedSeamPath() {
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(0xff0b0b0b.toInt()) }
        assertTrue(usesDarkAppleFrost(bitmap))
    }
}
