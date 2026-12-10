package com.music.spotui.ui.immersive.launch

import kotlin.math.exp

/**
 * One bounded visual sequence, never steered by Home or network state. Assemble the Spotless mark, give the
 * completed mark a visible beat, then zoom it away to the real Home behind the canvas.
 */
internal class EmeraldLaunchMotion {
    private var completedAt: Long? = null
    private var finished = false

    fun frame(elapsedMs: Long): EmeraldFrame {
        if (finished) return EmeraldFrame.Finished
        val draw = ((elapsedMs - 45L) / 690f).coerceIn(0f, 1f)
        val stroke = 0.35f * draw + 0.65f * smooth(draw)
        // Anchor to the first actual completed frame, not just its planned time. A missed frame
        // during cold layout must not skip straight from an unfinished path into the zoom.
        if (draw >= 1f && completedAt == null) completedAt = elapsedMs
        val exitAt = completedAt?.plus(45L)
        val light = smooth(elapsedMs / 360f)
        if (exitAt == null || elapsedMs < exitAt) return EmeraldFrame(stroke, 1f, 1f, 1f, light, false)
        val t = ((elapsedMs - exitAt) / 490f).coerceIn(0f, 1f)
        if (t >= 1f) {
            finished = true
            return EmeraldFrame.Finished
        }
        return EmeraldFrame(
            stroke = 1f,
            zoom = exp(2.65f * smooth(t)),
            ink = 1f - smooth((t - 0.32f) / 0.64f),
            surface = 1f - smooth((t - 0.08f) / 0.82f),
            light = light,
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
