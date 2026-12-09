/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.data.api

import app.myspoti.api.MediaCard
import app.myspoti.api.MediaKind
import app.myspoti.api.Shelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeIdentityTest {
    private fun card(uri: String, kind: MediaKind = MediaKind.of(uri), title: String = "Same name") =
        MediaCard(uri, kind, title, null, emptyList())

    private fun shelf(vararg cards: MediaCard, uri: String? = null) =
        Shelf(uri, "Made for you", cards.toList(), cards.size)

    @Test fun sameNameDifferentAlbumsAndPlaylistsSurviveButExactIdentityDedupes() {
        val cards = listOf(
            card("spotify:album:aaa"), card("spotify:album:bbb"),
            card("spotify:playlist:ccc"), card("spotify:playlist:ddd"),
        )
        assertEquals(cards, homeShelves(listOf(shelf(*cards.toTypedArray(), card(cards.first().uri, title = "Renamed")))).single().items)
    }

    @Test fun repeatedTitlesDoNotHideDifferentShelves() {
        val first = shelf(card("spotify:album:aaa"))
        val second = shelf(card("spotify:album:bbb"))
        val named = first.copy(uri = "spotify:section:later")
        assertEquals(listOf(first, second, named), homeShelves(listOf(first, second, first, named)))
    }

    @Test fun invalidAndMismatchedCardsAreNotNavigable() {
        for (uri in listOf("", "   ", "spotify:album:", "spotify:album:invalid:id", "spotify:album:invalid/id",
            "spotify:playlist:aaa", "https://open.spotify.com/album/aaa")) {
            assertNull(uri, homeCardId(card(uri, MediaKind.ALBUM)))
        }
        assertEquals(emptyList<Shelf>(), homeShelves(listOf(shelf(card("spotify:album:")))))
    }

    @Test fun legacyAudiobookAndLikedAliasesStillRender() {
        assertEquals("Book1", homeCardId(card("spotify:show:Book1", MediaKind.AUDIOBOOK)))
        val canonical = card("spotify:collection:tracks")
        val legacy = card("spotify:user:some-user:collection")
        assertEquals(listOf(canonical), homeShelves(listOf(shelf(canonical, legacy))).single().items)
        assertNull(homeCardId(card("spotify:collection:your-episodes")))
    }
}
