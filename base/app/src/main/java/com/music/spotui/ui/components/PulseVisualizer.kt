package com.music.spotui.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.music.spotui.audio.capture.PulseAnalyzer
import com.music.spotui.audio.capture.PulseSnapshot
import com.music.spotui.ui.theme.AppAccent
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Show mode's visualiser: [PulseAnalyzer.BANDS] bars from the newest [PulseSnapshot], falling away
 * when a band goes quiet instead of snapping, and a glow at the bottom for the level.
 *
 * It draws on Compose's own frame clock, so it can never exceed the display's frame rate, and the
 * snapshot is a conflated state: when a frame is late the newest picture is drawn and the ones in
 * between are simply skipped.
 */
@Composable
fun PulseVisualizer(snapshot: PulseSnapshot, modifier: Modifier = Modifier, accent: Color = AppAccent) {
    val bands = PulseAnalyzer.BANDS
    // Each bar's gradient, its two colours fixed: a frame moves the gradient's end, not its
    // colours, so building them again each frame was a list and a colour copy per bar for nothing.
    val barStops = remember(accent) {
        Array(bands) { i ->
            val t = i.toFloat() / (bands - 1)
            val colour = androidx.compose.ui.graphics.lerp(accent, Color(0xFF7BD4FF), t * 0.8f)
            listOf(colour, colour.copy(alpha = 0.15f))
        }
    }
    val shown = remember { FloatArray(bands) }
    var lit by remember { mutableStateOf(0f) }
    var target by remember { mutableStateOf(snapshot) }

    LaunchedEffect(snapshot) { target = snapshot }

    // One update per drawn frame: bars ease up to the newest value and decay on their own.
    LaunchedEffect(Unit) {
        // The last frame's stamp belongs to this loop, not to the composition: it is written every
        // frame and read nowhere else, so it cost a snapshot write a frame to be kept there.
        var previous = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (previous == 0L) 16f else ((now - previous) / 1_000_000f).coerceIn(4f, 64f)
                previous = now
                val t = target
                for (i in 0 until bands) {
                    val want = t.bands.getOrElse(i) { 0f }
                    shown[i] = if (want > shown[i]) want else max(want, shown[i] - dt * 0.0022f)
                }
                lit = max(t.level, lit - dt * 0.0035f)
            }
        }
    }

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val gap = size.width * 0.012f
            val barWidth = (size.width - gap * (bands - 1)) / bands
            val floor = size.height * 0.92f
            for (i in 0 until bands) {
                val h = (shown[i].pow(0.8f) * floor).coerceIn(2f, floor)
                drawRoundRect(
                    brush = Brush.verticalGradient(barStops[i], 0f, h),
                    topLeft = Offset(i * (barWidth + gap), floor - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2.4f),
                )
            }
            // The level as a soft glow across the bottom, so a quiet frame still shows the sound moving.
            val glow = (lit * size.height * 0.10f).coerceAtLeast(1f)
            drawRect(
                brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f + 0.42f * lit), Color.Transparent), floor - glow, floor),
                topLeft = Offset(0f, floor - glow),
                size = Size(size.width, glow),
            )
            drawLine(accent.copy(alpha = 0.35f), Offset(0f, floor), Offset(size.width, floor), strokeWidth = min(2f, size.height * 0.01f))
        }
    }
}
