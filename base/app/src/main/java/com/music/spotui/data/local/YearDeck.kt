package com.music.spotui.data.local

/**
 * The year-in-review deck: every figure a card prints, computed once from the listens kept on this
 * phone. Nothing here is read from Spotify or sent anywhere; a deck is a grouping over
 * [ListenHistory] plus the download index.
 *
 * [eligible] is false when the year holds too little to call a year (see [Yearly.MIN_LISTENS]): the
 * deck still builds, and the screen says "your listening so far" instead of pretending.
 */
data class YearDeck(
    val year: Int,
    val eligible: Boolean,
    val listens: Int,
    val minutes: Long,
    /** Minutes that came from files on this phone (downloads and local files), not from the account. */
    val minutesFromFiles: Long,
    /** Minutes per calendar week, oldest first, the current week last (52 for a whole year). */
    val weekly: List<ListenHistory.Week>,
    val topTracks: List<ListenHistory.Ranked>,
    val topArtists: List<ListenHistory.Ranked>,
    /** The album that was played through rather than skipped around in; null when none qualifies. */
    val playedThrough: PlayedThrough?,
    /** The most a single song was played on one day of the year. */
    val mostInADay: DayRecord?,
    /** Minutes per hour of the day, [0] being midnight to 01:00. */
    val hours: List<Long>,
    /** The latest clock time a song was started, in minutes past midnight; null without listens. */
    val latestStartMinutes: Int?,
    /** The longest run of consecutive days with a listen, and the run that reaches today. */
    val longestStreak: Int,
    val currentStreak: Int,
    /** What is downloaded on this phone: how many files, how large, and how long the oldest is kept. */
    val ownedSongs: Int,
    val ownedBytes: Long,
    val oldestKeptDays: Int?,
    /** The same song played back to back, the longest such run of the year. */
    val loop: Loop?,
    /** The cards this year earns, in the order they are shown; one with nothing behind it is absent. */
    val cards: List<YearCard> = YearCard.entries.toList(),
) {
    /** An album with several of its tracks played and none of them hogging the plays. */
    data class PlayedThrough(val album: String, val artist: String, val cover: String, val tracks: Int, val minutes: Long)

    /** [atMs] is when that day's plays happened; the card formats the date. */
    data class DayRecord(val title: String, val artist: String, val cover: String, val plays: Int, val atMs: Long)

    /** [atMs] is when the run started; [minutes] is the listening it accounts for. */
    data class Loop(val title: String, val artist: String, val cover: String, val plays: Int, val atMs: Long, val minutes: Long)
}

/** The deck's cards, in the order they are told: the year, then what was listened to, then what it cost, then the silence. */
enum class YearCard {
    /** Total minutes, and how many of them came from files on this phone. */
    COVER,
    /** Minutes per week, all 52 of them. */
    WEEKS,
    /** The five songs, with the minutes each one took (Spotify prints only a count). */
    TRACKS,
    /** The five artists, primary credits weighted above features. */
    ARTISTS,
    /** The album played through rather than skipped around in. */
    ALBUM,
    /** The most a single song was played on one day. */
    DAY,
    /** The hour of the day this listener lives in. */
    HOUR,
    /** The longest run of days with a listen. */
    STREAK,
    /** What is kept on the phone: files, bytes, how long the oldest has been kept. */
    OWNED,
    /** The same song, over and over. */
    LOOP,
    /** Nothing left the phone. */
    QUIET,
}
