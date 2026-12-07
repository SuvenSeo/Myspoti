/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.di.Graph

/**
 * The party screen on the TV: off until the host turns it on, since it opens a port on the home
 * network. The port can be changed for a router that already uses the default one; [trust]
 * decides whether the room's votes skip a song by themselves or wait for the host.
 */
object PartyPref {
    private const val PREF = "party"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    var on by mutableStateOf(prefs(Graph.app).getBoolean("on", false))
        private set
    var port by mutableStateOf(prefs(Graph.app).getInt("port", com.music.spotui.party.PartyHost.DEFAULT_PORT))
        private set
    var trust by mutableStateOf(prefs(Graph.app).getBoolean("trust", false))
        private set
    /** Whether the queue follows the room's votes: the most voted party song plays next. */
    var autoOrder by mutableStateOf(prefs(Graph.app).getBoolean("auto_order", true))
        private set

    fun set(c: Context, value: Boolean) { on = value; prefs(c).edit().putBoolean("on", value).apply() }
    fun setPort(c: Context, value: Int) { port = value.coerceIn(1024, 65535); prefs(c).edit().putInt("port", port).apply() }
    fun setTrust(c: Context, value: Boolean) { trust = value; prefs(c).edit().putBoolean("trust", value).apply() }
    fun setAutoOrder(c: Context, value: Boolean) { autoOrder = value; prefs(c).edit().putBoolean("auto_order", value).apply() }
}
