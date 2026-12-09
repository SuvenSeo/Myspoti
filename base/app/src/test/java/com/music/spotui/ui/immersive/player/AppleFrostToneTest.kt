package com.music.spotui.ui.immersive.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppleFrostToneTest {
    private fun art(base: Int, top: Int, edge: Int): Bitmap =
        Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            val p = Paint()
            canvas.drawColor(base)
            p.color = top
            canvas.drawRect(0f, 20f, 120f, 45f, p)
            p.color = edge
            canvas.drawRect(0f, 93f, 120f, 120f, p)
        }

    @Test fun mostlyBlackWithSmallMonochromeDetailsGetsNearBlackFrost() {
        assertTrue(usesDarkAppleFrost(art(Color.BLACK, Color.WHITE, Color.rgb(12, 12, 12))))
    }

    @Test fun warmCoolOrWhiteArtRetainsNormalFrost() {
        assertFalse(usesDarkAppleFrost(art(Color.BLACK, Color.rgb(174, 119, 48), Color.BLACK)))
        assertFalse(usesDarkAppleFrost(art(Color.BLACK, Color.rgb(36, 86, 141), Color.BLACK)))
        assertFalse(usesDarkAppleFrost(art(Color.WHITE, Color.BLACK, Color.WHITE)))
    }

    @Test fun brightAtTheJoinRetainsNormalFrost() {
        assertFalse(usesDarkAppleFrost(art(Color.BLACK, Color.WHITE, Color.GRAY)))
    }
}
