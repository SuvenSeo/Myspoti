package com.music.spotui.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.data.offline.SmartRules
import com.music.spotui.di.Graph

/**
 * The smart download rules ([com.music.spotui.data.offline.SmartDownloadRules]) as the user set
 * them. Off by default: nothing is downloaded without a tap until a rule is switched on. The
 * Wi-Fi rule is on from the start, since a rule's download is one the user did not ask for now.
 */
object SmartDownloadPref {
    private const val PREF = "smart_downloads"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    /** The sizes of the "top N" rule the screen offers. */
    val TOP_COUNTS = listOf(10, 25, 50, 100)

    /** The ceilings the screen offers, in GB; 0 is no ceiling. */
    val CEILINGS_GB = listOf(0, 5, 10, 20, 50)

    var liked by mutableStateOf(prefs(Graph.app).getBoolean("liked", false))
        private set
    var top by mutableStateOf(prefs(Graph.app).getBoolean("top", false))
        private set
    var topCount by mutableStateOf(prefs(Graph.app).getInt("top_count", 50))
        private set
    var newThisWeek by mutableStateOf(prefs(Graph.app).getBoolean("new_this_week", false))
        private set
    var wifiOnly by mutableStateOf(prefs(Graph.app).getBoolean("wifi_only", true))
        private set
    var chargingOnly by mutableStateOf(prefs(Graph.app).getBoolean("charging_only", false))
        private set
    var windowStartMin by mutableStateOf(prefs(Graph.app).getInt("window_start", 0))
        private set
    var windowEndMin by mutableStateOf(prefs(Graph.app).getInt("window_end", 0))
        private set
    var ceilingGb by mutableStateOf(prefs(Graph.app).getInt("ceiling_gb", 0))
        private set

    /** The rules as one value, for the downloader's decision. */
    fun rules(): SmartRules = SmartRules(
        liked = liked, top = top, topCount = topCount, newThisWeek = newThisWeek,
        wifiOnly = wifiOnly, chargingOnly = chargingOnly,
        windowStartMin = windowStartMin, windowEndMin = windowEndMin, ceilingGb = ceilingGb,
    )

    private fun put(c: Context, key: String, value: Boolean) { prefs(c).edit().putBoolean(key, value).apply() }
    private fun put(c: Context, key: String, value: Int) { prefs(c).edit().putInt(key, value).apply() }

    fun setLiked(c: Context, value: Boolean) { liked = value; put(c, "liked", value) }
    fun setTop(c: Context, value: Boolean) { top = value; put(c, "top", value) }
    fun setTopCount(c: Context, value: Int) { topCount = value; put(c, "top_count", value) }
    fun setNewThisWeek(c: Context, value: Boolean) { newThisWeek = value; put(c, "new_this_week", value) }
    fun setWifiOnly(c: Context, value: Boolean) { wifiOnly = value; put(c, "wifi_only", value) }
    fun setChargingOnly(c: Context, value: Boolean) { chargingOnly = value; put(c, "charging_only", value) }
    fun setCeilingGb(c: Context, value: Int) { ceilingGb = value; put(c, "ceiling_gb", value) }

    /** The window's ends as minutes after midnight, moved by [stepMinutes] and wrapped into the day. */
    fun setWindow(c: Context, startMin: Int, endMin: Int) {
        val day = 24 * 60
        windowStartMin = ((startMin % day) + day) % day
        windowEndMin = ((endMin % day) + day) % day
        put(c, "window_start", windowStartMin)
        put(c, "window_end", windowEndMin)
    }
}
