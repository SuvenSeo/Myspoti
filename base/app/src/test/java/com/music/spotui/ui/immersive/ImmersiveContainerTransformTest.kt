/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.music.spotui.ui.immersive.motion.ImmersiveCoverFlight
import com.music.spotui.ui.immersive.motion.ImmersiveCoverScene
import com.music.spotui.ui.immersive.motion.LocalImmersiveCoverScene
import com.music.spotui.ui.immersive.motion.immersiveCoverFlight
import java.awt.Rectangle
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The card-to-page transform, drawn on the computer and measured from the frames: a card at the
 * foot of one page and a header at the top of the next share a key, and each frame is read back to
 * see where the artwork actually is (it is a flat colour, so its rectangle is exact). Run with
 * `./gradlew :app:testDebugUnitTest --tests '*ImmersiveContainerTransformTest*'`; the frames land
 * in app/build/outputs/roborazzi/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h800dp-mdpi", application = Application::class)
class ImmersiveContainerTransformTest {
    @get:Rule val rule = createComposeRule()

    private val cardColor = Color(0xFF3050E0)
    private val headerColor = Color(0xFFE03030)
    private val key = ImmersiveCoverFlight.key("spotify:album:test")

    /** The card's cover, where a shelf card's would be on this window. */
    private val cardBounds = Rectangle(40, 560, 120, 120)

    /** The page's header artwork: full width, top of the window. */
    private val headerBounds = Rectangle(0, 0, 400, 300)

    /**
     * A page of cards that opens a page with a header, wired the way MyNavHost wires them: one
     * layout around both, each page's own `AnimatedContentScope` handed down, and the cover
     * modifier on both ends.
     */
    @Composable
    private fun Pages(open: Boolean, headerOnSecondPage: Boolean = true, flying: Boolean = true) {
        androidx.compose.animation.SharedTransitionLayout(Modifier.fillMaxSize().background(Color.Black)) {
            val layout = this
            AnimatedContent(
                targetState = open,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "pages",
            ) { onSecondPage ->
                val scope = this
                val scene = if (flying) ImmersiveCoverScene(layout, scope) else null
                CompositionLocalProvider(LocalImmersiveCoverScene provides scene) {
                    if (onSecondPage) HeaderPage(tagged = headerOnSecondPage) else CardPage()
                }
            }
        }
    }

    @Composable
    private fun CardPage() {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.offset(cardBounds.x.dp, cardBounds.y.dp).size(cardBounds.width.dp)
                    .immersiveCoverFlight(key)
                    .background(cardColor),
            )
        }
    }

    @Composable
    private fun HeaderPage(tagged: Boolean) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.size(headerBounds.width.dp, headerBounds.height.dp)
                    .then(if (tagged) Modifier.immersiveCoverFlight(key) else Modifier)
                    .background(headerColor),
            )
        }
    }

    /** Where the artwork is in a frame: the card's own copy, and the page header's. */
    private data class Frame(val card: Rectangle?, val header: Rectangle?)

    /**
     * The two rectangles the artwork can be in, [advanceMs] after the frame before it — which is
     * [atMs] after the tap. A flying copy is drawn in the header's own colour.
     */
    private fun artworkAt(advanceMs: Int, atMs: Int, name: String): Frame {
        rule.mainClock.advanceTimeBy(advanceMs.toLong())
        val frame = rule.onRoot().captureToImage().asAndroidBitmap()
        // A few frames kept on disk, one per quarter of the flight, to look at rather than measure.
        if (atMs % 96 == 0) {
            val file = File("build/outputs/roborazzi/cover-flight-$name-${atMs}ms.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return Frame(
            card = rectangleOf(frame) { r, g, b -> b > r + 30 && b > g + 30 },
            header = rectangleOf(frame) { r, g, b -> r > g + 30 && r > b + 30 },
        )
    }

    /** The bounding box of the artwork's pixels: it is a flat fill, so nothing else matches it. */
    private fun rectangleOf(frame: Bitmap, match: (Int, Int, Int) -> Boolean): Rectangle? {
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = -1
        var bottom = -1
        for (y in 0 until frame.height) for (x in 0 until frame.width) {
            val pixel = frame.getPixel(x, y)
            if (match((pixel shr 16) and 0xFF, (pixel shr 8) and 0xFF, pixel and 0xFF)) {
                left = minOf(left, x); top = minOf(top, y)
                right = maxOf(right, x); bottom = maxOf(bottom, y)
            }
        }
        return if (right < 0) null else Rectangle(left, top, right - left + 1, bottom - top + 1)
    }

    /** Captures the page change in 32 ms steps and returns (time, artwork) for each frame. */
    private fun flight(state: () -> Unit, to: Int = 640, name: String = "flight"): List<Pair<Int, Frame>> {
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(1_000)
        rule.runOnIdle(state)
        val frames = ArrayList<Pair<Int, Frame>>()
        var at = 0
        frames += at to artworkAt(0, at, name)
        while (at < to) {
            frames += (at + 32) to artworkAt(32, at + 32, name)
            at += 32
        }
        for ((t, f) in frames) println("cover-flight $name ${t}ms -> card=${f.card} header=${f.header}")
        return frames
    }

    @Test
    fun theCoverGrowsFromTheCardIntoTheHeader() {
        var open by mutableStateOf(false)
        rule.setContent { Pages(open) }
        val frames = flight({ ImmersiveCoverFlight.launch(key); open = true })

        assertEquals("it starts as the card", cardBounds, frames.first().second.card)

        // A flying copy is drawn in the header's colour, so the flight is every frame whose header
        // rectangle is neither the card's size nor the header's.
        val growing = frames.mapNotNull { (at, f) -> f.header?.let { at to it } }
            .filter { it.second.width > cardBounds.width + 6 }
        assertTrue("the artwork takes the sizes between card and header: ${frames}", growing.isNotEmpty())
        assertTrue(
            "and it is on its way up the page, not growing in place: ${frames}",
            growing.any { it.second.y < cardBounds.y - 40 },
        )

        // The spring: half of the way in under a quarter of a second, the last of it around half a
        // second. Apple's transform lands about there, and a faster one reads as a snap.
        val half = growing.first { it.second.width >= (cardBounds.width + headerBounds.width) / 2 }.first
        val arrived = frames.first { (_, f) -> f.header != null && f.header.width >= headerBounds.width - 4 }.first
        println("cover-flight: half at ${half}ms, at the header's width at ${arrived}ms")
        assertTrue("halfway between $half ms", half in 80..400)
        assertTrue("at the header by $arrived ms", arrived in 300..600)
        assertEquals("it lands exactly on the header", headerBounds.width, frames.last().second.header?.width)
    }

    @Test
    fun withoutAHeaderToLandOnNothingIsStretched() {
        var open by mutableStateOf(false)
        rule.setContent { Pages(open, headerOnSecondPage = false) }
        val frames = flight({ ImmersiveCoverFlight.launch(key); open = true }, to = 320, name = "nowhere")

        // The source is tagged, the destination is not: the page change is a plain fade, and no
        // copy of the artwork is ever drawn at a size the artwork itself never has.
        assertTrue(
            "nothing is stretched between the two: ${frames}",
            frames.all { (_, f) -> f.header == null || f.header.width >= headerBounds.width - 4 },
        )
    }

    @Test
    fun noSceneMeansNoFlight() {
        var open by mutableStateOf(false)
        rule.setContent { Pages(open, flying = false) }
        val frames = flight({ open = true }, to = 320, name = "still")

        assertTrue(
            "with no scene (Classic, reduce motion) nothing flies: ${frames}",
            frames.all { (_, f) -> f.header == null || f.header.width >= headerBounds.width - 4 },
        )
    }
}
