/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.di.Graph

/** Experimental Home finish. Existing Immersive Edition layouts are unchanged by default. */
object ImmersiveHomeGlassPref {
    private const val KEY = "immersive_home_glass"

    var on by mutableStateOf(prefs(Graph.app).getBoolean(KEY, false))
        private set

    fun set(context: Context, value: Boolean) {
        on = value
        prefs(context).edit().putBoolean(KEY, value).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
}
