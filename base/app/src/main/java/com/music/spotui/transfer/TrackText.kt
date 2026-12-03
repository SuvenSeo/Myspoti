/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import java.text.Normalizer
import kotlin.math.max

/**
 * Text rules shared by every importer and by the matching: folding a title for comparison,
 * reading "Artist - Title" apart, and the similarity used for a candidate's confidence.
 * Pure Kotlin (no Android calls), so the whole matching layer is unit-tested.
 */
object TrackText {

    private val BRACKETS = Regex("[\\[({][^\\])}]*[\\])}]")
    private val FEATURING = Regex("\\s+(feat|ft)\\.?\\s+.*$")
    private val NON_WORD = Regex("[^a-z0-9]+")

    /** Lower case, unaccented, without bracketed noise ("(Remastered 2011)", "feat. …") or punctuation. */
    fun normalize(raw: String): String {
        var s = Normalizer.normalize(raw, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        s = s.lowercase().replace('’', '\'').replace('‘', '\'').replace('“', '"').replace('”', '"')
        s = s.replace(BRACKETS, " ")
        s = s.replace('&', ' ').replace('+', ' ')
        s = s.replace(" and ", " ")
        s = s.replace(FEATURING, " ")
        s = s.replace("'", "")
        s = s.replace(NON_WORD, " ")
        return s.split(' ').filter { it.isNotBlank() }.joinToString(" ")
    }

    /**
     * The artist and the title of a free-text line ("Daft Punk - Get Lucky", also with the en and
     * em dashes and a tab). Null when the line has no separator: the caller then treats the whole
     * line as a title.
     */
    fun splitArtistTitle(raw: String): Pair<String, String>? {
        val line = raw.trim()
        for (sep in listOf(" – ", " — ", " - ", "\t", " | ")) {
            val at = line.indexOf(sep)
            if (at <= 0) continue
            val artist = line.substring(0, at).trim()
            val title = line.substring(at + sep.length).trim()
            if (artist.isNotEmpty() && title.isNotEmpty()) return artist to title
        }
        return null
    }

    /** How close two names are, 0 (nothing in common) to 1 (the same once folded). */
    fun similarity(a: String, b: String): Double {
        val x = normalize(a)
        val y = normalize(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val tx = x.split(' ').toSet()
        val ty = y.split(' ').toSet()
        val jaccard = tx.intersect(ty).size.toDouble() / tx.union(ty).size
        val dice = dice(x.replace(" ", ""), y.replace(" ", ""))
        val contained = if (x.contains(y) || y.contains(x)) 0.88 else 0.0
        return max(max(jaccard, dice * 0.95), contained).coerceIn(0.0, 1.0)
    }

    private fun dice(a: String, b: String): Double {
        if (a.length < 2 || b.length < 2) return if (a == b) 1.0 else 0.0
        val left = HashMap<String, Int>()
        for (i in 0 until a.length - 1) {
            val g = a.substring(i, i + 2)
            left[g] = (left[g] ?: 0) + 1
        }
        var hits = 0
        for (i in 0 until b.length - 1) {
            val g = b.substring(i, i + 2)
            val n = left[g] ?: 0
            if (n > 0) { left[g] = n - 1; hits++ }
        }
        return 2.0 * hits / (a.length - 1 + b.length - 1)
    }

    /**
     * A duration written by a person or a spreadsheet: "3:45", "1:02:03", "225" (seconds),
     * "225000" (milliseconds), "3:45,120" and the thousands separators a locale adds ("1,234").
     * 0 when it cannot be read.
     */
    fun durationMs(raw: String): Long {
        val s = raw.trim()
        if (s.isEmpty()) return 0L
        val colon = s.split(':')
        if (colon.size in 2..3 && colon.all { it.trim().filterNot { c -> c == ',' || c == '_' || c == ' ' }.toLongOrNull() != null }) {
            val parts = colon.map { it.trim().filterNot { c -> c == ',' || c == '_' || c == ' ' }.toLong() }
            val seconds = when (parts.size) {
                2 -> parts[0] * 60 + parts[1]
                else -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            }
            return seconds * 1000
        }
        val digits = s.filterNot { it == ',' || it == '_' || it == ' ' || it == '.' }
        val n = digits.toLongOrNull() ?: return 0L
        if (n <= 0) return 0L
        return when {
            s.contains(':') -> n
            // A bare number over an hour is milliseconds; under it, seconds (Spotify's exports use ms).
            n >= 100_000 -> n
            else -> n * 1000
        }
    }

    /** "3:45" for a length in ms, "" when unknown. */
    fun formatDuration(ms: Long): String {
        if (ms <= 0) return ""
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
