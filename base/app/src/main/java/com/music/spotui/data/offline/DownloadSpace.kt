package com.music.spotui.data.offline

import com.music.spotui.data.preferences.DownloadQuality
import java.io.File

/**
 * Room on the phone for a download, checked before it starts. A download started with no room
 * failed halfway and read as a source that is not answering; a song that does not fit is now
 * left out with its own reason ([OfflineStore.needsSpace]) and fetches nothing.
 */
internal object DownloadSpace {
    /** Kept free besides the files themselves: covers, the index, and Android's own needs. */
    const val HEADROOM = 24L * 1024 * 1024

    /** A cover and its share of the index, per song. */
    private const val PER_SONG_OVERHEAD = 1L * 1024 * 1024

    /** What each quality takes per second of audio to fetch: a CD FLAC is ~1000 kbit/s, a hi-res one ~2300. */
    private const val BYTES_PER_SECOND_CD = 125_000L
    private const val BYTES_PER_SECOND_HI_RES = 290_000L

    /** Room left on the volume [dir] is on; [Long.MAX_VALUE] when it cannot be read (never refused then). */
    fun free(dir: File): Long = runCatching { android.os.StatFs(dir.path).availableBytes }.getOrDefault(Long.MAX_VALUE)

    /**
     * What downloading [durationMs] of audio in [quality] takes, before the file is checked.
     * "Smallest" fetches a FLAC that is then encoded down, so both count. A song Spotify gave
     * no length for is counted at four minutes, the usual one.
     */
    fun needed(durationMs: Long, quality: DownloadQuality): Long {
        val seconds = (if (durationMs > 0) durationMs else 240_000) / 1000
        val fetched = seconds * when (quality) {
            DownloadQuality.HI_RES -> BYTES_PER_SECOND_HI_RES
            else -> BYTES_PER_SECOND_CD
        }
        val kept = if (quality == DownloadQuality.SMALL) seconds * (AacTranscoder.BITRATE / 8) else 0L
        return fetched + kept + PER_SONG_OVERHEAD
    }
}
