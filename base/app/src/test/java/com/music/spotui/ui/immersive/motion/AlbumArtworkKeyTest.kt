package com.music.spotui.ui.immersive.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumArtworkKeyTest {
    @Test fun rawIdsAndAlbumUrisShareTheSameIdentity() {
        assertEquals("spotify:album:AbC123", albumArtworkUri("AbC123"))
        assertEquals(albumArtworkUri("AbC123"), albumArtworkUri("spotify:album:AbC123"))
        assertNotEquals(albumArtworkUri("AbC123"), albumArtworkUri("abc123"))
    }

    @Test fun missingOrNonAlbumIdsFallBack() {
        for (value in listOf(null, "", "  ", "spotify:album:", "spotify:playlist:AbC123", "Ab/C123", "name only")) {
            assertNull(albumArtworkUri(value))
        }
    }

    @Test fun duplicateCardsDoNotShareAnArtworkKey() {
        val key = AlbumArtworkKey("spotify:album:AbC123", "home-entry-1", "card-1")
        assertNotEquals(key, key.copy(cardToken = "card-2"))
        assertNotEquals(key, key.copy(homeEntry = "home-entry-2"))
    }

    @Test fun onlyTheAlbumOpenedByThisExactTapCanClaimTheCover() {
        val key = AlbumArtworkKey("spotify:album:AbC123", "home-entry", "card")
        val visit = AlbumArtworkVisit(key, "https://example.test/cover", "album-entry")
        assertTrue(visit.matches(albumArtworkUri("AbC123"), "album-entry"))
        assertFalse(visit.matches(albumArtworkUri("AbC123"), "another-album-entry"))
        assertFalse(visit.matches(albumArtworkUri("xyz987"), "album-entry"))
        assertFalse(visit.matches(null, "album-entry"))
    }
}
