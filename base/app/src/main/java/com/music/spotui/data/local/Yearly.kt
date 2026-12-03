package com.music.spotui.data.local

import java.util.Calendar
import java.util.TimeZone

/**
 * One calendar year of listening, grouped into the [YearDeck] the year-in-review screen tells.
 *
 * Pure: no clock but [build]'s nowMs, no storage, no Context, so the same listens make the same deck
 * anywhere and it is unit-tested on the JVM like [ListenHistory.weekly].
 *
 * A row is written when playback pauses, so one play can leave two rows of the same song a few
 * seconds apart. Those rows are folded back into one listen before anything is counted, or every
 * figure would count the pause twice.
 */
object Yearly {
    /** Below this a year is too thin to call a year; the deck still builds and the screen says so. */
    const val MIN_LISTENS = 300

    /** Rows of one song closer together than this are a pause and its resume, not two listens. */
    private const val SPLIT_GAP_MS = 6 * 60_000L

    /** A featured artist counts this share of the listen the line's first artist does. */
    internal const val FEATURE_WEIGHT = 0.4

    /** An album played through: this many of its tracks, and this much of its plays off the top one. */
    private const val THROUGH_TRACKS = 4
    private const val THROUGH_SPREAD = 0.6

    private const val WEEKS = 52
    private const val HOURS = 24
    private const val TOP = 5

    /** What is downloaded on the phone, passed in so this stays pure and testable. */
    data class Owned(val songs: Int, val bytes: Long, val oldestDays: Int?)

    fun build(
        listens: List<ListenHistory.Listen>,
        year: Int,
        nowMs: Long,
        owned: Owned,
        zone: TimeZone = TimeZone.getDefault(),
    ): YearDeck {
        val local = Local(zone)
        val startMs = local.startOfYear(year)
        val endMs = local.startOfYear(year + 1)
        val rows = listens.filter { it.atMs >= startMs && it.atMs < endMs }
        val plays = merge(rows)

        val minutes = plays.sumOf { it.playedMs } / 60_000
        // Off the rows, not the merged listens, so a folded pause cannot move which source it came from.
        val fromFiles = rows.filter { it.source == ListenHistory.Source.DOWNLOAD || it.source == ListenHistory.Source.LOCAL }
            .sumOf { it.playedMs } / 60_000
        // The year's last instant as now: a year gone by then comes complete, every week present.
        val weekly = ListenHistory.weekly(plays, WEEKS, endMs - 1, zone, Calendar.MONDAY)
        val tracks = topTracks(plays)
        val artists = topArtists(plays)
        val album = playedThrough(plays)
        val day = mostInADay(plays, local)
        val hours = hours(plays, local)
        val latestStart = plays.map { local.minuteOfDay(it.atMs - it.playedMs) }.maxOrNull()
        val days = plays.map { local.dayNumber(it.atMs) }.toSet()
        val longest = longestStreak(days)
        // A streak reaching today only means something for the year today is in.
        val current = if (local.yearOf(nowMs) == year) streakTo(local.dayNumber(nowMs), days) else 0
        val loop = loop(plays)

        return YearDeck(
            year = year,
            eligible = plays.size >= MIN_LISTENS,
            listens = plays.size,
            minutes = minutes,
            minutesFromFiles = fromFiles,
            weekly = weekly,
            topTracks = tracks,
            topArtists = artists,
            playedThrough = album,
            mostInADay = day,
            hours = hours,
            latestStartMinutes = latestStart,
            longestStreak = longest,
            currentStreak = current,
            ownedSongs = owned.songs,
            ownedBytes = owned.bytes,
            oldestKeptDays = owned.oldestDays,
            loop = loop,
            cards = buildList {
                add(YearCard.COVER)
                if (weekly.any { it.minutes > 0 }) add(YearCard.WEEKS)
                if (tracks.isNotEmpty()) add(YearCard.TRACKS)
                if (artists.isNotEmpty()) add(YearCard.ARTISTS)
                if (album != null) add(YearCard.ALBUM)
                if (day != null) add(YearCard.DAY)
                if (hours.any { it > 0 }) add(YearCard.HOUR)
                if (longest > 0) add(YearCard.STREAK)
                if (owned.songs > 0) add(YearCard.OWNED)
                if (loop != null) add(YearCard.LOOP)
                add(YearCard.QUIET)
            },
        )
    }

    /**
     * The year's rows with each pause and its resume folded into one listen. [ListenHistory.Listen.atMs]
     * is when a row was written, so a play cut in two is two rows whose played times add up to it:
     * rows of one song under [SPLIT_GAP_MS] apart are one listen, kept at the later writing.
     */
    internal fun merge(rows: List<ListenHistory.Listen>): List<ListenHistory.Listen> {
        val ordered = rows.sortedBy { it.atMs }
        val out = ArrayList<ListenHistory.Listen>(ordered.size)
        val index = HashMap<String, Int>()
        val lastAt = HashMap<String, Long>()
        for (row in ordered) {
            val at = index[row.key]
            if (at != null && row.atMs - lastAt.getValue(row.key) < SPLIT_GAP_MS) {
                out[at] = out[at].copy(atMs = row.atMs, playedMs = out[at].playedMs + row.playedMs)
            } else {
                index[row.key] = out.size
                out.add(row)
            }
            lastAt[row.key] = row.atMs
        }
        return out
    }

    /** The five songs played most, each with the minutes it took (the merges counted once). */
    private fun topTracks(plays: List<ListenHistory.Listen>): List<ListenHistory.Ranked> = plays
        .groupBy { it.key }
        .map { (_, l) ->
            ListenHistory.Ranked(l.first().title, l.first().artist, l.first().cover, l.size, l.sumOf { it.playedMs } / 60_000)
        }
        .sortedWith(compareByDescending<ListenHistory.Ranked> { it.count }.thenByDescending { it.minutes }.thenBy { it.name })
        .take(TOP)

    /**
     * The five artists by weighted plays: the line's first artist counts the listen whole and each
     * feature [FEATURE_WEIGHT] of it, so a guest slot is not a discography. [ListenHistory.rankArtists]
     * counts every name once and is not this. Minutes are the listens that credit the name.
     */
    private fun topArtists(plays: List<ListenHistory.Listen>): List<ListenHistory.Ranked> {
        val weight = HashMap<String, Double>()
        val minutes = HashMap<String, Long>()
        val cover = HashMap<String, String>()
        for (p in plays) {
            val names = p.artists.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(p.artist.trim()) }.distinct()
            names.forEachIndexed { i, name ->
                weight[name] = (weight[name] ?: 0.0) + if (i == 0) 1.0 else FEATURE_WEIGHT
                minutes[name] = (minutes[name] ?: 0L) + p.playedMs
                if (cover[name] == null) cover[name] = p.cover
            }
        }
        return weight.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Double>> { it.value }
                    .thenByDescending { minutes[it.key] ?: 0L }
                    .thenBy { it.key },
            )
            .take(TOP)
            .map {
                ListenHistory.Ranked(
                    it.key, "", cover[it.key] ?: "", Math.round(it.value).toInt(), (minutes[it.key] ?: 0L) / 60_000,
                )
            }
    }

    /**
     * The album heard as an album: several of its tracks played, and most of its plays off the one
     * song that was on repeat. The album that took the most of the year wins when more than one fits.
     */
    private fun playedThrough(plays: List<ListenHistory.Listen>): YearDeck.PlayedThrough? = plays
        .filter { it.album.isNotBlank() }
        .groupBy { it.album }
        .mapNotNull { (album, l) ->
            val perTrack = l.groupingBy { it.key }.eachCount()
            val spread = (l.size - perTrack.values.max()).toDouble() / l.size
            if (perTrack.size < THROUGH_TRACKS || spread < THROUGH_SPREAD) {
                null
            } else {
                Triple(
                    l.sumOf { it.playedMs }, perTrack.size,
                    YearDeck.PlayedThrough(
                        album,
                        l.firstOrNull { it.artist.isNotBlank() }?.artist ?: "",
                        l.firstOrNull { it.cover.isNotBlank() }?.cover ?: "",
                        perTrack.size,
                        l.sumOf { it.playedMs } / 60_000,
                    ),
                )
            }
        }
        .sortedWith(compareByDescending<Triple<Long, Int, YearDeck.PlayedThrough>> { it.first }.thenByDescending { it.second })
        .firstOrNull()?.third

    /** The day one song was played most on; the earliest day wins a tie. [YearDeck.DayRecord.atMs] is that day's midnight. */
    private fun mostInADay(plays: List<ListenHistory.Listen>, local: Local): YearDeck.DayRecord? = plays
        .groupBy { it.key to local.dayNumber(it.atMs) }
        .map { (spot, l) -> spot.second to l }
        .sortedWith(compareByDescending<Pair<Long, List<ListenHistory.Listen>>> { it.second.size }.thenBy { it.first })
        .firstOrNull()
        ?.let { (_, l) ->
            val first = l.first()
            YearDeck.DayRecord(first.title, first.artist, first.cover, l.size, local.midnight(first.atMs))
        }

    private fun hours(plays: List<ListenHistory.Listen>, local: Local): List<Long> {
        val ms = LongArray(HOURS)
        for (p in plays) ms[local.hour(p.atMs)] += p.playedMs
        return ms.map { it / 60_000 }
    }

    private fun longestStreak(days: Set<Long>): Int {
        var best = 0
        var run = 0
        var prev: Long? = null
        for (day in days.sorted()) {
            run = if (prev != null && day == prev + 1) run + 1 else 1
            if (run > best) best = run
            prev = day
        }
        return best
    }

    private fun streakTo(today: Long, days: Set<Long>): Int {
        var n = 0
        var day = today
        while (day in days) {
            n++
            day--
        }
        return n
    }

    /**
     * The longest run of one song played back to back, each play starting before the last one has
     * been quiet for [SPLIT_GAP_MS]. Rows nearer than that are already one listen, so a run here is
     * a song put on again and again; null when nothing played twice in a row.
     */
    private fun loop(plays: List<ListenHistory.Listen>): YearDeck.Loop? {
        var bestAt = -1
        var bestLength = 0
        var start = 0
        for (i in plays.indices) {
            if (i > 0) {
                val prev = plays[i - 1]
                val cut = plays[i]
                val continues = cut.key == prev.key && cut.atMs - cut.playedMs - prev.atMs < SPLIT_GAP_MS
                if (!continues) start = i
            }
            val length = i - start + 1
            if (length >= 2 && length > bestLength) {
                bestAt = start
                bestLength = length
            }
        }
        if (bestLength == 0) return null
        val head = plays[bestAt]
        val minutes = plays.subList(bestAt, bestAt + bestLength).sumOf { it.playedMs } / 60_000
        return YearDeck.Loop(head.title, head.artist, head.cover, bestLength, head.atMs - head.playedMs, minutes)
    }

    /** A year's local calendar in one zone: midnight, day numbers, hours, with DST left to Calendar. */
    private class Local(zone: TimeZone) {
        private val cal: Calendar = Calendar.getInstance(zone)

        fun startOfYear(year: Int): Long {
            cal.clear()
            cal.set(year, Calendar.JANUARY, 1, 0, 0, 0)
            return cal.timeInMillis
        }

        /** Days since 1970-01-01 here, so consecutive calendar days are consecutive numbers across DST. */
        fun dayNumber(ms: Long): Long {
            cal.timeInMillis = ms
            return civilDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        }

        fun yearOf(ms: Long): Int = cal.run { timeInMillis = ms; get(Calendar.YEAR) }

        fun hour(ms: Long): Int = cal.run { timeInMillis = ms; get(Calendar.HOUR_OF_DAY) }

        fun minuteOfDay(ms: Long): Int = cal.run { timeInMillis = ms; get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE) }

        /** The local midnight of the day [ms] falls on. */
        fun midnight(ms: Long): Long {
            cal.timeInMillis = ms
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
    }
}

/** Days since 1970-01-01 for a civil date (Hinnant's days_from_civil), without any zone arithmetic. */
internal fun civilDay(year: Int, month: Int, day: Int): Long {
    val y = (if (month <= 2) year - 1 else year).toLong()
    val era = Math.floorDiv(y, 400L)
    val yoe = y - era * 400
    val doy = (153L * ((month + 9) % 12) + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097 + doe - 719468
}
