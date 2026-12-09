/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.api

import app.myspoti.api.MediaCard
import app.myspoti.api.MediaKind
import app.myspoti.api.Shelf

/** Only navigable Spotify card identities reach the UI. Never use titles as identities. */
internal fun homeCardId(card: MediaCard): String? {
    val prefix = when (card.kind) {
        MediaKind.ALBUM -> "spotify:album:"
        MediaKind.ARTIST -> "spotify:artist:"
        MediaKind.PLAYLIST -> "spotify:playlist:"
        MediaKind.SHOW -> "spotify:show:"
        MediaKind.AUDIOBOOK -> if (card.uri.startsWith("spotify:show:")) "spotify:show:" else "spotify:audiobook:"
        MediaKind.EPISODE -> "spotify:episode:"
        MediaKind.CHAPTER -> "spotify:chapter:"
        MediaKind.COLLECTION -> return "liked-songs".takeIf {
            card.uri == "spotify:collection:tracks" ||
                (card.uri.startsWith("spotify:user:") && card.uri.endsWith(":collection") &&
                    card.uri.removePrefix("spotify:user:").removeSuffix(":collection")
                        .any { !it.isWhitespace() && it != ':' })
        }
        else -> return null
    }
    if (!card.uri.startsWith(prefix)) return null
    return card.uri.removePrefix(prefix).takeIf { id -> id.isNotEmpty() && id.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' } }
}

internal fun homeShelves(shelves: List<Shelf>): List<Shelf> {
    val seen = mutableSetOf<Pair<String, List<String>>>()
    return shelves.mapNotNull { shelf ->
        val items = shelf.items.mapNotNull { card -> homeCardId(card)?.let {
            (if (card.kind == MediaKind.COLLECTION) "spotify:collection:tracks" else card.uri) to card
        } }.distinctBy { it.first }
        // Two shelves with the same title but different entries are legitimate, even without a
        // shelf URI. Deduplicate exact repeated content for the same shelf, not its title.
        val label = shelf.uri?.takeIf { it.isNotBlank() } ?: shelf.title.orEmpty()
        if (items.isEmpty() || !seen.add(label to items.map { it.first })) null
        else shelf.copy(items = items.map { it.second })
    }
}
