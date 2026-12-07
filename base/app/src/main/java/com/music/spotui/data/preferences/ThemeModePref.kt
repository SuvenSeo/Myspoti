package com.music.spotui.data.preferences

/*
 * "Appearance" (Settings > Display, both looks): the Immersive look's ground is the app's own
 * near-black, or a light one, or whatever the phone asks for. Compose state, so every screen
 * redraws when it changes. Dark is the default, so nothing about the look changes until it is
 * asked for.
 */

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val PREF = "settings_prefs"
private const val KEY = "theme_mode"

private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

/** The order is the order of the picker in Settings > Display. */
enum class ThemeMode {
    /** The look as it has always been: a black page, white words. */
    DARK,

    /** The look on a near-white page, with near-black words. */
    LIGHT,

    /** Whatever the phone asks for (its dark theme setting). */
    SYSTEM;

    companion object {
        /** The stored mode; nothing stored (or a value from a later version) gives [DARK]. */
        fun of(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: DARK
    }
}

object ThemeModePref {
    private var loaded = false

    /** The chosen mode, as Compose state: every screen redraws when it changes. */
    var mode by mutableStateOf(ThemeMode.DARK)
        private set

    /** Read the stored mode once (Graph.init). Safe to call again. */
    fun init(c: Context) {
        if (loaded) return
        loaded = true
        mode = ThemeMode.of(prefs(c).getString(KEY, null))
    }

    fun set(c: Context, value: ThemeMode) {
        loaded = true
        mode = value
        prefs(c).edit().putString(KEY, value.name).apply()
    }

    // The phone's own answer, read once per configuration: every token asks it, many times a frame.
    @Volatile private var cachedDark: Boolean? = null

    /** The configuration changed (a uiMode change recreates the activity): the phone's answer is read again. */
    fun refresh() { cachedDark = null }

    /** The phone is in its dark theme right now; read from the resources, which a uiMode change recreates. */
    private val systemDark: Boolean
        get() = cachedDark ?: runCatching {
            (com.music.spotui.di.Graph.app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }.getOrDefault(false).also { cachedDark = it }

    /** The Immersive look draws its light palette: [LIGHT], or [SYSTEM] on a phone in light mode. */
    val light: Boolean get() = when (mode) {
        ThemeMode.DARK -> false
        ThemeMode.LIGHT -> true
        ThemeMode.SYSTEM -> !systemDark
    }
}
