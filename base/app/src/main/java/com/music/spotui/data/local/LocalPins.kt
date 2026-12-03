package com.music.spotui.data.local

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Rows pinned on this phone beyond what Spotify will pin. Spotify's library pins a few rows
 * (four, per level, in the Web Player) and refuses the next one; a pin past that is kept here, in
 * the app's own store, and the library shows the row at the top like any other pin. Nothing is
 * sent to Spotify for these.
 */
object LocalPins {
    private const val PREFS = "library_pins"
    private const val KEY = "uris"
    private const val SEP = "\u001F"

    private var context: Context? = null

    /** Read in composition: the library redraws when it moves. */
    var uris by mutableStateOf<Set<String>>(emptySet())
        private set

    fun init(c: Context) {
        context = c.applicationContext
        uris = prefs()?.getString(KEY, null)?.split(SEP)?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    }

    fun has(uri: String): Boolean = uri.isNotBlank() && uri in uris

    fun add(uri: String) {
        if (uri.isBlank() || has(uri)) return
        set(uris + uri)
    }

    fun remove(uri: String) {
        if (!has(uri)) return
        set(uris - uri)
    }

    private fun set(next: Set<String>) {
        uris = next
        prefs()?.edit()?.putString(KEY, next.joinToString(SEP))?.apply()
    }

    private fun prefs() = context?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
