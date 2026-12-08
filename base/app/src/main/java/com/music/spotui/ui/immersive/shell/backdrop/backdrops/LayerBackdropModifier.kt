/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 *
 * Vendored so the library ships as source with this app (binary AARs compiled
 * against older Compose broke at runtime) and to add a backdrop resolution
 * scale for cheaper effect rendering. KMP expect/actual declarations were
 * merged into this single Android source set. Package renamed accordingly.
 * Myspoti copy taken from BitChord's vendored tree (github.com/kushagrasinghx/BitChord,
 * app/src/main/java/com/music/bitchord/ui/components/backdrop at edc1e6f), which adds
 * backdropScale and exportedBackdrop to drawBackdrop. Package renamed again for Myspoti.
 */
package com.music.spotui.ui.immersive.shell.backdrop.backdrops

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import com.music.spotui.ui.immersive.shell.backdrop.internal.recordLayer
import kotlinx.coroutines.launch

/**
 * Records this content into [backdrop] for a glass to sample.
 *
 * @param drawToScreen false when the content is recorded only to be sampled — a wash that the page
 * draws again over it. The recording is otherwise unchanged and the pixels on screen are identical
 * (the copy is behind something opaque); it saves the full-screen blit of the recording every frame.
 */
fun Modifier.layerBackdrop(backdrop: LayerBackdrop, drawToScreen: Boolean = true): Modifier =
    this then LayerBackdropElement(backdrop, drawToScreen)

private class LayerBackdropElement(
    val backdrop: LayerBackdrop,
    val drawToScreen: Boolean
) : ModifierNodeElement<LayerBackdropNode>() {

    override fun create(): LayerBackdropNode {
        return LayerBackdropNode(backdrop, drawToScreen)
    }

    override fun update(node: LayerBackdropNode) {
        if (node.backdrop != backdrop) {
            node.backdrop.layerCoordinates = null
            node.backdrop = backdrop
        }
        node.drawToScreen = drawToScreen
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "layerBackdrop"
        properties["backdrop"] = backdrop
        properties["drawToScreen"] = drawToScreen
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LayerBackdropElement) return false

        if (backdrop != other.backdrop) return false
        if (drawToScreen != other.drawToScreen) return false

        return true
    }

    override fun hashCode(): Int {
        return backdrop.hashCode() * 31 + drawToScreen.hashCode()
    }
}

private class LayerBackdropNode(
    var backdrop: LayerBackdrop,
    /** Whether the recording is also drawn to the screen (see [layerBackdrop]). */
    var drawToScreen: Boolean
) : DrawModifierNode, GlobalPositionAwareModifierNode, androidx.compose.ui.node.CompositionLocalConsumerModifierNode,
    androidx.compose.ui.node.PointerInputModifierNode, Modifier.Node() {

    /** Until when the page counts as being used (a touch on it, see [onPointerEvent]): the glass follows it closely. */
    private var activeUntil = 0L

    /** The redraw loop, running while the page arrives and is used; null at rest, when nothing runs. */
    private var ticker: kotlinx.coroutines.Job? = null

    // Seen first and never consumed: a scroll, a swipe of a row of cards or a tap is what changes the
    // page without it redrawing itself, so the glass is refreshed quickly for a while after one, and
    // the loop that was stopped at rest is started again.
    override fun onPointerEvent(
        pointerEvent: androidx.compose.ui.input.pointer.PointerEvent,
        pass: androidx.compose.ui.input.pointer.PointerEventPass,
        bounds: androidx.compose.ui.unit.IntSize,
    ) {
        if (pass == androidx.compose.ui.input.pointer.PointerEventPass.Initial) {
            // A sheet over the page: nothing it does is visible under the scrim, so nothing of it
            // is followed (see GlassHold).
            if (com.music.spotui.ui.immersive.shell.GlassHold.held) return
            activeUntil = android.os.SystemClock.uptimeMillis() + ACTIVE_MS
            // A finger down is what starts the page moving: moves and ups arrive dozens of times a
            // second and each woke the loop again for another four seconds.
            if (pointerEvent.changes.any { it.pressed && it.previousPressed.not() }) wake(settle = false)
        }
    }

    override fun onCancelPointerInput() = Unit

    override fun ContentDrawScope.draw() {
        // Vendored change: record once and composite, rather than upstream's
        // draw-then-record.
        //
        // Upstream draws the content to the screen and then draws all of it a
        // second time into the layer, which puts the entire app through the draw
        // pass twice on every frame the glass is switched on — and this node
        // wraps the whole page, so "the entire app" is what that is. Recording
        // first and then blitting the finished layer to the screen produces the
        // same pixels off one pass.
        //
        // The layer is the node's own size, so this does clip anything a child
        // paints outside its bounds. Nothing here does — the pages are lists
        // inside a full-screen container — but a child that grew a shadow past
        // the edge would lose it, which upstream would not.
        // A degenerate size would record an empty layer, and unlike upstream there
        // is no direct draw left to fall back on — the page would simply vanish.
        if (size.width < 1f || size.height < 1f) {
            drawContent()
            return
        }
        // One recording per source, read in the draw phase so every frame of a transition redraws it.
        val layer = source.layer
        if (layer == null || layer.isReleased) {
            if (layer != null) app.myspoti.host.android.Logbook.log("glass: backdrop source drawn after release, drawing the page directly")
            return drawContent()
        }
        recordLayer(this@LayerBackdropNode, layer) { backdrop.onDraw(this@draw) }
        if (drawToScreen) drawLayer(layer)
        // A scroll, a fling or a page still filling in: the recording changed this frame, so the
        // glass over it redraws on the next one. Without this the readers followed the page at the
        // ticker's 5 Hz, and a blur that jumped every 200 ms under a bar read as a stutter of the
        // bar itself. Bounded to the same window as the ticker (a touch, or a page arriving), so an
        // idle page that redraws for its own reasons wakes nothing.
        // Held: the sheet's glass keeps the layer it recorded (see GlassHold).
        if (!com.music.spotui.ui.immersive.shell.GlassHold.held &&
            android.os.SystemClock.uptimeMillis() < activeUntil
        ) backdrop.moves++
    }

    private val source = LayerBackdrop.Source()
    private var registeredIn: LayerBackdrop? = null

    override fun onAttach() {
        registeredIn = backdrop
        source.layer = requireGraphicsContext().createGraphicsLayer()
        source.alpha = currentValueOf(LocalBackdropSourceAlpha)
        backdrop.sources.add(source)
        backdrop.moves++
        activeUntil = android.os.SystemClock.uptimeMillis() + ACTIVE_MS
        wake(settle = true)
    }

    /**
     * Redraws the glass while the page arrives and is used, then stops.
     *
     * Reported: after a tab change the glass kept what it showed until the page was scrolled.
     * The glass draws this page's recording inside its own blurred layer, which the renderer
     * does not redraw when only the page (or a row of it) changes: the recording is drawn in
     * two places and its damage counts in one. A page that just arrived fills in over its first
     * moments (its data, its covers), so the glass is redrawn on every frame while it settles.
     * Only then: a page animating on its own (a playing row) does not keep the blur running.
     * Past that, the same holds for anything that changes without the page itself redrawing (a
     * cover that loads late, a row of cards scrolled sideways, an animated header): the glass
     * is redrawn a few times a second for [ACTIVE_MS] after the page arrives or is touched, and
     * then not at all — a page at rest draws nothing new, and the old once-a-second tick kept
     * every glass surface on screen invalidating for as long as the page stayed open. Any touch
     * starts it again, and so does a page arriving. Driven by frames, so nothing runs while the
     * app is in the background.
     */
    private fun wake(settle: Boolean) {
        if (com.music.spotui.ui.immersive.shell.GlassHold.held) return
        if (ticker?.isActive == true) return
        ticker = coroutineScope.launch {
            val target = { (registeredIn ?: backdrop).moves++ }
            if (settle) {
                val end = android.os.SystemClock.uptimeMillis() + SETTLE_MS
                while (android.os.SystemClock.uptimeMillis() < end) {
                    androidx.compose.runtime.withFrameNanos { }
                    target()
                }
            }
            while (android.os.SystemClock.uptimeMillis() < activeUntil) {
                if (com.music.spotui.ui.immersive.shell.GlassHold.held) break
                kotlinx.coroutines.delay(REFRESH_MS)
                androidx.compose.runtime.withFrameNanos { }
                target()
            }
            // At rest: nothing is moving, so nothing is redrawn until the page is touched again.
            ticker = null
        }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            source.coordinates = coordinates
            // The backdrop may have been swapped by update(): follow it.
            if (registeredIn !== backdrop) {
                registeredIn?.retire(source)
                registeredIn = backdrop
                backdrop.sources.add(source)
            }
            backdrop.publish(source)
        }
    }

    override fun onDetach() {
        ticker?.cancel()
        ticker = null
        registeredIn?.retire(source)
        registeredIn = null
        source.coordinates = null
        source.layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        source.layer = null
    }
}

/**
 * How long a page that just arrived keeps redrawing the glass as it fills in. Three seconds of full
 * rate recording after every page change was most of what a scroll through the Immersive look cost:
 * the glass has settled well before that, and what is left of the fade is imperceptible behind it.
 */
private const val SETTLE_MS = 600L

/** How often, once settled, the glass is redrawn over what the page shows now while it is used. */
private const val REFRESH_MS = 200L

/** How long after arriving, or after a touch, the page counts as being used. */
private const val ACTIVE_MS = 4_000L
