/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import app.myspoti.api.Track
import app.myspoti.host.android.MyspotiRuntime

/** The app's own track search, as a [CatalogSearch]. */
object SpotifyCatalogSearch : CatalogSearch {
    override suspend fun search(query: String, limit: Int): List<CatalogTrack> =
        MyspotiRuntime.api.search.tracks(query, limit = limit).items.map(::catalogTrack)

    fun catalogTrack(track: Track): CatalogTrack = CatalogTrack(
        id = track.uri.substringAfterLast(':'),
        title = track.name,
        artist = track.artists.joinToString(", ") { it.name },
        album = track.album?.name.orEmpty(),
        durationMs = track.durationMs,
    )
}
