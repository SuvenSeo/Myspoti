package com.music.spotui.data.scrobble

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ListenBrainz `submit-listens` body. */
class ListenBrainzTest {
    private fun entry(at: Long = 1_700_000_000L, album: String = "Album") =
        ScrobbleEntry("id$at", "Artist", "Song", album, 240, at, "SPOTIFY")

    @Test fun theBodyImportsTimedListens() {
        val body = ListenBrainz.payload(listOf(entry()))
        assertEquals("import", body.getString("listen_type"))
        assertEquals(1, body.getJSONArray("payload").length())
    }

    @Test fun aListenCarriesItsStartArtistsAndTrack() {
        val listen = ListenBrainz.payload(listOf(entry())).getJSONArray("payload").getJSONObject(0)
        assertEquals(1_700_000_000L, listen.getLong("listened_at"))
        val meta = listen.getJSONObject("track_metadata")
        assertEquals("Artist", meta.getString("artist_name"))
        assertEquals("Song", meta.getString("track_name"))
        assertEquals("Album", meta.getString("release_name"))
        assertEquals(240_000, meta.getJSONObject("additional_info").getInt("duration_ms"))
        assertEquals("Myspoti", meta.getJSONObject("additional_info").getString("submission_client"))
    }

    @Test fun anUnknownAlbumIsLeftOut() {
        val meta = ListenBrainz.payload(listOf(entry(album = ""))).getJSONArray("payload")
            .getJSONObject(0).getJSONObject("track_metadata")
        assertFalse(meta.has("release_name"))
    }

    @Test fun theOrderOfPlayIsKept() {
        val payload = ListenBrainz.payload(listOf(entry(300L), entry(100L), entry(200L)))
            .getJSONArray("payload")
        // The caller sends the queue's order; the builder does not reorder it.
        assertEquals(300L, payload.getJSONObject(0).getLong("listened_at"))
        assertEquals(100L, payload.getJSONObject(1).getLong("listened_at"))
    }

    @Test fun aBatchIsCappedAtTheApiLimit() {
        val many = (0 until ListenBrainz.BATCH + 25).map { entry(it.toLong()) }
        assertEquals(ListenBrainz.BATCH, ListenBrainz.payload(many).getJSONArray("payload").length())
    }

    @Test fun anEmptyBatchStillHasTheShape() {
        val body: JSONObject = ListenBrainz.payload(emptyList())
        assertEquals(0, body.getJSONArray("payload").length())
    }
}
