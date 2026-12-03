package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.audio.karaoke.CenterSuppressor
import com.music.spotui.audio.karaoke.FaderMemory
import com.music.spotui.audio.karaoke.VocalFader

/**
 * The vocal fader of the local player (downloads, the phone's files and the streams the app
 * decodes itself): a filter that takes down what sits in the centre of the stereo mix, so the
 * part left to sing over is the one panned away from it.
 *
 * [enabled] is the switch, [amount] the strength for the track playing now — 0.6 steps the voice
 * back, 1 removes as much as the gate allows. [follow] is called when the local player starts a
 * track: a track remembered here comes back at its own amount, every other one at
 * [CenterSuppressor.DEFAULT_AMOUNT]. The memory is per track, kept across launches.
 */
object VocalFaderPref {
    private const val PREF = "vocal_fader_prefs"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    private val p get() = prefs(com.music.spotui.di.Graph.app)

    var enabled by mutableStateOf(p.getBoolean("enabled", false))
        private set

    var amount by mutableStateOf(p.getFloat("amount", CenterSuppressor.DEFAULT_AMOUNT).coerceIn(CenterSuppressor.MIN_AMOUNT, CenterSuppressor.MAX_AMOUNT))
        private set

    /** The track the fader is set for (the local player's current one), "" before anything plays. */
    var trackKey by mutableStateOf("")
        private set

    private var remembered by mutableStateOf(FaderMemory.decode(p.getString("tracks", "")))

    init { push() }

    /** A new local track: its remembered amount, or the default. */
    fun follow(key: String) {
        if (key == trackKey) return
        trackKey = key
        amount = remembered[key] ?: CenterSuppressor.DEFAULT_AMOUNT
        push()
    }

    /** Whether this track has an amount of its own saved. */
    fun isRemembered(key: String = trackKey): Boolean = key.isNotBlank() && remembered.containsKey(key)

    fun setEnabled(c: Context, on: Boolean) {
        enabled = on
        prefs(c).edit().putBoolean("enabled", on).apply()
        push()
    }

    /** Heard at once, gliding; kept when [save] (a slider saves once, at the end of its drag). */
    fun setAmount(c: Context, value: Float, save: Boolean = true) {
        amount = value.coerceIn(CenterSuppressor.MIN_AMOUNT, CenterSuppressor.MAX_AMOUNT)
        push()
        if (!save) return
        val edit = prefs(c).edit()
        if (isRemembered()) {
            remembered = remembered + (trackKey to amount)
            edit.putString("tracks", FaderMemory.encode(remembered))
        }
        edit.putFloat("amount", amount).apply()
    }

    /** Saves this track's amount (or forgets it), so it comes back the same way next time. */
    fun setRemembered(c: Context, on: Boolean) {
        if (trackKey.isBlank()) return
        remembered = if (on) remembered + (trackKey to amount) else remembered - trackKey
        prefs(c).edit().putString("tracks", FaderMemory.encode(remembered)).apply()
    }

    /** Hands the amount to the players' audio stage (read on their audio threads). */
    private fun push() {
        VocalFader.current = if (enabled) amount else null
    }
}
