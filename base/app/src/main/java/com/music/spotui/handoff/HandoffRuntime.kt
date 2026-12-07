/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.handoff

import android.os.Handler
import android.os.Looper
import app.myspoti.handoff.HandoffAction
import app.myspoti.handoff.HandoffQueueItem
import app.myspoti.handoff.HandoffResumePoint
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.di.Graph
import com.music.spotui.di.SongPlayer

/**
 * The bridge between the handoff protocol and the app's player: the live resume point the
 * publisher writes, and what a take-over does here. Every play/pause/seek goes through
 * [SongPlayer], the same facade the screens use.
 */
internal object HandoffRuntime {
    private const val MAX_QUEUE = 25

    fun resumePoint(): HandoffResumePoint {
        val song = Graph.currentSongState
        val nowPlaying = SongPlayer.nowPlaying.value
        val queue = SongPlayer.engineQueue.value.queued.take(MAX_QUEUE).map {
            HandoffQueueItem(
                uri = it.uri,
                title = it.song.title,
                artist = it.song.singer,
                cover = it.song.coverUri,
            )
        }
        return HandoffResumePoint(
            trackUri = nowPlaying.uri,
            title = song.title.value,
            artist = song.singer.value,
            cover = song.coverUri.value,
            positionMs = SongPlayer.getCurrentPosition().coerceAtLeast(0L),
            durationMs = SongPlayer.getDuration().coerceAtLeast(0L),
            playing = song.playingState.value,
            contextUri = nowPlaying.contextUri,
            contextName = nowPlaying.contextName,
            queue = queue,
            publishedAtMs = System.currentTimeMillis(),
        )
    }

    fun pause() = SongPlayer.pause(by = "handoff")

    fun play() = SongPlayer.play(by = "handoff")

    fun seek(positionMs: Long) = SongPlayer.seekTo(positionMs.coerceAtLeast(0L))

    fun queue(items: List<HandoffQueueItem>) {
        val songs = items.mapNotNull { it.toSong() }
        if (songs.isNotEmpty()) SongPlayer.queueSongs(songs, next = false) { }
    }

    /**
     * The other device's music, here: the same song at the same position, in its saved context,
     * its queue back when the context does not rebuild it. False when the point names no song.
     */
    fun applyTakeOver(point: HandoffResumePoint): Boolean {
        val uri = point.trackUri
        if (!uri.startsWith("spotify:track:") && !uri.startsWith("spotify:episode:")) return false
        val songs = point.queue.mapNotNull { it.toSong() }.take(MAX_QUEUE)
        val context = point.contextUri.takeIf { it.isNotBlank() }
        SongPlayer.playSong(
            uri,
            contextUri = context,
            songs = songs.takeIf { it.isNotEmpty() },
            positionMs = point.positionMs.coerceAtLeast(0L),
        )
        // No context means Spotify starts this one song alone: the rows that followed are queued
        // once its play has been sent.
        if (context == null && songs.isNotEmpty()) {
            Handler(Looper.getMainLooper()).postDelayed({
                SongPlayer.queueSongs(songs.filter { it.url != uri }, next = false) { }
            }, 800L)
        }
        return true
    }

    private fun HandoffQueueItem.toSong(): SongsModel? {
        if (uri.isBlank()) return null
        return SongsModel(
            id = 0,
            title = title,
            album = "",
            singer = artist,
            coverUri = cover,
            url = uri,
            spotifyTrackId = uri.removePrefix("spotify:track:").substringBefore('|'),
        )
    }
}
