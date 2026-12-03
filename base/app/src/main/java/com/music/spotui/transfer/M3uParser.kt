/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import java.io.File

/**
 * M3U and M3U8: an #EXTM3U header, then "#EXTINF:<seconds>,<artist> - <title>" lines each followed
 * by the track's path. A file without EXTINF ("an old M3U") gives its paths, named after the file.
 */
object M3uParser {

    fun parse(text: String, playlistName: String = "", web: Boolean = false): ImportResult {
        val lines = text.removePrefix("\uFEFF").lineSequence().map { it.trim() }.toList()
        // An HLS playlist lists media segments, not songs: its rows are minutes of stream.
        if (lines.any { it.startsWith("#EXT-X-", ignoreCase = true) }) {
            return ImportResult(emptyList(), problems = listOf("This is a streaming playlist (HLS), not a track list."), format = "M3U")
        }
        val tracks = ArrayList<SourceTrack>()
        var pending: Pair<Long, String>? = null
        var skipped = 0
        for (line in lines) {
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val body = line.substringAfter(':')
                    val seconds = body.substringBefore(',').trim().split(' ').firstOrNull()?.toLongOrNull() ?: 0L
                    val label = body.substringAfter(',', "").trim()
                    pending = (seconds * 1000) to label
                }
                line.startsWith("#") -> Unit
                else -> {
                    val track = fromLine(line, pending, playlistName, web)
                    if (track != null) tracks += track else skipped++
                    pending = null
                }
            }
        }
        return ImportResult(tracks, skipped = skipped, format = "M3U")
    }

    private fun fromLine(path: String, extinf: Pair<Long, String>?, playlistName: String, web: Boolean): SourceTrack? {
        val label = extinf?.second.orEmpty()
        val length = extinf?.first ?: 0L
        if (label.isNotBlank()) {
            val split = TrackText.splitArtistTitle(label)
            if (split != null) return SourceTrack(split.second, split.first, durationMs = length, origin = path)
            return SourceTrack(label, "", durationMs = length, origin = path)
        }
        val name = if (web) path.substringAfterLast('/').substringBefore('?') else File(path).nameWithoutExtension.ifBlank { path.substringAfterLast('/').substringBefore('?') }
        val clean = name.replace('_', ' ').trim()
        if (clean.isBlank()) return null
        val split = TrackText.splitArtistTitle(clean)
        return if (split != null) SourceTrack(split.second, split.first, album = playlistName, origin = path)
        else SourceTrack(clean, "", album = playlistName, origin = path)
    }
}
