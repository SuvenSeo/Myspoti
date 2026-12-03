/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/** One line of an export; the columns both writers keep. */
data class ExportRow(
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val trackId: String = "",
    /** Which playlist, album or collection it came from; empty when the export is one of them. */
    val collection: String = "",
)

/**
 * CSV and JSON for an export. The CSV is the same header the importer reads back (title, artist,
 * album, duration, Spotify id), so an export is an import. Both escape what a title can contain.
 */
object ExportText {

    const val JSON_VERSION = 1

    fun csv(rows: List<ExportRow>): String {
        val out = StringBuilder()
        out.append("Title,Artist,Album,Duration,Spotify ID,Collection\r\n")
        for (row in rows) {
            out.append(quote(row.title)).append(',')
                .append(quote(row.artist)).append(',')
                .append(quote(row.album)).append(',')
                .append(quote(TrackText.formatDuration(row.durationMs))).append(',')
                .append(quote(row.trackId)).append(',')
                .append(quote(row.collection)).append("\r\n")
        }
        return out.toString()
    }

    fun json(rows: List<ExportRow>, source: String, exportedAt: String): String {
        val root = buildJsonObject {
            put("format", JsonPrimitive("myspoti-transfer"))
            put("version", JsonPrimitive(JSON_VERSION))
            put("source", JsonPrimitive(source))
            put("exportedAt", JsonPrimitive(exportedAt))
            put("count", JsonPrimitive(rows.size))
            put("tracks", buildJsonArray {
                for (row in rows) add(buildJsonObject {
                    put("title", JsonPrimitive(row.title))
                    put("artist", JsonPrimitive(row.artist))
                    put("album", JsonPrimitive(row.album))
                    put("durationMs", JsonPrimitive(row.durationMs))
                    put("duration", JsonPrimitive(TrackText.formatDuration(row.durationMs)))
                    put("id", JsonPrimitive(row.trackId))
                    if (row.collection.isNotBlank()) put("collection", JsonPrimitive(row.collection))
                })
            })
        }
        return root.toString()
    }

    private fun quote(value: String): String {
        val needs = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' || it == ';' }
        return if (needs) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }
}
