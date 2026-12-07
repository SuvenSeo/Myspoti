package com.music.spotui.data.library

import org.json.JSONArray
import org.json.JSONObject

/**
 * The playlist backup file ("Back up every playlist", one JSON file) and the M3U export of a
 * single playlist: plain text in, plain text out, so both are tested without a phone.
 *
 * A backup holds every playlist by name with its rows in order (uri, title, artist, album and
 * length); restoring creates the playlists it can and skips the names that already exist, so
 * running a restore twice never doubles anything.
 */
object PlaylistBackup {
    const val FORMAT = "myspoti-playlists"
    const val VERSION = 1

    data class Track(val uri: String, val title: String, val artist: String, val album: String = "", val durationMs: Long = 0L)

    data class Playlist(val name: String, val description: String = "", val tracks: List<Track> = emptyList())

    fun encode(playlists: List<Playlist>, exportedAt: Long = System.currentTimeMillis()): String {
        val array = JSONArray()
        for (p in playlists) {
            val tracks = JSONArray()
            for (t in p.tracks) {
                tracks.put(JSONObject().put("uri", t.uri).put("title", t.title).put("artist", t.artist)
                    .put("album", t.album).put("duration", t.durationMs))
            }
            array.put(JSONObject().put("name", p.name).put("description", p.description).put("tracks", tracks))
        }
        return JSONObject()
            .put("format", FORMAT).put("version", VERSION).put("exportedAt", exportedAt)
            .put("playlists", array)
            .toString(2)
    }

    /** The playlists of a backup file, or null when the text is not one. */
    fun decode(text: String): List<Playlist>? = runCatching {
        val root = JSONObject(text)
        if (root.optString("format") != FORMAT) return null
        val array = root.optJSONArray("playlists") ?: return null
        buildList {
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val rows = o.optJSONArray("tracks")
                val tracks = ArrayList<Track>(rows?.length() ?: 0)
                for (j in 0 until (rows?.length() ?: 0)) {
                    val t = rows?.optJSONObject(j) ?: continue
                    val uri = t.optString("uri")
                    if (uri.isBlank()) continue
                    tracks += Track(uri, t.optString("title"), t.optString("artist"), t.optString("album"), t.optLong("duration"))
                }
                add(Playlist(o.optString("name").ifBlank { "Restored" }, o.optString("description"), tracks))
            }
        }
    }.getOrNull()

    /**
     * One playlist as M3U: a header, the playlist name, then each song as EXTINF plus its Spotify
     * link (players and DJ software read both).
     */
    fun m3u(name: String, tracks: List<Track>): String {
        val sb = StringBuilder()
        sb.append("#EXTM3U\n")
        sb.append("#PLAYLIST:").append(oneLine(name)).append('\n')
        for (t in tracks) {
            val seconds = (t.durationMs / 1000L).coerceAtLeast(0L)
            sb.append("#EXTINF:").append(seconds).append(',')
            sb.append(oneLine(listOf(t.artist, t.title).filter { it.isNotBlank() }.joinToString(" - ")))
            sb.append('\n')
            sb.append(link(t.uri)).append('\n')
        }
        return sb.toString()
    }

    /** `spotify:track:<id>` → the open.spotify.com link; anything else (a phone file) is kept as it is. */
    fun link(uri: String): String {
        val id = if (uri.startsWith("spotify:track:")) uri.removePrefix("spotify:track:") else return uri
        return "https://open.spotify.com/track/$id"
    }

    /** A name safe for a file name, with the date the backup was made. */
    fun fileName(prefix: String, extension: String, nowStr: String): String =
        "$prefix-$nowStr.$extension".replace(Regex("[^A-Za-z0-9._-]"), "-")

    private fun oneLine(s: String): String = s.replace('\n', ' ').replace('\r', ' ').trim()
}
