package com.music.spotui.data.entity

/** One timed line of a song, as the notification's live update needs it. */
data class TimedLyricLine(val startMs: Long, val text: String)

/**
 * The timing [Lyrics] already carry, in the form the surfaces outside the lyrics screen need (the
 * Android 16+ live update). A word-synced line starts at its first word: the line's own stamp can
 * sit on the tail of the line before it, and the words are the finer timing the app already has.
 */
object LyricsTiming {

    /** The synced, non-blank lines of [lyrics] in order, each at its first timed word when there is one. */
    fun timedLines(lyrics: Lyrics): List<TimedLyricLine> {
        if (!lyrics.synced) return emptyList()
        return lyrics.lines.mapNotNull { line ->
            val start = line.words?.firstOrNull()?.startMs?.takeIf { it >= 0 } ?: line.timeMs
            val text = line.text.trim()
            if (start < 0 || text.isEmpty()) null else TimedLyricLine(start, text)
        }.sortedBy { it.startMs }.distinctBy { it.startMs }
    }

    /** The index of the line playing at [positionMs], or -1 before the first line. */
    fun lineAt(lines: List<TimedLyricLine>, positionMs: Long): Int {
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
}
