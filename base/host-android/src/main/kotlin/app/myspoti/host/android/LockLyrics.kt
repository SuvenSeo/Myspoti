package app.myspoti.host.android

/**
 * The lyric line on the lock screen and in the media controls, as opposed to the live update of
 * Android 16 ([PlaybackService.showLyrics]): this is the session itself, so Android 13's media
 * panel, the lock screen, the watch and the car draw it.
 *
 * The system reads two lines from the session: [android.support.v4.media.MediaMetadataCompat.METADATA_KEY_TITLE]
 * on top and METADATA_KEY_ARTIST under it (SystemUI's MediaDataManager reads the description's title
 * and the artist, plus the display keys of the description). So the line being sung takes the
 * artist's place as the second line, and the line after it goes to the description's third line,
 * where a client draws one. The artist is never lost: it stays in the session's ALBUM_ARTIST and
 * the entry's extras, and it comes back the moment the song pauses.
 *
 * Only the state the app pushed is read: nothing is fetched here.
 */
object LockLyrics {

    /** The line being sung, also the second line of the media controls (the playback state's extras). */
    const val EXTRA_LINE = "app.myspoti.lyric"

    /** The line after it, for a client that can show a third line or expand the card. */
    const val EXTRA_NEXT = "app.myspoti.lyric.next"

    /**
     * There is a line to show: a song with timed lyrics, the setting on, and it plays. A paused song
     * shows its artist again, an ad shows neither.
     */
    fun available(info: NowPlayingInfo): Boolean =
        info.liveLyrics && info.playing && info.lyricLines.isNotEmpty() &&
            info.id.isNotBlank() && info.id != NowPlayingInfo.AD_ID

    /** The line being sung at [atMs]; null before the first line, in a gap the source left untimed, or when off. */
    fun lineAt(info: NowPlayingInfo, atMs: Long): String? =
        if (available(info)) LiveLyrics.lineAt(info.lyricLines, atMs) else null

    /** The line that follows the one at [atMs]; null past the last line. */
    fun nextAt(info: NowPlayingInfo, atMs: Long): String? =
        if (available(info)) LiveLyrics.nextLineAt(info.lyricLines, atMs) else null

    /**
     * The second line of the media controls: the line being sung, or the artist when there is none
     * (paused, an ad, no lyrics, the setting off).
     */
    fun secondary(info: NowPlayingInfo, atMs: Long): String = lineAt(info, atMs) ?: info.artist

    /** What the session carries besides its two lines: empty when no line shows. */
    fun extras(info: NowPlayingInfo, atMs: Long): Map<String, String> {
        val line = lineAt(info, atMs) ?: return emptyMap()
        return buildMap {
            put(EXTRA_LINE, line)
            nextAt(info, atMs)?.let { put(EXTRA_NEXT, it) }
        }
    }

    /**
     * Where the next line starts on the live update's bar, 0..[LiveLyrics.MAX], or null when it
     * starts at either end (a point there says nothing) or the length is unknown.
     */
    fun nextPoint(info: NowPlayingInfo, atMs: Long): Int? {
        if (!available(info)) return null
        val start = LiveLyrics.nextStartAt(info.lyricLines, atMs) ?: return null
        return LiveLyrics.progress(start, info.durationMs).takeIf { it in 1 until LiveLyrics.MAX }
    }
}
