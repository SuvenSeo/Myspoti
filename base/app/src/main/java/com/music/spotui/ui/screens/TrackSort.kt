package com.music.spotui.ui.screens

import com.music.spotui.data.entity.SongsModel
import app.myspoti.engine.R

/** Text order for sorting (accents ignored): one collator per thread, none is thread-safe. */
private val textOrder = ThreadLocal.withInitial {
    java.text.Collator.getInstance().apply { strength = java.text.Collator.PRIMARY }
}

enum class TrackSort(val label: Int) {
    CUSTOM(R.string.your_library_sort_order_custom),
    TITLE(R.string.track_sort_title),
    ARTIST(R.string.track_sort_artist),
    ALBUM(R.string.track_sort_album),
    DURATION(R.string.track_sort_duration),
    ADDED(R.string.track_sort_added),
    YEAR(R.string.track_sort_year),
    PLAYS(R.string.track_sort_plays);

    internal fun natural(songs: List<SongsModel>, index: Map<String, com.music.spotui.data.index.IndexedItem> = emptyMap()): List<SongsModel> {
        // One collator per thread: sorting runs at every sort change, not at every recomposition.
        val text = textOrder.get() ?: java.text.Collator.getInstance()
        fun item(s: SongsModel) = index["spotify:track:${s.spotifyTrackId}"]
        return when (this) {
            CUSTOM -> songs
            TITLE -> textOrdered(songs, text, SongsModel::title)
            ARTIST -> textOrdered(songs, text, SongsModel::singer, SongsModel::album)
            ALBUM -> textOrdered(songs, text, SongsModel::album, SongsModel::title)
            DURATION -> songs.sortedBy { it.durationMs }
            // Newest first; ISO 8601 dates sort as text.
            ADDED -> songs.sortedByDescending { it.addedAt }
            // The index holds what Spotify does not send per row; its unknown values (0) sort first,
            // so the reversed order puts them last.
            YEAR -> indexedOrder(songs) { com.music.spotui.data.index.IndexRules.yearOf(item(it)) }
            PLAYS -> indexedOrder(songs) { com.music.spotui.data.index.IndexRules.playsOf(item(it)) }
        }
    }
}

// Small lists avoid the extra key storage. On a long list there are far fewer distinct names
// than comparisons, especially when many tracks belong to the same artist or album.
private const val KEYED_SORT_MIN = 128

private fun textOrdered(
    songs: List<SongsModel>, collator: java.text.Collator,
    primary: (SongsModel) -> String, secondary: ((SongsModel) -> String)? = null,
): List<SongsModel> {
    if (songs.size < KEYED_SORT_MIN) return songs.sortedWith { a, b ->
        val first = collator.compare(primary(a), primary(b))
        if (first == 0 && secondary != null) collator.compare(secondary(a), secondary(b)) else first
    }
    val keys = HashMap<String, java.text.CollationKey>()
    fun key(value: String) = keys.getOrPut(value) { collator.getCollationKey(value) }
    return songs.sortedWith { a, b ->
        val first = key(primary(a)).compareTo(key(primary(b)))
        if (first == 0 && secondary != null) key(secondary(a)).compareTo(key(secondary(b))) else first
    }
}

private fun indexedOrder(songs: List<SongsModel>, value: (SongsModel) -> Int): List<SongsModel> =
    // One index lookup and one Spotify URI per row instead of two per comparison.
    songs.map { it to value(it) }.sortedWith(compareBy({ it.second }, { it.first.title })).map { it.first }
