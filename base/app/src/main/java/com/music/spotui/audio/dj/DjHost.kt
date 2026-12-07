package com.music.spotui.audio.dj

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.music.spotui.data.dj.DjCue
import com.music.spotui.data.dj.DjDecision
import com.music.spotui.data.dj.DjFacts
import com.music.spotui.data.dj.DjFactsBuilder
import com.music.spotui.data.dj.DjLine
import com.music.spotui.data.dj.DjLineGenerator
import com.music.spotui.data.dj.DjListen
import com.music.spotui.data.dj.DjSilent
import com.music.spotui.data.dj.DjStrength
import com.music.spotui.data.dj.DjTemplate
import com.music.spotui.data.index.LibraryIndex
import com.music.spotui.data.local.ListenHistory
import com.music.spotui.data.preferences.DjPref
import com.music.spotui.di.Graph
import com.music.spotui.di.LocalPlayer
import com.music.spotui.di.SongPlayer
import com.music.spotui.ui.components.DjLineText

/** What the DJ needs to know about a song: its own, its album's, the list it came from. */
internal data class DjTrackInfo(
    val key: String,
    val title: String,
    val artist: String,
    val album: String,
    val episode: Boolean,
    val playlist: String?,
)

/**
 * The DJ's place in the player: it watches the last seconds of each song, asks [DjCue] whether a
 * line may be said about the one after it, fills it from the phone's own history ([DjFactsBuilder],
 * [DjLineGenerator]) and hands it to [DjSpeaker]. All of that decision is in the `data/dj` rules,
 * which are tested; this object only carries state the rules need (what was said where) and does
 * the reading off the main thread.
 *
 * A line is spoken over the end of the playing song, so the transition into the next one (AutoMix
 * or the crossfade) is already handling the music: nothing is paused and nothing is cut.
 */
object DjHost {
    private const val TAG = "DjHost"
    private val main = Handler(Looper.getMainLooper())
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "dj-facts").apply { isDaemon = true } }

    private var watching = false
    private var evaluating = false
    private var seenTrack: String? = null
    private var previousTrack: String? = null
    private var cuedTrack: String? = null
    private var lastSpokenAtTrack: String? = null
    private var lastLineAt = 0L
    private var lastTemplate: DjTemplate? = null
    private var skippedAt = 0L

    /** The strength changed in the settings or the player: the voice is prepared, or let go. */
    fun onStrengthChanged() {
        if (DjPref.strength == DjStrength.OFF) stop() else start()
    }

    fun start() {
        if (DjPref.strength == DjStrength.OFF) return
        DjSpeaker.warm(Graph.app)
        if (watching) return
        watching = true
        main.post(watch)
    }

    fun stop() {
        main.removeCallbacks(watch)
        watching = false
        DjSpeaker.cancel()
    }

    /** The user tapped next/previous: a line playing is cut, and nothing new starts for a moment. */
    fun userSkipped() {
        skippedAt = SystemClock.elapsedRealtime()
        DjSpeaker.cancel()
    }

    /**
     * A line was spoken for this transition, or a track went by without one: what "twice in a row"
     * and the disc's light are read from. Called by the player when the song itself changes.
     */
    fun onTrackChanged(uri: String) {
        if (uri == seenTrack) return
        previousTrack = seenTrack
        seenTrack = uri
        main.post(watch)
    }

    private val watch = object : Runnable {
        override fun run() {
            runCatching { tick() }
            if (DjPref.strength != DjStrength.OFF && SongPlayer.isPlaying()) {
                main.postDelayed(this, 1_000)
            } else {
                watching = false
            }
        }
    }

    private fun tick() {
        val now = SongPlayer.nowPlaying.value
        if (now.uri != seenTrack) {
            previousTrack = seenTrack
            seenTrack = now.uri
        }
        if (DjPref.strength == DjStrength.OFF) return
        val uri = now.uri
        if (uri.isBlank() || uri == cuedTrack || evaluating) return
        val position = SongPlayer.getCurrentPosition()
        val duration = SongPlayer.getDuration()
        if (!DjCue.inLeadWindow(position, duration)) return
        val current = currentTrack(now) ?: return
        val next = nextTrack(now) ?: return
        evaluating = true
        io.execute {
            val facts = runCatching { factsFor(next) }.getOrNull()
            main.post {
                evaluating = false
                if (facts == null) return@post
                speak(uri, current, next, facts, position, duration)
            }
        }
    }

    /** The facts for [track], from the phone's index and listening history (this runs off the main thread). */
    private fun factsFor(track: DjTrackInfo): DjFacts {
        val item = LibraryIndex.item(track.key)
        val listens = ListenHistory.all().map {
            DjListen(
                key = it.key, title = it.title, artist = it.artist, album = it.album,
                atMs = it.atMs, startedAtMs = it.startedAtMs, episode = it.episode == true,
            )
        }
        return DjFactsBuilder.build(
            key = track.key, title = track.title, artist = track.artist, album = track.album,
            itemPlayCount = item?.playCount ?: 0,
            itemLastPlayedMs = item?.lastPlayed ?: 0L,
            addedAtMs = com.music.spotui.data.dj.DjDates.parse(item?.addedAt),
            listens = listens,
            nowMs = System.currentTimeMillis(),
            playlist = track.playlist,
        )
    }

    private fun speak(uri: String, current: DjTrackInfo, next: DjTrackInfo, facts: DjFacts, position: Long, duration: Long) {
        if (seenTrack != uri) return
        val line: DjLine? = DjLineGenerator.pick(facts, DjPref.strength, avoid = lastTemplate)
        val casting = SongPlayer.activeDevice.value != null || com.music.spotui.cast.CastPlayback.active
        val input = DjCue.Input(
            strength = DjPref.strength,
            line = line,
            ttsReady = DjSpeaker.ready,
            headphonesRequired = DjPref.headphonesOnly,
            headphonesAttached = DjAudio.headphonesAttached(Graph.app),
            adPlaying = SongPlayer.adPlaying,
            nextIsAd = false,
            episode = current.episode,
            nextIsEpisode = next.episode,
            playing = SongPlayer.isPlaying(),
            trackKey = uri,
            previousTrackKey = previousTrack,
            lastSpokenAtTrack = lastSpokenAtTrack,
            msSinceLastLine = SystemClock.elapsedRealtime() - lastLineAt,
            cuedThisTrack = uri == cuedTrack,
            positionMs = position,
            durationMs = duration,
            userSkipped = SystemClock.elapsedRealtime() - skippedAt < DjCue.MIN_GAP_MS,
            // A DJ is the phone's own: it does not talk over the room's speakers from a device that cast it away.
            casting = casting,
        )
        when (val decision = DjCue.decide(input)) {
            is DjDecision.Speak -> {
                val text = DjLineText.of(Graph.app, decision.line)
                if (DjSpeaker.announce(Graph.app, text)) {
                    cuedTrack = uri
                    lastSpokenAtTrack = uri
                    lastLineAt = SystemClock.elapsedRealtime()
                    lastTemplate = decision.line.template
                }
            }
            is DjDecision.Silent -> if (decision.reason != DjSilent.NOT_YET) lastDecision = decision.reason
        }
    }

    /** The last reason the DJ kept quiet (the player's log and a tester's report read it). */
    var lastDecision: DjSilent? = null
        private set

    private fun currentTrack(now: SongPlayer.NowPlaying): DjTrackInfo? {
        val song = SongPlayer.djSong ?: return null
        return DjTrackInfo(
            key = now.uri,
            title = song.title,
            artist = song.singer,
            album = song.album,
            episode = now.uri.startsWith("spotify:episode:") || song.isEpisode,
            playlist = playlistOf(now),
        )
    }

    private fun nextTrack(now: SongPlayer.NowPlaying): DjTrackInfo? {
        if (LocalPlayer.active.value) {
            val t = LocalPlayer.upcoming().firstOrNull()?.second ?: return null
            return DjTrackInfo(
                key = "local:${t.id}", title = t.title, artist = t.artist, album = t.album,
                episode = t.speech, playlist = playlistOf(now),
            )
        }
        val next = SongPlayer.nextSongForDj() ?: return null
        val key = if (next.spotifyTrackId.isNotBlank()) "spotify:track:${next.spotifyTrackId}" else "local:${next.id}"
        return DjTrackInfo(
            key = key, title = next.title, artist = next.singer, album = next.album,
            episode = next.isEpisode, playlist = playlistOf(now),
        )
    }

    /** The playlist's name, when the song was started from a playlist (never "Liked Songs" or an album). */
    private fun playlistOf(now: SongPlayer.NowPlaying): String? {
        if (!now.contextUri.startsWith("spotify:playlist:")) return null
        return now.contextName.takeIf { it.isNotBlank() }
    }
}
