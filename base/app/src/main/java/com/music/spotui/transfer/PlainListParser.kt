/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

/**
 * A text file of one track per line, "Artist - Title" (also "Artist – Title", "Artist — Title",
 * a tab, or "Artist | Title"). Lines starting with # are comments; a line without a separator
 * is read as a title with no artist, which the matching then treats with less certainty.
 */
object PlainListParser {

    fun parse(text: String): ImportResult {
        val tracks = ArrayList<SourceTrack>()
        var skipped = 0
        for (raw in text.removePrefix("\uFEFF").lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue
            if (line.startsWith("Artist - Title", ignoreCase = true)) continue
            val split = TrackText.splitArtistTitle(line)
            if (split != null) tracks += SourceTrack(split.second, split.first, origin = line)
            else if (line.length >= 2) tracks += SourceTrack(line, "", origin = line)
            else skipped++
        }
        return ImportResult(tracks, skipped = skipped, format = "TXT")
    }
}
