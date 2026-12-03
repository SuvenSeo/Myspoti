/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import app.myspoti.host.android.MyspotiRuntime
import com.music.spotui.data.api.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The only place the transfer writes to Spotify: one new playlist holding the rows the user
 * confirmed. Tracks go in 100 at a time (Spotify's ceiling for one request); a later chunk that
 * fails does not take the playlist or the earlier chunks with it, and the caller says how much
 * arrived.
 */
object TransferWriter {

    private const val CHUNK = 100

    class Result(val playlistUri: String, val added: Int, val failed: Boolean)

    suspend fun createPlaylist(name: String, tracks: List<CatalogTrack>, onProgress: (Int, Int) -> Unit = { _, _ -> }): Result =
        withContext(Dispatchers.IO) {
            val api = MyspotiRuntime.api
            val uri = api.playlists.create(name.trim().ifBlank { "Import" }, null)
            var added = 0
            var failed = false
            for (chunk in tracks.chunked(CHUNK)) {
                val ok = runCatching {
                    api.playlists.addTracks(uri, chunk.map { "spotify:track:${it.id}" })
                }.isSuccess
                if (!ok) { failed = true; break }
                added += chunk.size
                onProgress(added, tracks.size)
            }
            Api.HomeCache.libraryRoot = null
            Result(uri, added, failed)
        }
}
