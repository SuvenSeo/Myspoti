package com.music.spotui.audio.dj

import com.music.spotui.di.LocalPlayer
import com.music.spotui.di.SongPlayer

/**
 * The music under a DJ line: held to a fraction of its level while the voice speaks, through the
 * app's own volume path — the Web Player's volume for Spotify songs, the file player's own gain for
 * local files — and put back at the level the user set when the line ends.
 *
 * Nothing is paused and nothing moves: the song keeps its place, so the line lands in the
 * transition the player already runs (AutoMix, the crossfade) instead of interrupting it.
 */
object MusicDuck {
    /** About −14 dB: the voice is clearly over the music, which is still there under it. */
    const val LEVEL = 0.20f

    fun duck() = set(LEVEL)

    fun restore() = set(1f)

    private fun set(level: Float) {
        // Both are put in step: a source that changes under a line must not leave the other one held.
        if (LocalPlayer.active.value) {
            SongPlayer.setDjDuck(1f)
            LocalPlayer.setDjDuck(level)
        } else {
            LocalPlayer.setDjDuck(1f)
            SongPlayer.setDjDuck(level)
        }
    }
}
