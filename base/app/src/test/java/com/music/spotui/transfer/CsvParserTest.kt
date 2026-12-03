/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvParserTest {

    @Test fun quotedFieldsKeepCommasAndDoubledQuotes() {
        val csv = "Title,Artist,Album\n\"Hello, Goodbye\",\"The Beatles\",\"Magical Mystery Tour\"\n\"Say \"\"Hi\"\"\",\"X\",\"Y\"\n"
        val rows = CsvParser.parse(csv).tracks
        assertEquals(2, rows.size)
        assertEquals("Hello, Goodbye", rows[0].title)
        assertEquals("The Beatles", rows[0].artist)
        assertEquals("Say \"Hi\"", rows[1].title)
    }

    @Test fun columnsAreFoundInAnyOrder() {
        val csv = "Album,Artist,Title\nDiscovery,Daft Punk,One More Time\n"
        val row = CsvParser.parse(csv).tracks.single()
        assertEquals("One More Time", row.title)
        assertEquals("Daft Punk", row.artist)
        assertEquals("Discovery", row.album)
    }

    @Test fun byteOrderMarkAndWindowsLineEndsAreRead() {
        val csv = "\uFEFFTitle,Artist\r\nSong,A\r\nOther,B\r\n"
        assertEquals(listOf("Song", "Other"), CsvParser.parse(csv).tracks.map { it.title })
    }

    @Test fun semicolonDelimitedFilesAreRead() {
        val csv = "Title;Artist;Album\nSong;A;B\n"
        val row = CsvParser.parse(csv).tracks.single()
        assertEquals("Song", row.title)
        assertEquals("B", row.album)
    }

    @Test fun colonDurationsBecomeMilliseconds() {
        val csv = "Title,Artist,Duration\nSong,A,3:45\n"
        assertEquals(225_000L, CsvParser.parse(csv).tracks.single().durationMs)
    }

    @Test fun thousandsSeparatorsInNumbersAreIgnored() {
        val csv = "Title,Artist,Duration ms\nSong,A,\"225,000\"\n"
        assertEquals(225_000L, CsvParser.parse(csv).tracks.single().durationMs)
    }

    @Test fun aFileWithoutHeaderFallsBackToTitleArtistAlbum() {
        val result = CsvParser.parse("Song,A,B\n")
        assertEquals("Song", result.tracks.single().title)
        assertTrue(result.problems.isNotEmpty())
    }

    @Test fun rowsWithoutATitleAreSkippedAndBlankLinesIgnored() {
        val csv = "Title,Artist\n\n,A\nSong,B\n\n"
        val result = CsvParser.parse(csv)
        assertEquals(1, result.tracks.size)
        assertEquals(1, result.skipped)
    }

    @Test fun anUnclosedQuoteStillYieldsTheLinesBefore() {
        val csv = "Title,Artist\nSong,A\nBroken,\"open\n"
        val rows = CsvParser.parse(csv).tracks
        assertEquals("Song", rows.first().title)
        assertTrue(rows.size >= 1)
    }

    @Test fun spotifyExportHeadersAreRecognised() {
        val csv = "Track name,Artist name(s),Album name\nSong,A,B\n"
        val row = CsvParser.parse(csv).tracks.single()
        assertEquals("Song", row.title)
        assertEquals("A", row.artist)
        assertEquals("B", row.album)
    }

    @Test fun escapedQuotesInsideAnArtistNameSurvive() {
        val csv = "Title,Artist\nSong,\"Guns \"\"N\"\" Roses\"\n"
        assertEquals("Guns \"N\" Roses", CsvParser.parse(csv).tracks.single().artist)
    }

    @Test fun emptyInputGivesNoRows() {
        assertNull(CsvParser.parse("").tracks.firstOrNull())
    }
}
