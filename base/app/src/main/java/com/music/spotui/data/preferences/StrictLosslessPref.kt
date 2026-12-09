package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Explicit, durable opt-in. Local files still play; only FLAC-tagged extension streams qualify. */
object StrictLosslessPref {
    private const val KEY = "strict_lossless"
    private fun prefs(c: Context) = c.getSharedPreferences("myspoti_prefs", Context.MODE_PRIVATE)

    @Volatile private var strict = false
    private var checked by mutableStateOf(false)
    val on: Boolean get() = strict
    val enabled: Boolean get() = checked

    fun init(c: Context) {
        strict = prefs(c).getBoolean(KEY, false)
        checked = strict
    }

    fun set(c: Context, enabled: Boolean) {
        strict = enabled
        checked = enabled
        prefs(c).edit().putBoolean(KEY, enabled).apply()
        if (!enabled) applyStreamingQuality(c)
    }
}
