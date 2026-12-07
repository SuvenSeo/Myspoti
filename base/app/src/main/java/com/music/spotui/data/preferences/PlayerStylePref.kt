package com.music.spotui.data.preferences

/*
 * "Player style" (Settings > Display, both looks): the player as it was before 2.9 (Original), or
 * the sleeve-as-page player (Full bleed). Original by default.
 */

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val PREF = "settings_prefs"
private const val KEY = "player_style"

/**
 * The three players: [ORIGINAL] is the one the app had before 2.9, [FULL_BLEED] the sleeve as the
 * page, [GLASS] the same page with the words and every control on one plate of the app's glass.
 */
enum class PlayerStyle {
    ORIGINAL, FULL_BLEED, GLASS;

    companion object {
        /** The stored style; nothing stored (or a value from a later version) gives [ORIGINAL]. */
        fun of(name: String?): PlayerStyle = entries.firstOrNull { it.name == name } ?: ORIGINAL
    }
}

object PlayerStylePref {

    /** The chosen player, as Compose state: the open player redraws when it changes (both looks). */
    var style by mutableStateOf(PlayerStyle.of(prefs(com.music.spotui.di.Graph.app).getString(KEY, null)))
        private set

    /** The sleeve-as-page player; false is the player as it was. */
    val fullBleed: Boolean get() = style == PlayerStyle.FULL_BLEED

    /** The glass player: the sleeve as the page, with the controls on one plate of glass over it. */
    val glass: Boolean get() = style == PlayerStyle.GLASS

    fun set(c: Context, value: PlayerStyle) {
        style = value
        prefs(c).edit().putString(KEY, value.name).apply()
    }
}

private fun prefs(c: Context): SharedPreferences = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
