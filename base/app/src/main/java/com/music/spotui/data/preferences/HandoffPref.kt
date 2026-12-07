/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.preferences

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.di.Graph
import java.util.UUID

/**
 * Phone ↔ desktop handoff: off until the user turns it on, because it opens a port on the home
 * network. The device id is kept so the other phone can tell the two apart on the discovery list.
 */
object HandoffPref {
    private const val PREF = "handoff"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    var on by mutableStateOf(prefs(Graph.app).getBoolean("on", false))
        private set

    /** This device's name for the other side: the model, or a stable fallback. */
    val deviceName: String
        get() = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android phone"

    val deviceId: String = prefs(Graph.app).getString("device_id", null) ?: UUID.randomUUID().toString().also { id ->
        prefs(Graph.app).edit().putString("device_id", id).apply()
    }

    fun set(context: Context, value: Boolean) {
        on = value
        prefs(context).edit().putBoolean("on", value).apply()
    }
}
