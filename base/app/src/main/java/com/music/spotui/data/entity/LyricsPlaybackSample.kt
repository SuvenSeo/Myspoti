/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.entity

/** An accepted Spotify page sample, kept separately from the smoothed transport scrubber. */
internal data class LyricsPlaybackSample(
    val uri: String,
    val positionMs: Long,
    val elapsedMs: Long,
    val speed: Double,
    val durationMs: Long,
) {
    fun positionFor(currentUri: String, nowMs: Long, transportAnchorMs: Long): Long? {
        if (uri.isBlank() || uri != currentUri || elapsedMs < transportAnchorMs || nowMs < elapsedMs) return null
        val distance = (nowMs - elapsedMs) * speed
        val advanced = (positionMs + distance).toLong().coerceAtLeast(0L)
        return if (durationMs > 0L) advanced.coerceAtMost(durationMs) else advanced
    }
}
