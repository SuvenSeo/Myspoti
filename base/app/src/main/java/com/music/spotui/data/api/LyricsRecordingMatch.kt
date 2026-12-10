/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.api

/** Compare explicit recording qualifiers; don't treat a remaster/bonus label as a new performance. */
internal object LyricsRecordingMatch {
    const val CURRENT_POLICY = 1

    private val timedSearchProviders = setOf(
        "LyricsPlus", "Apple Music · LyricsPlus", "Apple Music · lrc.red", "Kugou", "LRCLIB", "NetEase Cloud Music",
    )

    /** Older adaptive/search timings are re-fetched on demand; keep Spotify and offline files. */
    fun needsTimingRecheck(provider: String, writtenPolicy: Int): Boolean =
        writtenPolicy < CURRENT_POLICY && provider in timedSearchProviders

    private val qualifier = Regex("""[(\[]([^()\[\]]+)[)\]]|\s[-–—]\s(.+)$""")
    private val variants = linkedMapOf(
        "live" to Regex("""^live(?:$|\s)"""),
        "acoustic" to Regex("""\bacoustic\b"""),
        "remix" to Regex("""\b(?:re)?mix\b"""),
        "edit" to Regex("""\b(?:radio edit|single edit|club edit|extended(?: version| edit)?|short version)\b"""),
        "tempo" to Regex("""\b(?:sped up|speed up|slowed(?: down)?|nightcore)\b"""),
        "demo" to Regex("""\bdemo\b"""),
        "rerecorded" to Regex("""\b(?:re[ -]?recorded|taylor.s version)\b"""),
        "instrumental" to Regex("""\b(?:instrumental|karaoke)\b"""),
    )

    private data class Variant(val kind: String, val label: String)

    private fun variantOf(match: MatchResult): Variant? {
        val tag = match.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.trim() ?: return null
        val kind = variants.entries.firstOrNull { (_, pattern) -> pattern.containsMatchIn(tag) }?.key ?: return null
        return Variant(kind, LyricsMatch.key(tag))
    }

    private fun variant(title: String): Variant? = qualifier.findAll(LyricsMatch.fold(title))
        .firstNotNullOfOrNull(::variantOf)

    /** Keep original accents/case for display and query; only strip explicit matching qualifiers. */
    fun withoutVariant(title: String): String = qualifier.replace(title) { match ->
        val foldedMatch = qualifier.matchEntire(LyricsMatch.fold(match.value))
        if (foldedMatch != null && variantOf(foldedMatch) != null) "" else match.value
    }.trim()

    fun sameTimedVariant(requested: String, candidate: String): Boolean {
        // Unknown optional metadata is not negative evidence.
        if (requested.isBlank() || candidate.isBlank()) return true
        val left = variant(requested)
        val right = variant(candidate)
        if (left == null || right == null) return left == right
        if (left.kind != right.kind) return false
        // A generic "Live"/"Remix" doesn't identify a venue/mixer. If both sides actually
        // specify one, don't use differently named recordings even with matching durations.
        return left.label == right.label || left.label == left.kind || right.label == right.kind
    }

    fun localCacheKey(title: String, artist: String, album: String, durationMs: Long): String {
        val fields = listOf(LyricsMatch.fold(title.trim()), LyricsMatch.fold(artist.trim()),
            LyricsMatch.fold(album.trim()), durationMs.coerceAtLeast(0L).toString())
        return "local:v2:" + fields.joinToString(separator = "") { "${it.length}:$it" }
    }

    /** A constant intro correction cannot fix one set of markers running faster than another. */
    fun hasTimingDrift(gapsInPlaybackOrder: List<Long>, toleranceMs: Long): Boolean {
        if (gapsInPlaybackOrder.size < 6) return false
        val count = maxOf(3, gapsInPlaybackOrder.size / 3)
        fun median(samples: List<Long>) = samples.sorted()[samples.size / 2]
        return kotlin.math.abs(median(gapsInPlaybackOrder.take(count)) -
            median(gapsInPlaybackOrder.takeLast(count))) > toleranceMs
    }
}
