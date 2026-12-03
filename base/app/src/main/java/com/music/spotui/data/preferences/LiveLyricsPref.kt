package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val PREF = "settings_prefs"
private const val KEY = "live_lyrics"

/**
 * "Live lyrics" (Settings > Playback): while a song plays, the line on screen is shown in a
 * Live Update notification, on Android 16 and later. Off on older phones, where nothing shows
 * (the media notification is unchanged everywhere).
 */
object LiveLyricsPref {

    var on by mutableStateOf(com.music.spotui.di.Graph.app.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY, true))
        private set

    fun set(c: Context, value: Boolean) {
        on = value
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }
}
