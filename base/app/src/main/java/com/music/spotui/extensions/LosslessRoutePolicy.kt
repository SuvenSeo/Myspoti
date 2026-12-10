package com.music.spotui.extensions

import app.myspoti.extensions.AudioStream

/** A provider's structured announcement is an eligibility gate, not proof of its decoded output. */
internal object LosslessRoutePolicy {
    private const val CANONICAL_FLAC_SOURCE = "audio.lossless.flac"

    fun requiresFlac(preferred: Boolean, provider: String?): Boolean =
        preferred || provider == CANONICAL_FLAC_SOURCE

    /** Ordinary routing respects Spotify's position. FLAC-first tries enabled extensions on both sides of it. */
    fun ordered(order: List<String>, spotify: String, preferFlac: Boolean, explicitSpotify: Boolean): List<String> =
        if (preferFlac && !explicitSpotify) order.filterNot { it == spotify } else order.takeWhile { it != spotify }

    fun <T> alternatives(candidates: List<Pair<String, T>>, excluded: Set<String>): List<Pair<String, T>> =
        candidates.filterNot { it.first in excluded }

    /** A small, per-queue-item retry budget and providers already proved unusable for this item. */
    class Recovery(private val limit: Int = 2) {
        private val failed = mutableSetOf<String>()
        private var retries = 0
        fun failed(provider: String?): Boolean {
            provider?.takeUnless { it.isBlank() }?.let(failed::add)
            if (retries >= limit) return false
            retries++
            return true
        }
        fun excluded(): Set<String> = failed.toSet()
        fun reset() { failed.clear(); retries = 0 }
    }

    fun accept(strict: Boolean, stream: AudioStream): Boolean {
        if (!strict) return true
        val codec = stream.codec?.trim()?.takeIf(String::isNotEmpty)
        if (codec != null) return codec.equals("flac", ignoreCase = true)
        val mime = stream.mimeType?.substringBefore(';')?.trim()
        return mime.equals("audio/flac", ignoreCase = true) || mime.equals("audio/x-flac", ignoreCase = true)
    }
}
