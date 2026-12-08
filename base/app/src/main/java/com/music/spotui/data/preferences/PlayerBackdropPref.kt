package com.music.spotui.data.preferences

/*
 * "Player background" (Settings > Display, Immersive look): what the page behind the sleeve is made
 * of. The mesh is what the app has always drawn and stays the default; the artwork ground and the
 * two together are the Apple-style options, and the palette decides where a mesh colour comes from.
 */

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val PREF = "settings_prefs"
private const val KEY_STYLE = "player_backdrop"
private const val KEY_PALETTE = "player_backdrop_palette"
private const val KEY_CONTEXT = "player_backdrop_context"

/**
 * What fills the player's page behind the sleeve.
 *
 * [MESH] is the app's own: four soft blobs in the cover's colours. [ARTWORK] is the cover itself,
 * blurred far past recognition, which keeps the image's own light and hue relationships where four
 * swatches only keep its average. [ARTWORK_MESH] puts the blobs over that ground, so the field has
 * the image's light under it and its colours on top. [COVER] is that artwork sharp and edge to edge
 * across the page, the way a full-bleed player shows it, with the scrim that keeps the words
 * legible over it.
 */
enum class PlayerBackdrop { MESH, ARTWORK, ARTWORK_MESH, COVER }

/**
 * Where a mesh colour comes from. [SWATCHES] takes the four most telling colours of the cover and
 * lets them sit where the drift takes them (what the app has always done). [POSITIONAL] reads the
 * cover as a two-by-two grid instead, so each blob starts in the corner of the artwork its colour
 * actually comes from, and the field keeps the composition of the picture.
 */
enum class MeshPaletteMode { SWATCHES, POSITIONAL }

object PlayerBackdropPref {

    /** Read as state wherever the player builds its backdrop, so a change redraws it at once. */
    var style by mutableStateOf(
        PlayerBackdrop.entries.getOrElse(
            prefs(com.music.spotui.di.Graph.app).getInt(KEY_STYLE, PlayerBackdrop.MESH.ordinal),
        ) { PlayerBackdrop.MESH },
    )
        private set

    var palette by mutableStateOf(
        MeshPaletteMode.entries.getOrElse(
            prefs(com.music.spotui.di.Graph.app).getInt(KEY_PALETTE, MeshPaletteMode.SWATCHES.ordinal),
        ) { MeshPaletteMode.SWATCHES },
    )
        private set

    /**
     * Whether the colours of the page a song was played from join the song's own: a playlist then
     * has a colour of its own in the player, not only the sleeve of whatever is playing. Off by
     * default, so the player is unchanged until it is asked for.
     */
    var contextWash by mutableStateOf(prefs(com.music.spotui.di.Graph.app).getBoolean(KEY_CONTEXT, false))
        private set

    /** Whether the player should draw the sleeve as the page and leave its card out. */
    val coverPage: Boolean get() = style == PlayerBackdrop.COVER

    fun setStyle(c: Context, value: PlayerBackdrop) {
        style = value
        prefs(c).edit().putInt(KEY_STYLE, value.ordinal).apply()
    }

    fun setPalette(c: Context, value: MeshPaletteMode) {
        palette = value
        prefs(c).edit().putInt(KEY_PALETTE, value.ordinal).apply()
    }

    fun setContextWash(c: Context, value: Boolean) {
        contextWash = value
        prefs(c).edit().putBoolean(KEY_CONTEXT, value).apply()
    }
}

private fun prefs(c: Context): SharedPreferences = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
