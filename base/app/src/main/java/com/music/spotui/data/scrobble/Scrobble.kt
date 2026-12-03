package com.music.spotui.data.scrobble

import com.music.spotui.data.local.ListenHistory

/** The services a listen can be reported to. [key] is what the queue file stores. */
enum class ScrobbleService(val key: String) {
    LASTFM("lastfm"),
    LISTENBRAINZ("listenbrainz");

    companion object {
        fun of(key: String?): ScrobbleService? = entries.firstOrNull { it.key == key }
    }
}

/**
 * One listen waiting to be reported: what a scrobbler needs, and which services already took it.
 * [startedAtSec] is when the song started, as both services require; [id] is derived from the
 * song and that instant, so the same listen is never queued or sent twice (an offline queue that
 * is replayed after a restart).
 */
data class ScrobbleEntry(
    val id: String,
    val artist: String,
    val title: String,
    val album: String,
    val durationSec: Int,
    val startedAtSec: Long,
    val source: String,
    val sent: Set<ScrobbleService> = emptySet(),
) {
    val pending: Boolean get() = ScrobbleService.entries.any { it !in sent }
}

/**
 * Whether a listen counts: at least 30 s played and at least half the track (Last.fm's rule, the
 * one the recap already uses), and a track longer than 30 s. A skip under 30 s is kept in the
 * history but is not counted, and is never scrobbled.
 */
object ScrobbleRule {
    const val MIN_PLAYED_MS = 30_000L
    const val MIN_TRACK_SEC = 30

    fun counts(playedMs: Long, durationMs: Long?): Boolean =
        playedMs >= MIN_PLAYED_MS && (durationMs == null || durationMs <= 0L || playedMs * 2 >= durationMs)

    /** A play that may be queued: counted, a song rather than an episode, and with a name to send. */
    fun of(listen: ListenHistory.Listen, source: String = listen.source.name): ScrobbleEntry? {
        if (listen.episode == true) return null
        if (!counts(listen.playedMs, listen.durationMs)) return null
        if (listen.title.isBlank() || listen.artist.isBlank()) return null
        val durationSec = ((listen.durationMs ?: 0L) / 1000L).toInt()
        if (durationSec in 1..MIN_TRACK_SEC) return null
        val startedAtSec = ((listen.atMs - listen.playedMs).coerceAtLeast(0L)) / 1000L
        return ScrobbleEntry(
            id = "${listen.key}@$startedAtSec",
            artist = listen.artist,
            title = listen.title,
            album = listen.album,
            durationSec = durationSec,
            startedAtSec = startedAtSec,
            source = source,
        )
    }
}
