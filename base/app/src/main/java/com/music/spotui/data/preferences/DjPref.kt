package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.data.dj.DjStrength

private const val PREF = "dj_prefs"
private const val KEY_STRENGTH = "strength"

/**
 * The in-app DJ: how much it says between songs, and whether it may say it out loud without
 * headphones. Off by default; kept across launches.
 */
object DjPref {
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    var strength by mutableStateOf(DjStrength.of(prefs(com.music.spotui.di.Graph.app).getInt(KEY_STRENGTH, 0)))
        private set

    /** The phone is out loud around other people: nothing is said unless the headphones are on. */
    var headphonesOnly by mutableStateOf(prefs(com.music.spotui.di.Graph.app).getBoolean("headphones_only", true))
        private set

    fun setStrength(c: Context, value: DjStrength) {
        if (strength == value) return
        strength = value
        prefs(c).edit().putInt(KEY_STRENGTH, value.stored).apply()
    }

    fun setHeadphonesOnly(c: Context, value: Boolean) {
        if (headphonesOnly == value) return
        headphonesOnly = value
        prefs(c).edit().putBoolean("headphones_only", value).apply()
    }
}
