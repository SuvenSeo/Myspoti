/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

/**
 * The one door: guesses the format from the file's name and its first bytes, reads it, then
 * drops the rows that repeat (the same artist and title once folded) so a doubled export does
 * not become a doubled playlist.
 */
object LibraryImport {

    fun parse(fileName: String, text: String): ImportResult {
        val raw = parseOne(fileName, text)
        val seen = HashSet<String>()
        val tracks = ArrayList<SourceTrack>(raw.tracks.size)
        var duplicates = 0
        for (t in raw.tracks) {
            val key = TrackText.normalize(t.artist) + "|" + TrackText.normalize(t.title)
            if (!seen.add(key)) duplicates++ else tracks += t
        }
        return raw.copy(tracks = tracks, duplicates = raw.duplicates + duplicates)
    }

    private fun parseOne(fileName: String, text: String): ImportResult {
        val name = fileName.lowercase().substringAfterLast('/')
        val head = text.removePrefix("\uFEFF").trimStart()
        return when {
            name.endsWith(".m3u") || name.endsWith(".m3u8") -> M3uParser.parse(text, playlistName = name.substringBeforeLast('.'))
            name.endsWith(".csv") -> CsvParser.parse(text)
            name.endsWith(".json") -> JsonParser.parse(text)
            head.startsWith("[") || head.startsWith("{") -> JsonParser.parse(text)
            head.startsWith("#EXTM3U", ignoreCase = true) -> M3uParser.parse(text)
            head.lineSequence().firstOrNull { it.isNotBlank() }?.contains(',') == true &&
                CsvParser.rows(text).firstOrNull()?.size?.let { it >= 3 } == true -> CsvParser.parse(text)
            else -> PlainListParser.parse(text)
        }
    }
}
