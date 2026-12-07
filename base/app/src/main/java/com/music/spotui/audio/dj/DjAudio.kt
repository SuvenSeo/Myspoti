package com.music.spotui.audio.dj

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * Where the sound is going, as far as the DJ cares: headphones on (so a line is private) and
 * whether this phone can duck it at all.
 */
object DjAudio {
    /** Wired, headset, or a Bluetooth/USB receiver: the kinds the app counts as headphones. */
    fun headphonesAttached(context: Context): Boolean {
        val am = context.getSystemService(AudioManager::class.java) ?: return false
        val devices = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull() ?: return false
        return devices.any { it.type in HEADPHONE_TYPES }
    }

    private val HEADPHONE_TYPES = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_HEARING_AID,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
    )
}
