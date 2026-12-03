/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonParserTest {

    @Test fun aPlainListOfTracksIsRead() {
        val json = """[{"title":"One More Time","artist":"Daft Punk","album":"Discovery"}]"""
        val row = JsonParser.parse(json).tracks.single()
        assertEquals("One More Time", row.title)
        assertEquals("Daft Punk", row.artist)
        assertEquals("Discovery", row.album)
    }

    @Test fun tracksInsideAWrapperObjectAreFound() {
        val json = """{"tracks":[{"title":"A","artist":"B"},{"title":"C","artist":"D"}]}"""
        assertEquals(listOf("A", "C"), JsonParser.parse(json).tracks.map { it.title })
    }

    @Test fun aSpotifyPlaylistExportIsRead() {
        val json = """
            {"playlists":[{"name":"Road trip","items":[
              {"track":{"trackName":"Africa","artistName":"Toto","albumName":"Toto IV"}},
              {"track":{"trackName":"Dreams","artistName":"Fleetwood Mac"}}
            ]}]}
        """.trimIndent()
        val tracks = JsonParser.parse(json).tracks
        assertEquals(listOf("Africa", "Dreams"), tracks.map { it.title })
        assertEquals("Toto IV", tracks.first().album)
    }

    @Test fun theExtendedStreamingHistoryShapeIsRead() {
        val json = """
            [{"master_metadata_track_name":"Yesterday","master_metadata_album_artist_name":"The Beatles",
              "master_metadata_album_album_name":"Help!","ms_played":125000}]
        """.trimIndent()
        val row = JsonParser.parse(json).tracks.single()
        assertEquals("Yesterday", row.title)
        assertEquals("Help!", row.album)
        assertEquals(125_000L, row.durationMs)
    }

    @Test fun artistsAsAnArrayOfObjectsReadAsAList() {
        val json = """[{"name":"Song","artists":[{"name":"A"},{"name":"B"}],"duration_ms":200000}]"""
        val row = JsonParser.parse(json).tracks.single()
        assertEquals("A, B", row.artist)
        assertEquals(200_000L, row.durationMs)
    }

    @Test fun aNestedTrackObjectIsRead() {
        val json = """{"items":[{"track":{"name":"Song","album":{"name":"Album"},"artists":[{"name":"Artist"}]}}]}"""
        val row = JsonParser.parse(json).tracks.single()
        assertEquals("Song", row.title)
        assertEquals("Album", row.album)
        assertEquals("Artist", row.artist)
    }

    @Test fun invalidJsonSaysSoInsteadOfCrashing() {
        val result = JsonParser.parse("{not json")
        assertTrue(result.tracks.isEmpty())
        assertTrue(result.problems.isNotEmpty())
    }

    @Test fun entriesWithoutATitleAreSkipped() {
        val json = """[{"artist":"A"},{"title":"B","artist":"C"}]"""
        assertEquals(listOf("B"), JsonParser.parse(json).tracks.map { it.title })
    }

    @Test fun stringDurationsAreUnderstood() {
        val json = """[{"title":"S","artist":"A","duration":"3:45"}]"""
        assertEquals(225_000L, JsonParser.parse(json).tracks.single().durationMs)
    }

    @Test fun aPlaylistObjectIsNotMistakenForATrack() {
        val json = """{"playlists":[{"name":"My list","tracks":[{"name":"Song","artists":[{"name":"A"}]}]}]}"""
        assertEquals(listOf("Song"), JsonParser.parse(json).tracks.map { it.title })
    }
}
