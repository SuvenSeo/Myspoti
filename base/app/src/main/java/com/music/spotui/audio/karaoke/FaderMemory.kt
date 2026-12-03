package com.music.spotui.audio.karaoke

import java.util.Base64

/**
 * The per-track fader settings as one string in the preferences: a track's key and the amount it
 * was left at, one pair per line. Keys are encoded so a file path with a newline in it cannot
 * break the next track's pair.
 */
internal object FaderMemory {
    fun encode(memory: Map<String, Float>): String =
        memory.entries.joinToString("\n") { (key, value) -> "${Base64.getUrlEncoder().withoutPadding().encodeToString(key.toByteArray())}\t$value" }

    fun decode(text: String?): Map<String, Float> {
        if (text.isNullOrBlank()) return emptyMap()
        return text.lineSequence().mapNotNull { row ->
            val tab = row.indexOf('\t')
            if (tab <= 0) return@mapNotNull null
            val key = runCatching { String(Base64.getUrlDecoder().decode(row.substring(0, tab))) }.getOrNull() ?: return@mapNotNull null
            val value = row.substring(tab + 1).toFloatOrNull() ?: return@mapNotNull null
            key to value.coerceIn(CenterSuppressor.MIN_AMOUNT, CenterSuppressor.MAX_AMOUNT)
        }.toMap()
    }
}
