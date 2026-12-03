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

    /** Room left on the volume [dir] is on; [Long.MAX_VALUE] when it cannot be read (never refused then). */
    fun free(dir: File): Long = runCatching { android.os.StatFs(dir.path).availableBytes }.getOrDefault(Long.MAX_VALUE)

    /**
     * What downloading [durationMs] of audio in [quality] takes, before the file is checked: the
     * same figure the Downloaded screen gives before a download starts.
     */
    fun needed(durationMs: Long, quality: DownloadQuality): Long = OfflineAccounting.cost(durationMs, quality)
}
