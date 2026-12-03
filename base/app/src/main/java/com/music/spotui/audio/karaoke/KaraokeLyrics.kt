package com.music.spotui.audio.karaoke

import android.content.Context
import android.util.Base64
import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.Lyrics
import com.music.spotui.di.Graph

/**
 * Lyrics the user timed themselves, kept on the phone as LRC — the same text the editor exports,
 * so what is shown and what is shared never drift apart. Keyed by the track the player knows
 * (a Spotify id or a local file's id), so a track's own timing comes back when it plays again.
 *
 * Nothing here leaves the device: an authored lyric is read by the karaoke stage instead of the
 * fetched one until it is forgotten.
 */
object KaraokeLyrics {
    private const val PREF = "authored_lyrics"

    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun key(trackKey: String): String = Base64.encodeToString(trackKey.toByteArray(), Base64.NO_WRAP)

    /** The user's lyrics for [trackKey], or null when they have written none. */
    fun load(trackKey: String): Lyrics? {
        if (trackKey.isBlank()) return null
        val text = prefs(Graph.app).getString(key(trackKey), null) ?: return null
        val lines = Lrc.parse(text)
        return if (lines.isEmpty()) null else Lyrics(lines, synced = true, provider = "You")
    }

    /** The LRC text as it will be exported, or null when nothing was authored. */
    fun text(trackKey: String): String? =
        if (trackKey.isBlank()) null else prefs(Graph.app).getString(key(trackKey), null)

    fun save(trackKey: String, lines: List<LyricLine>, title: String? = null, artist: String? = null, lengthMs: Long = 0L) {
        if (trackKey.isBlank()) return
        prefs(Graph.app).edit().putString(key(trackKey), Lrc.write(lines, title, artist, lengthMs)).apply()
    }

    fun forget(trackKey: String) {
        if (trackKey.isBlank()) return
        prefs(Graph.app).edit().remove(key(trackKey)).apply()
    }
}
