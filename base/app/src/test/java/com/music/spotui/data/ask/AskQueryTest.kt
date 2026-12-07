package com.music.spotui.data.ask

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AskQueryTest {
    private val now = 1_800_000_000_000L

    private fun parse(s: String) = AskParser.parse(s, now)

    @Test fun anArtistQuestionIsAnArtistClause() {
        val q = parse("songs by Radiohead")
        assertEquals(1, q.groups.size)
        assertEquals(listOf<AskClause>(AskClause.Artist("Radiohead")), q.groups[0])
    }

    @Test fun anArtistWithSpacesKeepsTheWholeName() {
        val q = parse("songs by Tyler, The Creator")
        assertEquals(listOf<AskClause>(AskClause.Artist("Tyler, The Creator")), q.groups[0])
    }

    @Test fun aQuotedLineIsALyric() {
        val q = parse("the one that goes \"i'm a creep, i'm a weirdo\"")
        assertEquals(listOf<AskClause>(AskClause.Lyric("i'm a creep, i'm a weirdo")), q.groups[0])
    }

    @Test fun aLineAfterGoesIsALyricEvenUnquoted() {
        val q = parse("the song that goes please please me")
        assertEquals(listOf<AskClause>(AskClause.Lyric("please please me")), q.groups[0])
    }

    @Test fun fromAYearIsAYearClause() {
        assertEquals(listOf<AskClause>(AskClause.Year(1997)), parse("from 1997").groups[0])
        assertEquals(listOf<AskClause>(AskClause.Year(2004)), parse("released in 2004").groups[0])
    }

    @Test fun longerThanMinutesIsMilliseconds() {
        assertEquals(listOf<AskClause>(AskClause.LongerThan(6 * 60_000L)), parse("longer than 6 minutes").groups[0])
        assertEquals(listOf<AskClause>(AskClause.LongerThan(90_000L)), parse("over 1.5 min").groups[0])
        assertEquals(listOf<AskClause>(AskClause.LongerThan(3_600_000L)), parse("longer than an hour").groups[0])
    }

    @Test fun shorterThanIsItsOwnClause() {
        assertEquals(listOf<AskClause>(AskClause.ShorterThan(120_000L)), parse("under 2 minutes").groups[0])
    }

    @Test fun notPlayedInAYearIsARelativeWindow() {
        val q = parse("not played in a year")
        val c = q.groups[0].single() as AskClause.NotPlayedSince
        assertEquals(now - 365L * 86_400_000, c.sinceMs)
    }

    @Test fun notPlayedInSixMonthsCountsTheMonths() {
        val q = parse("songs not played in 6 months")
        val c = q.groups[0].single() as AskClause.NotPlayedSince
        assertEquals(now - 6 * 30L * 86_400_000, c.sinceMs)
    }

    @Test fun mostPlayedIsTheOrderNotAFilter() {
        val q = parse("most played")
        assertTrue(q.mostPlayed)
        assertTrue(q.isEmpty)
    }

    @Test fun andKeepsOneGroup() {
        val q = parse("songs by Queen and longer than 6 minutes")
        assertEquals(1, q.groups.size)
        assertEquals(2, q.groups[0].size)
        assertEquals(AskClause.Artist("Queen"), q.groups[0][0])
        assertEquals(AskClause.LongerThan(360_000), q.groups[0][1])
    }

    @Test fun orSplitsTheGroups() {
        val q = parse("by Queen or by ABBA")
        assertEquals(2, q.groups.size)
        assertEquals(AskClause.Artist("Queen"), q.groups[0].single())
        assertEquals(AskClause.Artist("ABBA"), q.groups[1].single())
    }

    @Test fun plainWordsAreAPlainSearch() {
        val q = parse("bohemian rhapsody")
        assertEquals(listOf<AskClause>(AskClause.Text("bohemian rhapsody")), q.groups[0])
    }

    @Test fun theFillersOfTheQuestionAreNotSearchedFor() {
        val q = parse("show me the songs by ABBA")
        assertEquals(listOf<AskClause>(AskClause.Artist("ABBA")), q.groups[0])
    }

    @Test fun aBlankQuestionHasNothing() {
        assertTrue(parse("   ").isEmpty)
    }

    @Test fun aTypoInATitleStillFindsIt() {
        val track = track("bohemian rhapsody", "Queen")
        assertNotNull(AskRanking.score(track, parse("bohemian rapsody")))
    }

    @Test fun theArtistFilterIsFuzzyButNotSloppy() {
        val queen = track("bohemian rhapsody", "Queen")
        assertNotNull(AskRanking.score(queen, parse("by Queeen")))
        assertNull(AskRanking.score(queen, parse("by ABBA")))
    }

    @Test fun aYearKeepsOnlyThatYear() {
        val old = track("song", "A", year = 1975)
        val modern = track("other", "B", year = 2020)
        assertNotNull(AskRanking.score(old, parse("from 1975")))
        assertNull(AskRanking.score(modern, parse("from 1975")))
    }

    @Test fun aYearNoSongKnowsIsNoMatch() {
        assertNull(AskRanking.score(track("song", "A", year = 0), parse("from 1975")))
    }

    @Test fun longerThanUsesTheLength() {
        val long = track("epic", "Band", durationMs = 7 * 60_000)
        assertNotNull(AskRanking.score(long, parse("longer than 6 minutes")))
        assertNull(AskRanking.score(long, parse("shorter than 6 minutes")))
    }

    @Test fun neverPlayedCountsAsNotPlayedInAYear() {
        val never = track("new", "Band", lastPlayed = 0)
        assertNotNull(AskRanking.score(never, parse("not played in a year")))
        val yesterday = track("fresh", "Band", lastPlayed = now - 86_400_000)
        assertNull(AskRanking.score(yesterday, parse("not played in a year")))
    }

    @Test fun aHalfRememberedLineFindsTheSong() {
        val song = track("Creep", "Radiohead", lyrics = listOf("i m a creep i m a weirdo", "what the hell am i doing here"))
        assertNotNull(AskRanking.score(song, parse("the one that goes \"i'm a weirdo\"")))
        assertNull(AskRanking.score(song, parse("the one that goes \"yellow submarine\"")))
    }

    @Test fun aSingleWordOfALyricMustBeTheWord() {
        val song = track("Creep", "Radiohead", lyrics = listOf("i m a creep i m a weirdo"))
        assertNotNull(AskRanking.score(song, parse("goes \"weirdo\"")))
        assertNull(AskRanking.score(song, parse("goes \"banana\"")))
    }

    @Test fun mostPlayedOrdersTheAnswerByPlays() {
        val rare = track("rare", "A", plays = 2)
        val loved = track("loved", "B", plays = 40)
        val answer = AskRanking.answer(listOf(rare, loved), parse("most played"))
        assertEquals(listOf("loved", "rare"), answer.map { it.title })
    }

    @Test fun orReturnsBothSides() {
        val a = track("a", "Queen")
        val b = track("b", "ABBA")
        val c = track("c", "Nirvana")
        val answer = AskRanking.answer(listOf(a, b, c), parse("by Queen or by ABBA"))
        assertEquals(setOf("a", "b"), answer.map { it.title }.toSet())
    }

    @Test fun fiveThousandSongsAreSearchedInUnderASecond() {
        val songs = (0 until 5_000).map { i ->
            track("song number $i", "Artist ${i % 200}", plays = i % 50,
                lyrics = listOf("line one of song $i", "the line that everybody remembers $i", "and another line $i"))
        }
        val text = System.nanoTime()
        val answer = AskRanking.answer(songs, parse("the one that goes \"everybody remembers 4321\""), 60)
        val elapsedMs = (System.nanoTime() - text) / 1_000_000
        assertEquals(1, answer.size)
        assertTrue("took ${elapsedMs}ms", elapsedMs < 1_000)
    }

    @Test fun aTextQuestionOverFiveThousandSongsIsFast() {
        val songs = (0 until 5_000).map { i -> track("song number $i", "Artist ${i % 200}") }
        val started = System.nanoTime()
        AskRanking.answer(songs, parse("song number 4999"))
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue("took ${elapsedMs}ms", elapsedMs < 1_000)
    }

    @Test fun theIndexKeepsOneRowPerSong() {
        val songs = listOf(song("1", "One", "A"), song("1", "One", "A"), song("2", "Two", "B"))
        val rows = listOf(row("1", plays = 7), row("2", plays = 1))
        val built = AskIndexBuilder.build(songs, rows, emptyMap())
        assertEquals(2, built.size)
        assertEquals(7, built.first { it.trackId == "1" }.playCount)
    }

    @Test fun theIndexTakesLyricsByTrackIdAndByTitle() {
        val songs = listOf(song("1", "One", "A"), song("2", "Two", "B"))
        val built = AskIndexBuilder.build(
            songs, emptyList(),
            mapOf("1" to listOf("hello"), AskText.fold("Two|B") to listOf("goodbye")),
        )
        assertEquals(listOf("hello"), built.first { it.trackId == "1" }.lyrics)
        assertEquals(listOf("goodbye"), built.first { it.trackId == "2" }.lyrics)
    }

    @Test fun theIndexFillsAYearFromTheAlbum() {
        val songs = listOf(song("1", "One", "A").copy(album = "Greatest Hits"))
        val built = AskIndexBuilder.build(songs, emptyList(), emptyMap(), mapOf("greatest hits" to 1993))
        assertEquals(1993, built.single().year)
    }

    @Test fun aSongIsAQueueableRow() {
        val s = track("Title", "Artist").copy(trackId = "abc", uri = "spotify:track:abc", coverUri = "c", durationMs = 123_000)
        val row = s.toSong()
        assertEquals("Title", row.title)
        assertEquals("Artist", row.singer)
        assertEquals("abc", row.spotifyTrackId)
        assertEquals(123_000, row.durationMs)
        assertEquals("spotify:track:abc", row.url)
    }

    @Test fun foldingStripsAccentsAndPunctuation() {
        assertEquals("beyonce crazy in love", AskText.fold("Beyoncé — Crazy in Love!"))
    }

    // ── helpers ──

    private fun track(
        title: String,
        artist: String,
        year: Int = 0,
        durationMs: Long = 200_000,
        plays: Int = 0,
        lastPlayed: Long = 0,
        lyrics: List<String> = emptyList(),
    ) = AskTrack(
        uri = "spotify:track:${title.hashCode()}", trackId = "${title.hashCode()}", title = title,
        artists = listOf(artist), year = year, durationMs = durationMs, playCount = plays,
        lastPlayed = lastPlayed, lyrics = lyrics,
    )

    private fun song(id: String, title: String, artist: String) = com.music.spotui.data.entity.SongsModel(
        id = 0, title = title, album = "", singer = artist, coverUri = "", url = "spotify:track:$id",
        spotifyTrackId = id, durationMs = 200_000,
    )

    private fun row(id: String, plays: Int = 0) = com.music.spotui.data.index.IndexedItem(
        uri = "spotify:track:$id", kind = com.music.spotui.data.index.IndexKind.TRACK, name = id,
        artists = listOf("A"), playCount = plays,
    )

    @Test fun aQueryDescribesItself() {
        val q = parse("songs by Queen and longer than 6 minutes")
        assertEquals("by Queen and longer than 6 min", q.describe())
        assertFalse(q.isEmpty)
    }
}
