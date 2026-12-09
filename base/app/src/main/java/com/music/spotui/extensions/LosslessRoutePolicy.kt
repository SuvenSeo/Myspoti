package com.music.spotui.extensions

import app.myspoti.extensions.AudioStream

/** A provider's structured announcement is an eligibility gate, not proof of its decoded output. */
internal object LosslessRoutePolicy {
    fun accept(strict: Boolean, stream: AudioStream): Boolean {
        if (!strict) return true
        val codec = stream.codec?.trim()?.takeIf(String::isNotEmpty)
        if (codec != null) return codec.equals("flac", ignoreCase = true)
        val mime = stream.mimeType?.substringBefore(';')?.trim()
        return mime.equals("audio/flac", ignoreCase = true) || mime.equals("audio/x-flac", ignoreCase = true)
    }
}
