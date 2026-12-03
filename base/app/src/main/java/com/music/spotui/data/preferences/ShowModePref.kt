package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.di.Graph

/**
 * Show mode: the phone listens to the sound *this app* is playing and answers it — a visualiser
 * and a haptic pulse that follow the music. Off by default.
 *
 * What it needs, and therefore what the consent text says: Android hands the app its own playback
 * only through a screen-capture consent (MediaProjection) plus the microphone permission, and the
 * capture is restricted to this app's UID and media usage, so another app's sound never reaches
 * it. Nothing is recorded to disk and nothing leaves the phone. If the capture comes back silent
 * the feature says so and the rest of the app is untouched (see the Diagnostics self-test).
 *
 * [lowRate] trades the picture for the battery: 25 FFTs a second instead of ~100.
 * [haptics] buzzes on the beat, only once the tempo is trusted.
 */
object ShowModePref {
    private const val PREF = "show_mode"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    private val p get() = prefs(Graph.app)

    var on by mutableStateOf(p.getBoolean("on", false))
        private set
    var lowRate by mutableStateOf(p.getBoolean("low_rate", false))
        private set
    var haptics by mutableStateOf(p.getBoolean("haptics", true))
        private set
    var visualiser by mutableStateOf(p.getBoolean("visualiser", true))
        private set

    fun setOn(c: Context, value: Boolean) { on = value; prefs(c).edit().putBoolean("on", value).apply() }
    fun setLowRate(c: Context, value: Boolean) { lowRate = value; prefs(c).edit().putBoolean("low_rate", value).apply() }
    fun setHaptics(c: Context, value: Boolean) { haptics = value; prefs(c).edit().putBoolean("haptics", value).apply() }
    fun setVisualiser(c: Context, value: Boolean) { visualiser = value; prefs(c).edit().putBoolean("visualiser", value).apply() }
}
