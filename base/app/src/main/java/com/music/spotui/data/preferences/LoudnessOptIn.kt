/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.preferences

import android.content.SharedPreferences

/** Only a choice made after normalization becomes opt-in may enable it. */
internal object LoudnessOptIn {
    // The previous key was written against a default of on. Do not carry any old setting forward
    // into the new opt-in; leave the old key and loudness_level alone for downgrades / later use.
    private const val KEY = "loudness_opt_in"

    fun read(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY, false)

    fun write(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit().putBoolean(KEY, enabled).apply()
    }
}
