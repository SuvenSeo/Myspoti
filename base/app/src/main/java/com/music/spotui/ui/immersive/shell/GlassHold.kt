/*
 * Myspoti (https://github.com/kota-zo/myspoti), GPL-3.0.
 * Reuse requires credit to Myspoti, these notices kept, and your full source published under GPL-3.0.
 */
package com.music.spotui.ui.immersive.shell

import androidx.compose.runtime.mutableIntStateOf

/**
 * How many modal sheets are covering the page right now.
 *
 * A sheet is drawn in its own window over a page that keeps animating: the player's playing bars and
 * seek bar redraw it fifteen times a second, so the page's recording changed at that rate and every
 * glass surface sampling it — the sheet's own blurred material included — re-ran its colour matrix,
 * blur and lens for each of those frames. Scrolling the sheet then paid for that effect chain *and*
 * its own rows, which is what made a sheet over the player feel so much heavier than the same sheet
 * over a still page.
 *
 * While a sheet holds the page ([held]), the page recording no longer tells its readers that it
 * moved: the glass keeps the layer it last recorded. What is under the scrim is a blurred, dimmed
 * page that nobody is watching move, so the frozen layer is indistinguishable — and the sheet
 * composites its own surfaces instead of re-running the page-wide effects.
 */
object GlassHold {
    private val holders = mutableIntStateOf(0)

    /** True while a sheet covers the page. Read it to stop per-frame work that nobody can see. */
    val held: Boolean get() = holders.intValue > 0

    fun enter() { holders.intValue++ }

    fun exit() { if (holders.intValue > 0) holders.intValue-- }
}
