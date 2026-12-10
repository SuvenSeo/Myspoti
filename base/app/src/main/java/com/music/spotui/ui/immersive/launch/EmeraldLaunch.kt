package com.music.spotui.ui.immersive.launch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.myspoti.engine.R
import kotlin.math.roundToInt

/** Observe, never consume, so the same gesture can reach the real Home below. */
internal fun Modifier.dismissLaunchOnTouch(onDismiss: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        // Leave the ancestor in the hit path until Home has received the final pointer up.
        // Do not wait for an *unconsumed* up: a Home clickable legitimately consumes it.
        do {
            val event = awaitPointerEvent(PointerEventPass.Final)
        } while (event.changes.any { it.pressed })
        onDismiss()
    }
}

/** A decorative layer over the real Home, never a window, player, network request or startup gate. */
@Composable
internal fun EmeraldLaunch(onFinished: () -> Unit, backdrop: ImageBitmap = ImageBitmap.imageResource(R.drawable.emerald_launch_plate)) {
    val state = remember { mutableStateOf(EmeraldLaunchMotion().frame(0L)) }
    val finish = rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        val motion = EmeraldLaunchMotion()
        val start = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { motion.frame((it - start) / 1_000_000L) }
            if (frame.finished) break
            state.value = frame
        }
        finish.value()
    }
    EmeraldLaunchArtwork(backdrop) { state.value }
}

/** The two halves of the Spotless mark meet, hold, then zoom through to Home. */
@Composable
internal fun EmeraldLaunchArtwork(backdrop: ImageBitmap, frame: () -> EmeraldFrame) {
    val top = remember { PathParser().parsePathString(TOP).toPath() }
    val bottom = remember { PathParser().parsePathString(BOTTOM).toPath() }
    val green = Color(0xFF1ED760)
    Canvas(Modifier.fillMaxSize()) {
        val current = frame()
        if (current.finished) return@Canvas
        if (current.surface > 0f) {
            drawRect(Color.Black, alpha = current.surface)
            val crop = maxOf(size.width / backdrop.width, size.height / backdrop.height)
            val camera = crop * (1.0f + 0.08f * (1f - current.surface))
            val w = (backdrop.width * camera).roundToInt()
            val h = (backdrop.height * camera).roundToInt()
            drawImage(
                backdrop,
                dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
                dstSize = IntSize(w.coerceAtLeast(1), h.coerceAtLeast(1)),
                alpha = current.surface * (0.45f + 0.55f * current.light),
                filterQuality = FilterQuality.Low,
            )
        }
        if (current.ink <= 0f || current.stroke <= 0f) return@Canvas
        val scale = (minOf(size.width, size.height) * 0.19f / 100f) * current.zoom
        val shift = 33f * (1f - current.stroke)
        val ink = current.ink * (current.stroke * 1.65f).coerceIn(0f, 1f)
        withTransform({
            translate(size.width / 2, size.height / 2)
            scale(scale, scale, pivot = Offset.Zero)
            translate(-50f, -50f)
        }) {
            withTransform({ translate(-shift, -0.47f * shift) }) { drawPath(top, green, alpha = ink) }
            withTransform({ translate(shift, 0.47f * shift) }) { drawPath(bottom, green, alpha = ink) }
        }
    }
}

private const val TOP = "M99.4,45.3 C96.4,16.5 75.8,0.2 51,0 C24.3,-0.3 3.9,18.3 1,36.2 C-1.9,54.4 10,60.1 19.3,57 C33,52.6 41.9,41.8 56.2,34.4 C72.3,25.9 89.4,27.9 99.4,45.3 Z"
private const val BOTTOM = "M0.5,54.8 C3,83.3 24.2,100 50.6,100 C76.6,100 97,81.9 99.4,64.7 C101.5,49.4 91.1,40.1 80.3,40.4 C67.6,40.8 55.1,51.7 43.4,60.2 C27.8,71.4 10.4,74 0.5,54.8 Z"
