package com.music.spotui.audio.karaoke

/**
 * What the local player's vocal fader follows: the amount to suppress the centre by, or null when
 * the fader is off. Written by [com.music.spotui.data.preferences.VocalFaderPref] and read on the
 * audio thread by [VocalFaderProcessor], as the equalizer's curve and the spatial width are.
 */
object VocalFader {
    @Volatile var current: Float? = null
}
