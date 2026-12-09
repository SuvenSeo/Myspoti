/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.di.Graph

/** Opt-in Immersive Home, album continuity, listening lyrics and setlist presentation. */
object ImmersiveEditionPref {
    private const val KEY = "immersive_edition"

    var on by mutableStateOf(prefs(Graph.app).getBoolean(KEY, false))
        private set

    fun set(context: Context, value: Boolean) {
        on = value
        prefs(context).edit().putBoolean(KEY, value).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
}
