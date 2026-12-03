/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

/**
 * CSV read the RFC 4180 way: quoted fields (with doubled quotes and commas inside), both line
 * endings, a byte-order mark at the head. The columns are found by their header, in any order,
 * and a file without one falls back to title, artist, album.
 */
object CsvParser {

    private val TITLE = setOf("title", "track", "track name", "name", "song", "song name", "titre", "nom")
    private val ARTIST = setOf("artist", "artists", "artist name", "artist name(s)", "artist(s)", "artists name", "singer", "artiste")
    private val ALBUM = setOf("album", "album name", "album title", "nom de l'album")
    private val DURATION = setOf("duration", "duration ms", "duration_ms", "length", "time", "duree", "durée", "ms played", "ms_played")

    fun parse(text: String): ImportResult {
        val rows = rows(text)
        if (rows.isEmpty()) return ImportResult(emptyList(), format = "CSV")
        val problems = ArrayList<String>()
        var headerAt = -1
        var titleCol = -1
        var artistCol = -1
        var albumCol = -1
        var durationCol = -1
        for (i in 0 until minOf(rows.size, 10)) {
            val cells = rows[i].map { clean(it).lowercase() }
            val t = cells.indexOfFirst { it in TITLE }
            val a = cells.indexOfFirst { it in ARTIST }
            if (t >= 0 && a >= 0) {
                headerAt = i
                titleCol = t
                artistCol = a
                albumCol = cells.indexOfFirst { it in ALBUM }
                durationCol = cells.indexOfFirst { it in DURATION }
                break
            }
        }
        val dataStart: Int
        if (headerAt >= 0) {
            dataStart = headerAt + 1
        } else {
            titleCol = 0
            artistCol = 1
            albumCol = 2
            durationCol = -1
            dataStart = 0
            problems += "No header row found; the first columns are read as title, artist, album."
        }
        val tracks = ArrayList<SourceTrack>()
        var skipped = 0
        for (i in dataStart until rows.size) {
            val cells = rows[i]
            if (cells.all { it.isBlank() }) continue
            val title = cells.getOrNull(titleCol)?.let(::clean).orEmpty()
            val artist = cells.getOrNull(artistCol)?.let(::clean).orEmpty()
            if (title.isBlank()) { skipped++; continue }
            val album = if (albumCol >= 0) cells.getOrNull(albumCol)?.let(::clean).orEmpty() else ""
            val duration = if (durationCol >= 0) TrackText.durationMs(cells.getOrNull(durationCol).orEmpty()) else 0L
            tracks += SourceTrack(title, artist, album, duration, cells.joinToString(", ") { clean(it) })
        }
        return ImportResult(tracks, skipped = skipped, problems = problems, format = "CSV")
    }

    /** Every record of [text], each a list of raw fields. Blank lines are dropped. */
    fun rows(text: String): List<List<String>> {
        val out = ArrayList<List<String>>()
        val row = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        val s = text.removePrefix("\uFEFF")
        val semicolon = !s.contains(',') && s.contains(';')
        fun endField() { row += field.toString(); field.setLength(0) }
        fun endRow() {
            endField()
            if (row.any { it.isNotBlank() }) out += ArrayList(row)
            row.clear()
        }
        while (i < s.length) {
            val c = s[i]
            when {
                quoted -> when {
                    c == '"' && i + 1 < s.length && s[i + 1] == '"' -> { field.append('"'); i++ }
                    c == '"' -> quoted = false
                    else -> field.append(c)
                }
                c == '"' -> quoted = true
                c == ',' || (c == ';' && semicolon) -> endField()
                c == '\r' -> if (i + 1 < s.length && s[i + 1] == '\n') { endRow(); i++ } else endRow()
                c == '\n' -> endRow()
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return out
    }

    private fun clean(cell: String): String = cell.trim().removeSurrounding("\"").trim()
}
