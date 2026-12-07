package com.music.spotui.data.dj

import java.util.Calendar
import java.util.TimeZone

/**
 * One listen the DJ may read, as the phone wrote it down ([com.music.spotui.data.local.ListenHistory]):
 * just what a line can be built from, so this folder stays plain Kotlin and every rule in it is
 * tested on the JVM without Android.
 */
data class DjListen(
    val key: String,
    val title: String,
    val artist: String,
    val album: String,
    /** When the listen ended. */
    val atMs: Long,
    /** When the play started (the end less what was heard). */
    val startedAtMs: Long,
    /** A podcast episode: never met by a DJ line. */
    val episode: Boolean = false,
)

/**
 * Everything a DJ line is built from. All of it is already on the phone: the song, its plays
 * counted here, when it entered the library, the listens around it. Nothing is asked of Spotify or
 * anyone else.
 */
data class DjFacts(
    val key: String,
    val title: String,
    val artist: String,
    val album: String,
    /** Listens counted on this phone (30 s or more each). */
    val playCount: Int = 0,
    val lastPlayedMs: Long? = null,
    /** When it entered the library, if the library list said. */
    val addedAtMs: Long? = null,
    /**
     * How many listens in a row this album has had from the newest one back, this song counted as
     * the next: 3 means this is the third from the same record.
     */
    val albumStreak: Int = 1,
    /** The month this album was last played straight through, if it ever was (at least a month ago). */
    val albumThrough: Month? = null,
    /** This song's counted listens in the current calendar year. */
    val playsThisYear: Int = 0,
    /** No listen of this song on this phone, and none counted: it has never played here. */
    val firstPlayEver: Boolean = false,
    /** No other song by this artist has played on this phone. */
    val firstPlayOfArtist: Boolean = false,
    /** The playlist it started from, when it started from one. */
    val playlist: String? = null,
    /** The hour of the line, 0–23, on the phone's own clock. */
    val hourOfDay: Int = 12,
    /** Whole days since its newest listen here; null when it never played. */
    val daysSinceLastPlay: Int? = null,
    /** The calendar year the line happens in, for "since 2019". */
    val year: Int = 2019,
) {
    /** A month and its year, as "last March" needs both (a year off is not that March). */
    data class Month(val year: Int, val month: Int)

    /** The day period the line falls in, on the phone's own clock. */
    val period: DjPeriod
        get() = when (hourOfDay) {
            in 5..11 -> DjPeriod.MORNING
            in 12..16 -> DjPeriod.AFTERNOON
            in 17..21 -> DjPeriod.EVENING
            else -> DjPeriod.NIGHT
        }

    /** Whole months since its newest listen here; null when it never played. */
    val monthsSinceLastPlay: Int? get() = daysSinceLastPlay?.div(30)

    /** The year it entered the library, or null when that is unknown. */
    val addedYear: Int? get() = addedAtMs?.let { ms ->
        Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.YEAR)
    }
}

/**
 * Builds [DjFacts] from the song, its library index row and the listens this phone kept.
 *
 * Pure: the same song, row, listens and clock always give the same facts, which is what the
 * generator's tests rest on. [zone] only decides where a day or a year starts.
 */
object DjFactsBuilder {
    /** A gap longer than this between two listens of an album ends the run ("three in a row"). */
    private const val STREAK_GAP_MS = 45L * 60_000

    /** A run of this many listens of one album, distinct songs, is a play-through. */
    private const val THROUGH_LENGTH = 5

    /** A play-through from the last month is not "last March" yet: it is still the current listening. */
    private const val THROUGH_MIN_AGE_MS = 30L * 24 * 60 * 60_000

    fun build(
        key: String,
        title: String,
        artist: String,
        album: String,
        itemPlayCount: Int,
        itemLastPlayedMs: Long,
        addedAtMs: Long?,
        listens: List<DjListen>,
        nowMs: Long,
        playlist: String? = null,
        zone: TimeZone = TimeZone.getDefault(),
    ): DjFacts {
        val cal = Calendar.getInstance(zone).apply { timeInMillis = nowMs }
        val year = cal.get(Calendar.YEAR)
        val mine = listens.filter { !it.episode }
        val ofThis = mine.filter { it.key == key }
        val playCount = maxOf(itemPlayCount, ofThis.size)
        val lastPlayed = ofThis.maxOfOrNull { it.atMs }?.let { maxOf(it, itemLastPlayedMs) } ?: itemLastPlayedMs.takeIf { it > 0L }
        val yearStart = (cal.clone() as Calendar).apply {
            clear()
            set(year, Calendar.JANUARY, 1, 0, 0, 0)
        }.timeInMillis
        val artistKey = artist.substringBefore(",").trim()
        val othersByArtist = mine.filter { other ->
            other.key != key && other.artist.substringBefore(",").trim().equals(artistKey, ignoreCase = true)
        }
        return DjFacts(
            key = key,
            title = title,
            artist = artist,
            album = album,
            playCount = playCount,
            lastPlayedMs = lastPlayed,
            addedAtMs = addedAtMs,
            albumStreak = streak(mine, album, nowMs),
            albumThrough = through(mine, album, nowMs, zone),
            playsThisYear = ofThis.count { it.startedAtMs >= yearStart },
            firstPlayEver = playCount == 0 && ofThis.isEmpty(),
            firstPlayOfArtist = othersByArtist.isEmpty(),
            playlist = playlist?.takeIf { it.isNotBlank() },
            hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
            daysSinceLastPlay = lastPlayed?.let { ((nowMs - it).coerceAtLeast(0L) / 86_400_000L).toInt() },
            year = year,
        )
    }

    /** This song's place in a run: 1 with no listen on the album before it back to back. */
    private fun streak(listens: List<DjListen>, album: String, nowMs: Long): Int {
        if (album.isBlank()) return 1
        val ordered = listens.sortedByDescending { it.atMs }
        var count = 1
        var later = nowMs
        for (listen in ordered) {
            if (!listen.album.equals(album, ignoreCase = true)) break
            // A run broken by a pause (or by a week of something else) has ended.
            if (later - listen.atMs > STREAK_GAP_MS) break
            count++
            later = listen.atMs
        }
        return count
    }

    /**
     * The last time this album went by in one go: [THROUGH_LENGTH] listens of distinct songs,
     * back to back, at least a month before [nowMs]. The month of the run's start.
     */
    private fun through(listens: List<DjListen>, album: String, nowMs: Long, zone: TimeZone): DjFacts.Month? {
        if (album.isBlank()) return null
        val ordered = listens.filter { it.album.equals(album, ignoreCase = true) }.sortedBy { it.startedAtMs }
        var runStart: DjListen? = null
        var runLength = 0
        var lastKey = ""
        var bestStart = -1L
        for (listen in ordered) {
            val continues = runLength > 0 && listen.startedAtMs - (runStart!!.atMs) <= STREAK_GAP_MS * THROUGH_LENGTH &&
                listen.key != lastKey
            if (continues) {
                runLength++
            } else {
                runStart = listen
                runLength = 1
            }
            lastKey = listen.key
            if (runLength >= THROUGH_LENGTH) bestStart = runStart!!.startedAtMs
        }
        if (bestStart < 0 || nowMs - bestStart < THROUGH_MIN_AGE_MS) return null
        val cal = Calendar.getInstance(zone).apply { timeInMillis = bestStart }
        return DjFacts.Month(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }
}
