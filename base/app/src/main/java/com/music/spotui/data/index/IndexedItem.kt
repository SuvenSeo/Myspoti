package com.music.spotui.data.index

/** What a row of the library index stands for. Folders are not indexed: they hold other rows. */
enum class IndexKind { TRACK, ALBUM, ARTIST, PLAYLIST, SHOW }

/**
 * One row of the local library index, keyed by its Spotify uri in [LibraryIndex].
 *
 * The list is rebuilt from the library calls the app already makes (the library list, Liked Songs,
 * shows) and kept on the phone; the index adds what Spotify does not send per row — plays counted
 * on this phone, whether a file is downloaded, and the user's own tags and AI correction — and
 * holds them across restarts. Unknown values stay at their zero ("0", "", empty) rather than being
 * guessed: the sort puts them last.
 */
data class IndexedItem(
    val uri: String,
    val kind: IndexKind,
    val name: String = "",
    /** Every credited artist, in Spotify's order. */
    val artists: List<String> = emptyList(),
    val album: String = "",
    val durationMs: Long = 0L,
    val explicit: Boolean = false,
    /** Added to the library (ISO 8601), as Spotify reports it. */
    val addedAt: String = "",
    /** The newest listen of this track on this phone, in epoch ms (0 when never). */
    val lastPlayed: Long = 0L,
    /** Listens counted on this phone (30 s or more each, [com.music.spotui.data.local.ListenHistory]). */
    val playCount: Int = 0,
    val downloaded: Boolean = false,
    val genres: List<String> = emptyList(),
    /** Release year, when a source names it; 0 when unknown. */
    val year: Int = 0,
    /** The user's own tags, as typed (compared without case). */
    val tags: List<String> = emptyList(),
    /** [AiSuspect]'s guess at the last index. */
    val aiSuspect: Boolean = false,
    /** The user said this is not AI: the guess is never shown again. */
    val aiCleared: Boolean = false,
    /**
     * Where this row was read from: "library", "shows", "liked", "album". A rebuild only forgets
     * the rows of its own source, so Liked Songs reconciling its tracks does not drop what an
     * album page added, and an album's year survives the library list being read again.
     */
    val sources: List<String> = emptyList(),
) {
    /** The badge the rows draw: a guess the user has not corrected. */
    val guessedAi: Boolean get() = aiSuspect && !aiCleared

    companion object {
        /** `spotify:track:<id>` → `<id>`, or "" for anything else. */
        fun trackId(uri: String): String = if (uri.startsWith("spotify:track:")) uri.removePrefix("spotify:track:") else ""
    }
}
