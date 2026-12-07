package app.myspoti.host.android

/**
 * The lyric line a playback position falls in, for the Live Update notification of Android 16+.
 *
 * The app hands the song's timed lines over in [NowPlayingInfo.lyricLines]; the service asks this
 * which one shows at the position it kept, so a line changes on its own between two state pushes.
 * Nothing is fetched here: without lines the notification is simply not posted.
 */
object LiveLyrics {

    /** The progress bar's scale: Android's own 0..100. */
    const val MAX = 100

    /** The index of the line playing at [positionMs], or -1 before the first line. */
    fun indexAt(lines: List<NowPlayingInfo.LyricCue>, positionMs: Long): Int {
        var low = 0
        var high = lines.lastIndex
        var found = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= positionMs) {
                found = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }

    /** The line playing at [positionMs], or null before the first line. */
    fun lineAt(lines: List<NowPlayingInfo.LyricCue>, positionMs: Long): String? =
        lines.getOrNull(indexAt(lines, positionMs))?.text?.takeIf { it.isNotBlank() }

    /**
     * The first line that starts after the one playing at [positionMs], skipping the blank cues an
     * untimed gap leaves; -1 past the last line (and the first line before the first one starts).
     */
    fun nextIndexAt(lines: List<NowPlayingInfo.LyricCue>, positionMs: Long): Int {
        var i = indexAt(lines, positionMs) + 1
        while (i <= lines.lastIndex) {
            if (lines[i].text.isNotBlank()) return i
            i++
        }
        return -1
    }

    /** The line that follows the one playing at [positionMs], or null past the last line. */
    fun nextLineAt(lines: List<NowPlayingInfo.LyricCue>, positionMs: Long): String? =
        lines.getOrNull(nextIndexAt(lines, positionMs))?.text?.takeIf { it.isNotBlank() }

    /** When that line starts, or null past the last line. */
    fun nextStartAt(lines: List<NowPlayingInfo.LyricCue>, positionMs: Long): Long? =
        lines.getOrNull(nextIndexAt(lines, positionMs))?.startMs

    /** Where [positionMs] sits in the song, 0..[MAX] (0 when the length is unknown). */
    fun progress(positionMs: Long, durationMs: Long): Int =
        if (durationMs <= 0) 0 else ((positionMs.coerceIn(0, durationMs) * MAX) / durationMs).toInt()
}
