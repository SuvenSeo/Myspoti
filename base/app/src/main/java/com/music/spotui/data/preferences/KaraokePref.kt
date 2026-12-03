package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The lyrics panel's karaoke stage: oversized lines, the words lit as they are sung, the next
 * line ghosted under them. Off by default — the panel's reading view is the one most songs want —
 * and kept across launches.
 */
object KaraokePref {
    private const val PREF = "karaoke_prefs"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    var on by mutableStateOf(prefs(com.music.spotui.di.Graph.app).getBoolean("on", false))
        private set

    fun set(c: Context, value: Boolean) {
        on = value
        prefs(c).edit().putBoolean("on", value).apply()
    }
}
