package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.di.Graph

/**
 * Which services listens are reported to. Off until the user turns one on in Settings > History;
 * connecting a service turns its switch on, disconnecting it turns it off.
 */
object ScrobblePref {
    private const val PREF = "scrobbling"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    var lastFm by mutableStateOf(prefs(Graph.app).getBoolean("lastfm", false))
        private set
    var listenBrainz by mutableStateOf(prefs(Graph.app).getBoolean("listenbrainz", false))
        private set

    fun setLastFm(c: Context, value: Boolean) { lastFm = value; prefs(c).edit().putBoolean("lastfm", value).apply() }
    fun setListenBrainz(c: Context, value: Boolean) { listenBrainz = value; prefs(c).edit().putBoolean("listenbrainz", value).apply() }
}
