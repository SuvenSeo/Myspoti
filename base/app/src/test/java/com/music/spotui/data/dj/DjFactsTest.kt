package com.music.spotui.data.dj

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * The facts a line is built from: the streak an album is on, the month it was played straight
 * through, first plays, plays this year. Synthetic listens only, on a fixed clock.
 */
class DjFactsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val now = at(2026, 12, 7, 20)

    private fun at(y: Int, m: Int, d: Int, h: Int = 20, min: Int = 0) =
        Calendar.getInstance(utc).apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis

    private fun listen(
        atMs: Long,
        key: String = "spotify:track:a",
        album: String = "In Rainbows",
        artist: String = "Radiohead",
        minutesBefore: Long = 3,
    ) = DjListen(
        key = key, title = key.substringAfterLast(':'), artist = artist, album = album,
        atMs = atMs, startedAtMs = atMs - minutesBefore * 60_000,
    )

    private fun facts(
        listens: List<DjListen>,
        key: String = "spotify:track:a",
        album: String = "In Rainbows",
        artist: String = "Radiohead",
        playCount: Int = 0,
        lastPlayed: Long = 0L,
        addedAtMs: Long? = null,
        playlist: String? = null,
        nowMs: Long = now,
    ) = DjFactsBuilder.build(
        key = key, title = "Nude", artist = artist, album = album,
        itemPlayCount = playCount, itemLastPlayedMs = lastPlayed, addedAtMs = addedAtMs,
        listens = listens, nowMs = nowMs, playlist = playlist, zone = utc,
    )

    @Test
    fun `a third listen from the same album makes this one the fourth`() {
        val listens = listOf(
            listen(at(2026, 12, 7, 19, 52), key = "spotify:track:c"),
            listen(at(2026, 12, 7, 19, 48), key = "spotify:track:b"),
            listen(at(2026, 12, 7, 19, 44), key = "spotify:track:a"),
        )
        assertEquals(4, facts(listens).albumStreak)
    }

    @Test
    fun `another album ends the run`() {
        val listens = listOf(
            listen(at(2026, 12, 7, 19, 52), key = "spotify:track:b"),
            listen(at(2026, 12, 7, 19, 48), album = "Kid A", key = "spotify:track:x"),
            listen(at(2026, 12, 7, 19, 44), key = "spotify:track:a"),
        )
        assertEquals(2, facts(listens).albumStreak)
    }

    @Test
    fun `a long pause ends the run`() {
        val listens = listOf(
            listen(at(2026, 12, 7, 12), key = "spotify:track:b"),
            listen(at(2026, 12, 7, 8), key = "spotify:track:a"),
        )
        assertEquals(1, facts(listens).albumStreak)
    }

    @Test
    fun `an album played straight through months ago names that month`() {
        val run = (1..6).map { i ->
            listen(at(2026, 3, 10, 21, i * 4), key = "spotify:track:$i")
        }
        val through = facts(run).albumThrough
        assertEquals(DjFacts.Month(2026, 3), through)
    }

    @Test
    fun `a play-through last week is not last March`() {
        val run = (1..6).map { i -> listen(at(2026, 12, 1, 21, i * 4), key = "spotify:track:$i") }
        assertNull(facts(run).albumThrough)
    }

    @Test
    fun `four in a row is not a play-through`() {
        val run = (1..4).map { i -> listen(at(2026, 3, 10, 21, i * 4), key = "spotify:track:$i") }
        assertNull(facts(run).albumThrough)
    }

    @Test
    fun `a track in the library since 2019 and never played is a first play`() {
        val f = facts(emptyList(), addedAtMs = at(2019, 3, 4, 12))
        assertTrue(f.firstPlayEver)
        assertEquals(2019, f.addedYear)
        assertTrue(f.firstPlayOfArtist)
        assertNull(f.lastPlayedMs)
    }

    @Test
    fun `a counted play is not a first play even with no listen kept`() {
        val f = facts(emptyList(), playCount = 2, lastPlayed = at(2026, 11, 2))
        assertFalse(f.firstPlayEver)
        assertEquals(2, f.playCount)
    }

    @Test
    fun `plays this year leave last year out`() {
        val listens = listOf(
            listen(at(2026, 2, 3), key = "spotify:track:a"),
            listen(at(2026, 11, 3), key = "spotify:track:a"),
            listen(at(2025, 11, 3), key = "spotify:track:a"),
        )
        assertEquals(2, facts(listens).playsThisYear)
    }

    @Test
    fun `another song by the same artist ends the first play of that artist`() {
        val listens = listOf(listen(at(2026, 5, 1), key = "spotify:track:other"))
        assertFalse(facts(listens).firstPlayOfArtist)
    }

    @Test
    fun `days and months since the last play`() {
        val f = facts(emptyList(), playCount = 3, lastPlayed = now - 65L * 86_400_000L)
        assertEquals(65, f.daysSinceLastPlay)
        assertEquals(2, f.monthsSinceLastPlay)
    }

    @Test
    fun `the hour chooses the day period`() {
        assertEquals(DjPeriod.NIGHT, facts(emptyList(), nowMs = at(2026, 12, 7, 2)).period)
        assertEquals(DjPeriod.MORNING, facts(emptyList(), nowMs = at(2026, 12, 7, 9)).period)
        assertEquals(DjPeriod.AFTERNOON, facts(emptyList(), nowMs = at(2026, 12, 7, 14)).period)
        assertEquals(DjPeriod.EVENING, facts(emptyList(), nowMs = at(2026, 12, 7, 19)).period)
    }

    @Test
    fun `a playlist name is kept, a blank one is not`() {
        assertEquals("Late Night Drive", facts(emptyList(), playlist = "Late Night Drive").playlist)
        assertNull(facts(emptyList(), playlist = "  ").playlist)
    }

    @Test
    fun `dates Spotify sends are read, junk is not`() {
        assertTrue((DjDates.parse("2019-03-04T09:12:33Z") ?: 0L) > 0L)
        assertTrue((DjDates.parse("2019-03-04") ?: 0L) > 0L)
        assertNull(DjDates.parse(""))
        assertNull(DjDates.parse("not a date"))
    }
}
