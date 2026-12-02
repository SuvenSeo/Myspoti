package com.music.spotui.data.preferences

/*
 * "Apple Music style pages" (Settings > Display, both looks): the collection pages (an album, a
 * playlist, Liked Songs) as the Apple Music app draws them — the sleeve full width under the
 * status bar, the page's colour taken from it, the play button as a white pill between two round
 * buttons, the description clamped with MORE, the numbered list on the wash. Off by default: the
 * pages this app always had stay as they are until it is turned on.
 */

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val PREF = "settings_prefs"
private const val KEY = "apple_pages"

object ApplePagesPref {

    /** As Compose state: a page drawn with it redraws when it changes. */
    var on by mutableStateOf(prefs(com.music.spotui.di.Graph.app).getBoolean(KEY, false))
        private set

    fun set(c: Context, value: Boolean) {
        on = value
        prefs(c).edit().putBoolean(KEY, value).apply()
    }
}

private fun prefs(c: Context): SharedPreferences = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
