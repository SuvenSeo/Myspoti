package com.music.spotui.data

import com.music.spotui.data.local.ListenHistory
import com.music.spotui.data.local.YearCard
import com.music.spotui.data.local.Yearly
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** The year in review: one synthetic year of listens in Berlin, where the clocks change in March. */
class YearlyTest {
    private val zone = TimeZone.getTimeZone("Europe/Berlin")
    private val owned = Yearly.Owned(songs = 12, bytes = 3_000_000, oldestDays = 40)

    /** After the year under test, so its streaks are settled. */
    private val past = at(2027, 2, 1, 9, 0)

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0) =
        Calendar.getInstance(zone).apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis

    /** One row of the record; [endMs] is when it was written, so the listen started at endMs - playedMs. */
    private fun play(
        endMs: Long,
        key: String,
        playedMs: Long = 200_000,
        album: String = "",
        artists: List<String> = listOf("A"),
        source: ListenHistory.Source = ListenHistory.Source.SPOTIFY,
        durationMs: Long? = playedMs,
    ) = ListenHistory.Listen(
        endMs, key, key, artists.joinToString(", "), album, "cover-$key", playedMs, source, artists, durationMs = durationMs,
    )

    /** [counts] plays of each track of [album], one a day from 1 March 2026 at 20:00, so no two share a day. */
    private fun album(name: String, artist: String, counts: Map<String, Int>): List<ListenHistory.Listen> {
        var day = 0
        return counts.flatMap { (key, n) -> List(n) { day++ to key } }
            .map { (i, key) -> play(at(2026, 3, 1 + i, 20, 0), key, album = name, artists = listOf(artist)) }
    }

    private fun deck(listens: List<ListenHistory.Listen>, year: Int = 2026, nowMs: Long = past, owned: Yearly.Owned = this.owned) =
        Yearly.build(listens, year, nowMs, owned, zone)

    @Test
    fun aPlayCutInTwoByAPauseIsOneListen() {
        val end = at(2026, 5, 4, 20, 0)
        val year = deck(listOf(play(end, "a", 120_000), play(end + 30_000, "a", 120_000)))
        assertEquals(1, year.listens)
        assertEquals(4, year.minutes)
        assertEquals(1, year.topTracks.size)
        assertEquals(1, year.topTracks.first().count)
        assertEquals(4, year.topTracks.first().minutes)
    }

    @Test
    fun theSameSongPlayedAgainLaterIsTwoListens() {
        val end = at(2026, 5, 4, 20, 0)
        val year = deck(listOf(play(end, "a", 200_000), play(end + 30 * 60_000, "a", 200_000)))
        assertEquals(2, year.listens)
        assertEquals(2, year.topTracks.first().count)
    }

    @Test
    fun aWeekAcrossTheClockChangeKeepsItsSevenDays() {
        val monday = at(2026, 3, 23, 12, 0)
        val year = deck(
            listOf(
                play(monday, "a"),
                play(at(2026, 3, 29, 12, 0), "b"),
                play(at(2026, 3, 30, 12, 0), "c"),
            ),
        )
        assertEquals(52, year.weekly.size)
        assertEquals(year.weekly.sortedBy { it.startMs }, year.weekly)
        val i = year.weekly.indexOfFirst { it.startMs == at(2026, 3, 23, 0, 0) }
        assertTrue(i >= 0)
        assertEquals(6, year.weekly[i].minutes)
        assertEquals(3, year.weekly[i + 1].minutes)
        // The clocks went forward on the Sunday: the week is 167 hours long, not 168.
        assertEquals(167 * 3_600_000L, year.weekly[i + 1].startMs - year.weekly[i].startMs)
    }

    @Test
    fun aStreakStopsAtTheGap() {
        val year = deck(
            listOf(
                play(at(2026, 2, 2, 9, 0), "a"), play(at(2026, 2, 3, 9, 0), "b"), play(at(2026, 2, 4, 9, 0), "c"),
                play(at(2026, 2, 6, 9, 0), "d"), play(at(2026, 2, 7, 9, 0), "e"),
            ),
        )
        assertEquals(3, year.longestStreak)
        assertEquals(0, year.currentStreak)
    }

    @Test
    fun theCurrentStreakCountsBackFromToday() {
        val listens = listOf(play(at(2026, 5, 2, 9, 0), "a"), play(at(2026, 5, 3, 9, 0), "b"), play(at(2026, 5, 4, 9, 0), "c"))
        val today = deck(listens, nowMs = at(2026, 5, 4, 21, 0))
        assertEquals(3, today.currentStreak)
        assertEquals(3, today.longestStreak)
        // Nothing today, so nothing is running.
        assertEquals(0, deck(listens, nowMs = at(2026, 5, 5, 9, 0)).currentStreak)
    }

    @Test
    fun anAlbumPlayedThroughIsTheOneHeardAsAnAlbum() {
        val year = deck(album("Thorough", "B", mapOf("t1" to 3, "t2" to 2, "t3" to 2, "t4" to 1)))
        val through = year.playedThrough!!
        assertEquals("Thorough", through.album)
        assertEquals("B", through.artist)
        assertEquals(4, through.tracks)
        assertEquals(26, through.minutes)
        assertTrue(YearCard.ALBUM in year.cards)
    }

    @Test
    fun anAlbumWithOneTrackOnRepeatIsNotPlayedThrough() {
        val year = deck(album("OnRepeat", "C", mapOf("s1" to 5, "s2" to 1, "s3" to 1, "s4" to 1)))
        assertNull(year.playedThrough)
        assertTrue(YearCard.ALBUM !in year.cards)
    }

    @Test
    fun aSongPlayedBackToBackIsTheLoop() {
        val length = 7 * 60_000L
        val start = at(2026, 6, 10, 19, 0)
        val year = deck(List(4) { play(start + (it + 1) * length, "a", length) })
        assertEquals(4, year.listens)
        val loop = year.loop!!
        assertEquals(4, loop.plays)
        assertEquals(28, loop.minutes)
        assertEquals(start, loop.atMs)
        assertTrue(YearCard.LOOP in year.cards)
    }

    @Test
    fun aFeatureCountsLessThanTheLeadArtist() {
        val t = at(2026, 7, 1, 18, 0)
        val listens = listOf(
            play(t, "x1", artists = listOf("Lead", "Guest")),
            play(t + 3_600_000, "x2", artists = listOf("Lead", "Guest")),
            play(t + 7_200_000, "x3", artists = listOf("Lead", "Guest")),
            play(t + 10_800_000, "y1", artists = listOf("Other", "Guest")),
        )
        val year = deck(listens)
        // Weighted: Lead 3.0, Guest 1.6, Other 1.0. Counting every name once has Guest first, on four plays.
        assertEquals(listOf("Lead", "Guest", "Other"), year.topArtists.map { it.name })
        assertEquals("Guest", ListenHistory.rankArtists(listens).first().name)
        assertEquals(10, year.topArtists.first().minutes)
    }

    @Test
    fun theLatestStartAndTheBusiestDay() {
        val year = deck(
            listOf(
                play(at(2026, 8, 14, 9, 0), "n"),
                play(at(2026, 8, 14, 10, 0), "n"),
                play(at(2026, 8, 14, 11, 0), "n"),
                play(at(2026, 8, 15, 0, 1), "m", 10 * 60_000),
            ),
        )
        // Written at 00:01 with ten minutes on it, the last listen started at 23:51.
        assertEquals(1431, year.latestStartMinutes)
        val day = year.mostInADay!!
        assertEquals(3, day.plays)
        assertEquals("n", day.title)
        assertEquals(at(2026, 8, 14, 0, 0), day.atMs)
        assertEquals(24, year.hours.size)
        assertEquals(3, year.hours[9])
        assertEquals(10, year.hours[0])
    }

    @Test
    fun aVersionOneRowIsCountedAndNeverReadAsASkip() {
        val t = at(2026, 4, 8, 22, 0)
        val v1 = play(t, "old", 45_000, durationMs = null)
        assertNull(v1.skipped)
        val v2 = play(t + 3_600_000, "new", 45_000)
        val asRead = deck(listOf(v1, v2))
        assertEquals(2, asRead.listens)
        assertEquals(1, asRead.minutes)
        // Nothing in the deck turns on a length the record does not have.
        assertEquals(asRead, deck(listOf(v1.copy(durationMs = 45_000), v2)))
    }

    @Test
    fun theDeckOnlyCarriesTheCardsTheYearEarns() {
        val year = deck(listOf(play(at(2026, 9, 9, 21, 0), "a")), owned = Yearly.Owned(0, 0, null))
        assertEquals(
            listOf(YearCard.COVER, YearCard.WEEKS, YearCard.TRACKS, YearCard.ARTISTS, YearCard.DAY, YearCard.HOUR, YearCard.STREAK, YearCard.QUIET),
            year.cards,
        )
    }

    @Test
    fun aYearWithNoListensBuildsAnEmptyDeck() {
        val year = deck(emptyList(), owned = Yearly.Owned(0, 0, null))
        assertEquals(0, year.listens)
        assertEquals(0L, year.minutes)
        assertEquals(0L, year.minutesFromFiles)
        assertEquals(52, year.weekly.size)
        assertTrue(year.weekly.all { it.minutes == 0L })
        assertEquals(24, year.hours.size)
        assertNull(year.latestStartMinutes)
        assertNull(year.mostInADay)
        assertNull(year.loop)
        assertNull(year.playedThrough)
        assertTrue(year.topTracks.isEmpty())
        assertTrue(year.topArtists.isEmpty())
        assertEquals(0, year.longestStreak)
        assertEquals(0, year.currentStreak)
        assertEquals(false, year.eligible)
        assertEquals(listOf(YearCard.COVER, YearCard.QUIET), year.cards)
    }

    @Test
    fun theYearIsTheCalendarYearAndTheFilesAreCountedApart() {
        val listens = listOf(
            play(at(2026, 1, 1, 0, 30), "a", 120_000, source = ListenHistory.Source.DOWNLOAD),
            play(at(2026, 12, 31, 23, 30), "b", 180_000, source = ListenHistory.Source.LOCAL),
            play(at(2025, 12, 31, 23, 59), "b", 600_000),
            play(at(2027, 1, 1, 0, 1), "b", 600_000),
        )
        val year = deck(listens)
        assertEquals(2, year.listens)
        assertEquals(5, year.minutes)
        assertEquals(5, year.minutesFromFiles)
        assertEquals(12, year.ownedSongs)
        assertEquals(3_000_000L, year.ownedBytes)
        assertEquals(40, year.oldestKeptDays)
    }

    @Test
    fun threeHundredListensMakeTheYearEligible() {
        val listens = List(300) { play(at(2026, 1 + it / 28, 1 + it % 28, 8 + it % 10, 0), "k$it") }
        assertTrue(deck(listens).eligible)
        assertEquals(false, deck(listens.drop(1)).eligible)
    }
}
