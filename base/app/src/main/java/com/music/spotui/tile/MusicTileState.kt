package com.music.spotui.tile

/**
 * What the Quick Settings tile offers for the player's state. A song on screen makes it a
 * play / pause button; with nothing there, tapping it opens the app (nothing plays in a tile).
 */
data class MusicTileState(val playing: Boolean, val hasSong: Boolean) {

    enum class Action { OPEN, TOGGLE }

    val action: Action get() = if (hasSong) Action.TOGGLE else Action.OPEN

    /** The tile is lit while a song actually plays; a pause keeps it off, as Quick Settings expect. */
    val active: Boolean get() = playing && hasSong

    /** The button drawn for the next tap. */
    val showsPause: Boolean get() = active
}
