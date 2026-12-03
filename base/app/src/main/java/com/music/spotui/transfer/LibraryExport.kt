/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import app.myspoti.api.LibraryFilter
import app.myspoti.api.MediaKind
import app.myspoti.api.Track
import app.myspoti.host.android.MyspotiRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads the account for an export: one playlist, one album, Liked Songs, or everything (Liked
 * Songs and every playlist in the library, each row naming its collection). Reads only; no write
 * to Spotify is ever made here.
 */
object LibraryExport {

    private const val PAGE = 100
    private const val MAX_ROWS = 20_000

    suspend fun playlist(uri: String): List<ExportRow> = withContext(Dispatchers.IO) {
        val api = MyspotiRuntime.api
        val name = runCatching { api.playlists.playlist(uri).name }.getOrDefault("Playlist")
        val out = ArrayList<Track>()
        var offset = 0
        while (out.size < MAX_ROWS) {
            val page = api.playlists.tracks(uri, offset, PAGE)
            out += page.items
            offset = page.nextOffset ?: break
        }
        out.map { row(it, name) }
    }

    suspend fun album(uri: String): List<ExportRow> = withContext(Dispatchers.IO) {
        val api = MyspotiRuntime.api
        val out = ArrayList<Track>()
        var offset = 0
        while (out.size < MAX_ROWS) {
            val page = api.catalog.albumTracks(uri, offset, PAGE)
            out += page.items
            offset = page.nextOffset ?: break
        }
        out.map { row(it, "") }
    }

    suspend fun liked(): List<ExportRow> = withContext(Dispatchers.IO) {
        val api = MyspotiRuntime.api
        val out = ArrayList<Track>()
        var offset = 0
        while (out.size < MAX_ROWS) {
            val page = api.library.likedTracks(offset, PAGE)
            out += page.items.map { it.track }
            offset = page.nextOffset ?: break
        }
        out.map { row(it, "") }
    }

    /** Liked Songs, then every playlist of the library (each row names the playlist it is in). */
    suspend fun wholeLibrary(): List<ExportRow> = withContext(Dispatchers.IO) {
        val rows = ArrayList<ExportRow>()
        rows += liked()
        for ((uri, name) in playlists()) {
            if (rows.size >= MAX_ROWS) break
            val tracks = runCatching { playlist(uri) }.getOrDefault(emptyList())
            rows += tracks.map { it.copy(collection = name) }
        }
        rows
    }

    /** The playlists of the library (name and uri), for the export's source picker. */
    suspend fun playlists(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val api = MyspotiRuntime.api
        val out = ArrayList<Pair<String, String>>()
        var offset = 0
        while (out.size < 2_000) {
            val page = api.library.items(filter = LibraryFilter.PLAYLISTS, offset = offset, limit = 50)
            page.items.filter { it.kind == MediaKind.PLAYLIST }.forEach { out += it.uri to it.name }
            offset = page.nextOffset ?: break
        }
        out
    }

    /** The albums saved in the library (name and uri). */
    suspend fun albums(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val api = MyspotiRuntime.api
        val out = ArrayList<Pair<String, String>>()
        var offset = 0
        while (out.size < 1_000) {
            val page = api.library.items(filter = LibraryFilter.ALBUMS, offset = offset, limit = 50)
            page.items.filter { it.kind == MediaKind.ALBUM }.forEach { out += it.uri to it.name }
            offset = page.nextOffset ?: break
        }
        out
    }

    private fun row(track: Track, collection: String) = ExportRow(
        title = track.name,
        artist = track.artists.joinToString(", ") { it.name },
        album = track.album?.name.orEmpty(),
        durationMs = track.durationMs,
        trackId = track.uri.substringAfterLast(':').takeIf { track.uri.startsWith("spotify:track:") }.orEmpty(),
        collection = collection,
    )
}
