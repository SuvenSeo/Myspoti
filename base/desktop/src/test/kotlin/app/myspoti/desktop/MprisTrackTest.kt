package app.myspoti.desktop

import app.myspoti.api.ArtistRef
import app.myspoti.api.ItemKind
import app.myspoti.api.NowPlaying
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class MprisTrackTest {
    @Test fun `the session's song - names, length in microseconds, cover and the song's address`() {
        val t = mprisTrack(NowPlaying(ItemKind.TRACK, "spotify:track:abc123", null, "Made-up Song", listOf(ArtistRef("spotify:artist:a", "Invented Band")), null, "https://i.example/c.jpg", 200_000))
        assertEquals("abc123", t.id)
        assertEquals(listOf("Invented Band"), t.artists)
        assertEquals(200_000_000L, t.lengthUs)
        assertEquals("https://i.example/c.jpg", t.artUrl)
        assertEquals("https://open.spotify.com/track/abc123", t.url)
        assertNull(mprisTrack(NowPlaying(ItemKind.TRACK, "ext:song:1", null, "Other", emptyList(), null, null, 1_000)).url)
    }
}
