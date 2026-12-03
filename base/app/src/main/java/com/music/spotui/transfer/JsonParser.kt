/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/**
 * JSON read the shapes a user actually has: a plain list of {title, artist, album}, the objects
 * Spotify's "Download your data" carries (playlists[].items[].track.trackName, the extended
 * streaming history's master_metadata_*), and anything close to them. Unknown keys are ignored.
 */
object JsonParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val TITLES = listOf("title", "trackName", "track_name", "master_metadata_track_name", "song", "songName", "name")
    private val ARTISTS = listOf("artist", "artistName", "artist_name", "master_metadata_album_artist_name", "artists", "albumArtist", "singer")
    private val ALBUMS = listOf("album", "albumName", "album_name", "master_metadata_album_album_name")
    private val DURATIONS = listOf("durationMs", "duration_ms", "duration", "length", "msPlayed", "ms_played", "time")

    fun parse(text: String): ImportResult {
        val root = runCatching { json.parseToJsonElement(text.trim().removePrefix("\uFEFF")) }.getOrNull()
            ?: return ImportResult(emptyList(), problems = listOf("Not valid JSON."), format = "JSON")
        val tracks = ArrayList<SourceTrack>()
        var skipped = 0
        collect(root, tracks, 0).let { skipped = it }
        return ImportResult(tracks, skipped = skipped, format = "JSON")
    }

    /** Appends every track found under [node]; returns how many objects looked like rows but had no title. */
    private fun collect(node: JsonElement, out: MutableList<SourceTrack>, depth: Int): Int {
        if (depth > 8) return 0
        when (node) {
            is JsonArray -> {
                var skipped = 0
                for (item in node) skipped += collect(item, out, depth + 1)
                return skipped
            }
            is JsonObject -> {
                val nested = node.entries.any { (key, value) ->
                    key.lowercase() in ROW_HOLDERS && (value is JsonArray || value is JsonObject)
                }
                val own = if (nested) null else trackOf(node)
                if (own != null) { out += own; return 0 }
                var skipped = 0
                for ((key, value) in node) {
                    if (value is JsonArray || value is JsonObject) {
                        if (key.lowercase() in CONTAINERS) skipped += collect(value, out, depth + 1)
                    }
                }
                return skipped
            }
            else -> return 0
        }
    }

    private val CONTAINERS = setOf(
        "tracks", "items", "songs", "library", "playlists", "data", "history", "list",
        "playlist", "track", "album", "content", "entries", "results",
    )

    /** Keys whose value is a list or an object of rows: the object holding them is a wrapper, not a track. */
    private val ROW_HOLDERS = setOf("tracks", "items", "songs", "library", "playlists", "episodes", "history", "data", "results")

    private fun trackOf(obj: JsonObject): SourceTrack? {
        val title = text(obj, TITLES) ?: return null
        if (title.isBlank()) return null
        val artist = text(obj, ARTISTS).orEmpty()
        val album = text(obj, ALBUMS).orEmpty()
        val duration = durationOf(obj)
        return SourceTrack(title.trim(), artist.trim(), album.trim(), duration, origin = "$title$SEP$artist")
    }

    private fun durationOf(obj: JsonObject): Long {
        for (key in DURATIONS) {
            val v = obj[key] ?: continue
            if (v !is JsonPrimitive) continue
            if (v.isString) {
                val ms = TrackText.durationMs(v.content)
                if (ms > 0) return ms
            } else {
                val n = v.longOrNull ?: continue
                if (n > 0) return if (key.endsWith("_ms") || key == "durationMs" || n >= 100_000) n else n * 1000
            }
        }
        return 0L
    }

    /** The first of [keys] holding text; an array of strings or of {name} objects reads as a list. */
    private fun text(obj: JsonObject, keys: List<String>): String? {
        for (key in keys) {
            val v = obj.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value ?: continue
            when (v) {
                is JsonPrimitive -> if (v.isString && v.content.isNotBlank()) return v.content
                is JsonArray -> {
                    val names = v.mapNotNull { item ->
                        when (item) {
                            is JsonPrimitive -> item.content.takeIf { it.isNotBlank() && it != "null" }
                            is JsonObject -> (item["name"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                            else -> null
                        }
                    }
                    if (names.isNotEmpty()) return names.joinToString(", ")
                }
                is JsonObject -> (v["name"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }?.let { return it }
                else -> Unit
            }
        }
        return null
    }

    private const val SEP = "\u0001"
}
