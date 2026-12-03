package com.music.spotui.data.preferences

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.di.EqBands
import org.json.JSONArray
import org.json.JSONObject

/**
 * AutoEq curves kept per headphone, and which of them each output plays with.
 *
 * A curve is corrected for one model of headphones (the flat-response correction AutoEq
 * publishes), so it belongs to that model, not to the app: a pair of Sony XM4 and a pair of wired
 * Etymotic want different curves, and the phone's own speaker wants none. [watchOutputs] follows
 * the audio route, and when a known output comes back (the Bluetooth headphones reconnect, the
 * wired ones are plugged in) the curve remembered for it is put back, so the correction follows
 * the headphones without the user opening the equaliser.
 *
 * The curve itself is the app's ten bands plus the headroom preamp (see [AutoEq]), stored as the
 * user's own custom curve when applied: the preset list stays the app's, and "Custom" is what the
 * app is playing.
 */
object EqProfiles {
    private const val PREFS = "eq_profiles"
    private const val KEY_SAVED = "saved"
    private const val KEY_REMEMBERED = "remembered"

    /** One saved curve: the headphone model it was made for, and the ten bands and preamp. */
    data class Saved(val model: String, val gains: FloatArray, val preamp: Float) {
        override fun equals(other: Any?) = other is Saved && other.model == model && other.gains.contentEquals(gains) && other.preamp == preamp
        override fun hashCode() = model.hashCode() * 31 + gains.contentHashCode() + preamp.hashCode()
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val p get() = prefs(com.music.spotui.di.Graph.app)

    /** Every saved curve, newest last. */
    var saved: List<Saved> by mutableStateOf(readSaved())
        private set

    /** The output media plays through now, as [outputKey] names it ("input the curve belongs to"). */
    var currentOutput: String by mutableStateOf("")
        private set

    /** The model whose curve this output plays with, or null (no memory for it). */
    var currentModel: String? by mutableStateOf(null)
        private set

    /**
     * The output's name as a key: headphones and Bluetooth by their own name (two pairs of the
     * same model share a curve, which is the point), the phone's speaker by its kind alone.
     */
    fun outputKey(context: Context): String = runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        fun name(d: AudioDeviceInfo) = runCatching { d.productName?.toString().orEmpty() }.getOrDefault("")
        val bt = outs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET || it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER }
        val wired = outs.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
        when {
            bt != null -> "BT|" + name(bt).ifBlank { "Bluetooth" }
            wired != null -> "WIRED|" + name(wired).ifBlank { "Headphones" }
            else -> "SPEAKER|"
        }
    }.getOrNull() ?: "SPEAKER|"

    /** What the user sees for the current output: the model the phone reports, not the key. */
    fun outputName(key: String): String = when {
        key.startsWith("BT|") -> key.removePrefix("BT|").ifBlank { "Bluetooth" }
        key.startsWith("WIRED|") -> key.removePrefix("WIRED|").ifBlank { "Headphones" }
        else -> "Speaker"
    }

    /** Follows the audio route from now on (see the Application's start-up). */
    fun watchOutputs(context: Context) {
        currentOutput = outputKey(context)
        currentModel = remembered()[currentOutput]?.takeIf { model -> saved.any { it.model == model } }
        val am = runCatching { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }.getOrNull() ?: return
        runCatching {
            am.registerAudioDeviceCallback(object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) = arrived(context)
                override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) = arrived(context)
            }, null)
        }
    }

    private fun arrived(context: Context) {
        val key = outputKey(context)
        if (key == currentOutput) return
        currentOutput = key
        // A known output gets its curve back; an unknown one keeps whatever the user set.
        val model = remembered()[key] ?: return
        val curve = saved.firstOrNull { it.model == model } ?: return
        currentModel = model
        EqualizerPref.setCurve(context, curve.gains, curve.preamp)
    }

    /** Applies [curve] and remembers it for the output playing now. */
    fun apply(context: Context, curve: Saved) {
        currentOutput = outputKey(context)
        currentModel = curve.model
        EqualizerPref.setCurve(context, curve.gains, curve.preamp)
        remembered(currentOutput, curve.model)
    }

    /** Keeps [curve] in the list (replacing the same model's) and applies it. */
    fun save(context: Context, curve: Saved) {
        val list = saved.filterNot { it.model.equals(curve.model, ignoreCase = true) } + curve
        saved = list
        writeSaved(list)
        apply(context, curve)
    }

    fun forget(context: Context, model: String) {
        saved = saved.filterNot { it.model == model }
        writeSaved(saved)
        val mem = remembered().filterValues { !it.equals(model, ignoreCase = true) }
        writeRemembered(mem)
        if (currentModel == model) currentModel = null
    }

    /** A name for a new curve: the model typed, else the output's own name. */
    fun suggestedModel(context: Context): String = outputName(outputKey(context))

    // ── Storage ──

    private fun readSaved(): List<Saved> = runCatching {
        val arr = JSONArray(p.getString(KEY_SAVED, "[]"))
        (0 until arr.length()).mapNotNull { i ->
            val row = arr.getJSONObject(i)
            val gains = row.getJSONArray("gains")
            Saved(
                model = row.getString("model"),
                gains = FloatArray(EqBands.COUNT) { gains.optDouble(it, 0.0).toFloat() },
                preamp = row.optDouble("preamp", 0.0).toFloat(),
            )
        }
    }.getOrDefault(emptyList())

    private fun writeSaved(list: List<Saved>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().put("model", s.model).put("gains", JSONArray().apply { s.gains.forEach { put(it.toDouble()) } }).put("preamp", s.preamp.toDouble()))
        }
        p.edit().putString(KEY_SAVED, arr.toString()).apply()
    }

    private fun remembered(): Map<String, String> = runCatching {
        val obj = JSONObject(p.getString(KEY_REMEMBERED, "{}"))
        obj.keys().asSequence().associateWith { obj.getString(it) }
    }.getOrDefault(emptyMap())

    private fun remembered(output: String, model: String) {
        val next = remembered() + (output to model)
        writeRemembered(next)
    }

    private fun writeRemembered(map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        p.edit().putString(KEY_REMEMBERED, obj.toString()).apply()
    }
}
