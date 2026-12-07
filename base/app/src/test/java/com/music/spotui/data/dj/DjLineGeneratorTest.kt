package com.music.spotui.data.dj

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the DJ says: which template a song's facts call for, what each strength may say, and that a
 * line is never the same twice in a row. Pure facts, no player and no voice.
 */
class DjLineGeneratorTest {
    private fun facts(
        playCount: Int = 3,
        lastPlayedMs: Long? = 1_760_000_000_000L,
        addedAtMs: Long? = null,
        albumStreak: Int = 1,
        albumThrough: DjFacts.Month? = null,
        playsThisYear: Int = 3,
        firstPlayEver: Boolean = false,
        firstPlayOfArtist: Boolean = false,
        playlist: String? = null,
        hourOfDay: Int = 20,
        daysSinceLastPlay: Int? = 12,
        year: Int = 2026,
        album: String = "In Rainbows",
    ) = DjFacts(
        key = "spotify:track:nude", title = "Nude", artist = "Radiohead", album = album,
        playCount = playCount, lastPlayedMs = lastPlayedMs, addedAtMs = addedAtMs,
        albumStreak = albumStreak, albumThrough = albumThrough, playsThisYear = playsThisYear,
        firstPlayEver = firstPlayEver, firstPlayOfArtist = firstPlayOfArtist, playlist = playlist,
        hourOfDay = hourOfDay, daysSinceLastPlay = daysSinceLastPlay, year = year,
    )

    private fun pick(f: DjFacts, strength: DjStrength = DjStrength.HISTORY, avoid: DjTemplate? = null) =
        DjLineGenerator.pick(f, strength, avoid)?.template

    @Test
    fun `off says nothing at all`() {
        assertNull(DjLineGenerator.pick(facts(), DjStrength.OFF))
        assertTrue(DjLineGenerator.candidates(facts(), DjStrength.OFF).isEmpty())
    }

    @Test
    fun `an old library song never played is the strongest line`() {
        val f = facts(playCount = 0, lastPlayedMs = null, addedAtMs = 1_551_700_800_000L, firstPlayEver = true,
            firstPlayOfArtist = true, daysSinceLastPlay = null)
        assertEquals(DjTemplate.NEVER_PLAYED, pick(f))
    }

    @Test
    fun `a play-through outranks a streak`() {
        val f = facts(albumStreak = 4, albumThrough = DjFacts.Month(2026, 3))
        assertEquals(DjTemplate.STRAIGHT_THROUGH, pick(f))
    }

    @Test
    fun `three in a row is named as such`() {
        assertEquals(DjTemplate.STREAK, pick(facts(albumStreak = 3)))
    }

    @Test
    fun `two in a row is not a streak`() {
        assertEquals(DjTemplate.TIME_OF_DAY, pick(facts(albumStreak = 2)))
    }

    @Test
    fun `time away is a return`() {
        assertEquals(DjTemplate.RETURNING, pick(facts(daysSinceLastPlay = 200)))
    }

    @Test
    fun `a first song by an artist says so`() {
        assertEquals(DjTemplate.FIRST_ARTIST, pick(facts(firstPlayOfArtist = true)))
    }

    @Test
    fun `many plays this year are said`() {
        assertEquals(DjTemplate.MOST_PLAYED, pick(facts(playsThisYear = 7)))
    }

    @Test
    fun `introductions never read the history`() {
        val f = facts(albumStreak = 6, albumThrough = DjFacts.Month(2026, 3), playsThisYear = 9, daysSinceLastPlay = 300)
        val templates = DjLineGenerator.candidates(f, DjStrength.INTRODUCTIONS)
        assertTrue(templates.none { it.history })
    }

    @Test
    fun `the playlist is named before the album`() {
        assertEquals(DjTemplate.FROM_PLAYLIST, pick(facts(playlist = "Late Night Drive"), DjStrength.INTRODUCTIONS))
    }

    @Test
    fun `a plain song gets the plain line`() {
        assertEquals(DjTemplate.TIME_OF_DAY, pick(facts()))
        assertEquals(DjTemplate.FROM_ALBUM, pick(facts(), avoid = DjTemplate.TIME_OF_DAY))
        assertEquals(DjTemplate.PLAIN, pick(facts(album = ""), avoid = DjTemplate.TIME_OF_DAY))
    }

    @Test
    fun `the previous template is passed over when another fits`() {
        val f = facts(albumStreak = 3)
        assertEquals(DjTemplate.STREAK, pick(f))
        assertEquals(DjTemplate.TIME_OF_DAY, pick(f, avoid = DjTemplate.STREAK))
    }

    @Test
    fun `the same facts always give the same line`() {
        val f = facts(albumThrough = DjFacts.Month(2026, 3))
        val first = DjLineGenerator.pick(f, DjStrength.HISTORY)
        repeat(20) { assertEquals(first, DjLineGenerator.pick(f, DjStrength.HISTORY)) }
    }
}
