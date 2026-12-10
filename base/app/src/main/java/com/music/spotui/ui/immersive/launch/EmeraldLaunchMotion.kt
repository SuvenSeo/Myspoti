package com.music.spotui.ui.immersive.launch

import kotlin.math.exp

/** Frame-clock motion only. A disabled intro or a fast Home never waits for a title card. */
internal class EmeraldLaunchMotion {
    private var exitAt = -1L
    private var strokeAtExit = 0f
    private var skipped = false

    fun frame(elapsedMs: Long, homeUsable: Boolean): EmeraldFrame {
        if (skipped || homeUsable && exitAt < 0L && elapsedMs < 130L) {
            skipped = true
            return EmeraldFrame.Finished
        }
        val draw = ((elapsedMs - 45L) / 690f).coerceIn(0f, 1f)
        val stroke = 0.35f * draw + 0.65f * smooth(draw)
        if (exitAt < 0L && (homeUsable || elapsedMs >= 780L)) {
            exitAt = elapsedMs
            strokeAtExit = stroke
        }
        if (exitAt < 0L) return EmeraldFrame(stroke, 1f, 1f, 1f, smooth(elapsedMs / 360f), false)
        val t = ((elapsedMs - exitAt) / 490f).coerceIn(0f, 1f)
        if (t == 1f) return EmeraldFrame.Finished
        val tail = smooth(t / 0.34f)
        return EmeraldFrame(
            stroke = strokeAtExit + (1f - strokeAtExit) * tail,
            zoom = exp(2.65f * smooth(t)),
            ink = 1f - smooth((t - 0.32f) / 0.64f),
            surface = 1f - smooth((t - 0.08f) / 0.82f),
            light = smooth(elapsedMs / 360f),
            finished = false,
        )
    }

    private fun smooth(value: Float): Float {
        val x = value.coerceIn(0f, 1f)
        return x * x * x * (x * (6f * x - 15f) + 10f)
    }
}

internal data class EmeraldFrame(val stroke: Float, val zoom: Float, val ink: Float, val surface: Float, val light: Float, val finished: Boolean) {
    companion object {
        val Finished = EmeraldFrame(1f, 1f, 0f, 0f, 1f, true)
    }
}
