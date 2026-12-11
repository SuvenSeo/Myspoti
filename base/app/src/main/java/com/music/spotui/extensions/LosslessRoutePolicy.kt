package com.music.spotui.extensions

import app.myspoti.extensions.AudioStream

/** A provider's structured announcement is an eligibility gate, not proof of its decoded output. */
internal object LosslessRoutePolicy {
    private const val CANONICAL_FLAC_SOURCE = "audio.lossless.flac"

    fun isCanonical(provider: String?) = provider == CANONICAL_FLAC_SOURCE

    fun requiresFlac(preferred: Boolean, provider: String?): Boolean =
        preferred || isCanonical(provider)

    /** Ordinary routing respects Spotify's position. FLAC-first tries enabled extensions on both sides of it. */
    fun ordered(order: List<String>, spotify: String, preferFlac: Boolean, explicitSpotify: Boolean): List<String> =
        if (preferFlac && !explicitSpotify) order.filterNot { it == spotify } else order.takeWhile { it != spotify }

    fun <T> alternatives(candidates: List<Pair<String, T>>, excluded: Set<String>): List<Pair<String, T>> =
        candidates.filterNot { it.first in excluded }

    /** Give one normal source hook its existing window, plus host bookkeeping, not a new network allowance. */
    const val RECOVERY_TIMEOUT_MS = app.myspoti.extensions.HookBudgets.PATIENT_FLAC_AUDIO + 3_000L

    /** A small, per-queue-item retry budget and providers already proved unusable for this item. */
    class Recovery(private val limit: Int = 2) {
        private val failed = mutableSetOf<String>()
        private var retries = 0
        private var revisitedAfterConnectionError = false

        fun failed(provider: String?, transientConnection: Boolean = false): Boolean {
            val allowRepeat = transientConnection && !revisitedAfterConnectionError && retries < limit
            if (allowRepeat) revisitedAfterConnectionError = true
            else provider?.takeUnless { it.isBlank() }?.let(failed::add)
            if (retries >= limit) return false
            retries++
            return true
        }
        fun excluded(): Set<String> = failed.toSet()
        fun reset() { failed.clear(); retries = 0; revisitedAfterConnectionError = false }
    }

    fun accept(strict: Boolean, stream: AudioStream): Boolean {
        if (!strict) return true
        val codec = stream.codec?.trim()?.takeIf(String::isNotEmpty)
        if (codec != null) return codec.equals("flac", ignoreCase = true)
        val mime = stream.mimeType?.substringBefore(';')?.trim()
        return mime.equals("audio/flac", ignoreCase = true) || mime.equals("audio/x-flac", ignoreCase = true)
    }
}
