/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive.lyrics

/** An edition-only presentation policy. It neither changes the playhead nor edits the lyric timing. */
internal object LyricsListeningFocus {
    fun applies(edition: Boolean, synced: Boolean, browsing: Boolean): Boolean =
        edition && synced && !browsing

    fun scrollTarget(active: Int, upcoming: Int, reduceMotion: Boolean): Int =
        if (reduceMotion || upcoming < 0) active else upcoming

    /** A line about to be sung stays easier to read than a similarly distant line left behind. */
    fun rowAlpha(activeRow: Int, index: Int, selected: Boolean): Float = when {
        selected || activeRow < 0 || activeRow == index -> 1f
        index - activeRow == 1 -> 0.88f
        index - activeRow == 2 -> 0.81f
        else -> 0.75f
    }

    /** The highlight follows the audible line, not the leading scroll target. */
    fun showCue(isActive: Boolean, isGap: Boolean, selected: Boolean): Boolean =
        isActive && !isGap && !selected
}
