package com.music.spotui.audio.karaoke

/**
 * The one place that decides whether the microphone may be open, so the recording rule is a
 * function to read and a function to test rather than a handful of `if`s spread over the stage.
 *
 * The mic is open only while all of these hold: the karaoke stage is on screen, the song is
 * playing, the app is in the foreground, the singer is singing timed words, and the microphone
 * permission is granted. Anything else closes it — and because [gate] is checked on every pause,
 * background transition and composition change, it closes within a tick of any of them.
 */
enum class MicGate { OPEN, PANEL_CLOSED, BACKGROUND, PAUSED, NO_TIMING, NO_PERMISSION }

object KaraokeMicGate {
    /** A song whose lyrics are all untimed has nothing to score against. */
    const val MIN_TIMED_LINES = 2

    /**
     * Ordered so the most fundamental reason wins: a closed panel is closed whatever else is true,
     * and the UI can explain the first reason it is given.
     */
    fun gate(
        panelOpen: Boolean,
        playing: Boolean,
        foreground: Boolean,
        permitted: Boolean,
        timedLines: Int,
    ): MicGate = when {
        !panelOpen -> MicGate.PANEL_CLOSED
        !foreground -> MicGate.BACKGROUND
        !playing -> MicGate.PAUSED
        timedLines < MIN_TIMED_LINES -> MicGate.NO_TIMING
        !permitted -> MicGate.NO_PERMISSION
        else -> MicGate.OPEN
    }
}
