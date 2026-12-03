/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    @Test fun extinfLinesGiveArtistDurationAndTitle() {
        val m3u = "#EXTM3U\n#EXTINF:225,Daft Punk - Get Lucky\nmusic/get lucky.mp3\n"
        val row = M3uParser.parse(m3u).tracks.single()
        assertEquals("Get Lucky", row.title)
        assertEquals("Daft Punk", row.artist)
        assertEquals(225_000L, row.durationMs)
    }

    @Test fun aFileWithoutExtinfNamesTracksFromTheirPaths() {
        val m3u = "music/Toto - Africa.mp3\nmusic/Dreams.flac\n"
        val rows = M3uParser.parse(m3u, playlistName = "Trip").tracks
        assertEquals("Africa", rows[0].title)
        assertEquals("Toto", rows[0].artist)
        assertEquals("Dreams", rows[1].title)
        assertEquals("Trip", rows[1].album)
    }

    @Test fun byteOrderMarkAndWindowsLineEndsAreRead() {
        val m3u = "\uFEFF#EXTM3U\r\n#EXTINF:100,A - B\r\nb.mp3\r\n"
        assertEquals("B", M3uParser.parse(m3u).tracks.single().title)
    }

    @Test fun anExtinfWithOnlyATitleKeepsItAsTheTitle() {
        val m3u = "#EXTINF:100,Solo Song\ns.mp3\n"
        val row = M3uParser.parse(m3u).tracks.single()
        assertEquals("Solo Song", row.title)
        assertEquals("", row.artist)
    }

    @Test fun anHlsStreamIsRefusedRatherThanImported() {
        val m3u = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:6\nsegment1.ts\n"
        val result = M3uParser.parse(m3u)
        assertTrue(result.tracks.isEmpty())
        assertTrue(result.problems.isNotEmpty())
    }

    @Test fun commentsAndUrnLinesAreIgnored() {
        val m3u = "#EXTM3U\n# a comment\n#EXTINF:10,A - B\nhttp://example.test/b.mp3\n"
        assertEquals(1, M3uParser.parse(m3u).tracks.size)
    }

    @Test fun underscoresInFileNamesBecomeSpaces() {
        val m3u = "music/Artist_-_Some_Title.mp3\n"
        val row = M3uParser.parse(m3u).tracks.single()
        assertEquals("Some Title", row.title)
        assertEquals("Artist", row.artist)
    }
}
