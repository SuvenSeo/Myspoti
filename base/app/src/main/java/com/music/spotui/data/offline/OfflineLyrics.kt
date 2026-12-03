package com.music.spotui.data.offline

import java.io.File

/**
 * The lyrics kept with a downloaded song: one file each in the downloads' lyrics folder, holding
 * the lyrics payload [com.music.spotui.data.api.LyricsApi] writes. Kept for as long as the song is
 * downloaded, so its lines show with no connection, and read back without asking anyone.
 */
object OfflineLyrics {
    /** The lyrics folder is read and written through [OfflineStore], which owns the downloads folder. */
    private fun file(trackId: String): File? = OfflineStore.lyricsFile(trackId)

    /** The payload kept for [trackId], or null when none is. */
    fun read(trackId: String): String? = runCatching {
        file(trackId)?.takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    /** [payload] kept for [trackId]: the file written whole, never half of one. */
    fun write(trackId: String, payload: String): Boolean = runCatching {
        val f = file(trackId) ?: return false
        com.music.spotui.data.writeTextSafely(f, payload)
        true
    }.getOrDefault(false)

    fun drop(trackId: String) {
        runCatching { file(trackId)?.delete() }
    }

    /** Whether [trackId]'s lyrics are on the phone (a downloaded song). */
    fun isKept(trackId: String): Boolean = runCatching { file(trackId)?.isFile == true }.getOrDefault(false)

    /** How many songs have their lyrics kept (for Settings > Storage). */
    fun count(): Int = runCatching {
        OfflineStore.lyricsDir.listFiles()?.count { it.isFile && it.length() > 0 } ?: 0
    }.getOrDefault(0)
}
