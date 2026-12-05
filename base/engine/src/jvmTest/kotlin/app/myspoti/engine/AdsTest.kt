package app.myspoti.engine

import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Which tracks are ads, and where a song's end goes with an ad due after it. */
class AdsTest {
    private fun song(uri: String, name: String = "A song") = SmTrack(TrackMetadata(uri, name, contextUri = "spotify:playlist:p"), contentType = "TRACK")
    private val ad = SmTrack(TrackMetadata("spotify:ad:a", "Advertisement", duration = 27_000), contentType = "AD")
    private fun ref(i: Int) = StateIndexRef(i)
    private fun state(id: String, track: Int, advance: Int? = null, skip: Int? = null, show: Int? = null, repeat: Boolean = false) =
        SmState(id, track, transitions = Transitions(skipNext = skip?.let(::ref), advance = advance?.let(::ref), showNext = show?.let(::ref)),
            options = StateOptions(repeatingTrack = repeat))

    @Test fun `ads by their content type or their metadata, and a song named after one is none`() {
        assertTrue(Ads.isAd(ad))
        assertTrue(Ads.isAd(SmTrack(TrackMetadata("spotify:ad:b"))))
        assertTrue(Ads.isAd(SmTrack(TrackMetadata("spotify:track:x", isAdvertisement = JsonPrimitive(true)))))
        assertTrue(Ads.isAd(SmTrack(TrackMetadata("spotify:track:x", isAdvertisement = JsonPrimitive("true")))))
        assertTrue(Ads.isAd(SmTrack(TrackMetadata("spotify:track:x", adId = JsonPrimitive("123")))))
        assertFalse(Ads.isAd(song("spotify:track:x", name = "Ad")))
        assertFalse(Ads.isAd(SmTrack(TrackMetadata("spotify:track:x", isAdvertisement = JsonPrimitive(false), adId = JsonPrimitive("")))))
        assertFalse(Ads.isAd(SmTrack(TrackMetadata("spotify:episode:x"), contentType = "EPISODE")))
    }

    @Test fun `an item whose only audio is on the ad host is an ad, whatever it says it is`() {
        fun item(url: String) = SmTrack(TrackMetadata("spotify:track:x"), mapOf("file_urls_mp3" to listOf(ManifestFile(fileUrl = url))), contentType = "TRACK")
        assertTrue(Ads.isAd(item("https://adstudio-assets.scdn.co/mp3/0000.mp3")))
        assertTrue(Ads.isAd(item("https://audio-ak.scdn.co/mp3-ad/0000")))
        assertFalse(Ads.isAd(item("https://audio-ak.scdn.co/mp3/0000")))
        assertFalse(Ads.isAd(item("https://example.com/adstudio-assets.scdn.co/x.mp3")))
        assertFalse(Ads.isAd(SmTrack(TrackMetadata("spotify:track:x"), mapOf("file_ids_mp4" to listOf(ManifestFile(fileId = "f", format = "10"))))))
    }

    @Test fun `a song goes on as the machine says when no ad is due`() {
        val m = StateMachine("m", listOf(song("spotify:track:1"), song("spotify:track:2")), listOf(state("s0", 0, advance = 1, skip = 1), state("s1", 1)))
        assertEquals(Ads.End.To(ref(1)).to.stateIndex, (Ads.onEnd(m, 0) as Ads.End.To).to.stateIndex)
        assertEquals(null, (Ads.onEnd(m, 0) as Ads.End.To).leftOut)
        assertEquals(Ads.End.Nothing, Ads.onEnd(m, 1))
    }

    @Test fun `an ad at the end is left out for the song the skip goes to`() {
        val m = StateMachine("m", listOf(song("spotify:track:1"), song("spotify:track:2"), ad), listOf(state("s0", 0, advance = 2, skip = 1), state("s1", 1), state("ad", 2)))
        val end = Ads.onEnd(m, 0) as Ads.End.To
        assertEquals(1, end.to.stateIndex)
        assertEquals("spotify:ad:a", end.leftOut?.metadata?.uri)
    }

    @Test fun `an ad both ways on is the end, with the song shown next after it`() {
        val m = StateMachine("m", listOf(song("spotify:track:1"), song("spotify:track:2"), ad),
            listOf(state("s0", 0, advance = 3, skip = 3, show = 1), state("show", 1), state("s2", 1), state("ad", 2)))
        assertEquals(Ads.End.Ad(ad, "spotify:track:2"), Ads.onEnd(m, 0))
        assertTrue(Ads.skipLeadsToAd(m, 0))
        // Nothing shown next: the end of the break is the caller's own guess.
        val bare = StateMachine("m", listOf(song("spotify:track:1"), ad), listOf(state("s0", 0, advance = 1, skip = 1), state("ad", 1)))
        assertEquals(Ads.End.Ad(ad, null), Ads.onEnd(bare, 0))
    }

    @Test fun `repeat one goes round to the same song, not on through the skip`() {
        val m = StateMachine("m", listOf(song("spotify:track:1"), song("spotify:track:2"), ad),
            listOf(state("s0", 0, advance = 3, skip = 2, repeat = true), state("again", 0, show = 2, repeat = true), state("s2", 1), state("ad", 2)))
        val end = Ads.onEnd(m, 0) as Ads.End.To
        assertEquals(1, end.to.stateIndex)
        // No repeat state sent: the song itself is the one to play again after the ad.
        val noRepeat = StateMachine("m", listOf(song("spotify:track:1"), song("spotify:track:2"), ad),
            listOf(state("s0", 0, advance = 2, skip = 1, repeat = true), state("s1", 1), state("ad", 2)))
        assertEquals(Ads.End.Ad(ad, "spotify:track:1"), Ads.onEnd(noRepeat, 0))
    }

    @Test fun `consecutive ads preserve the next song and cycles end the search`() {
        val m = StateMachine("m", listOf(song("spotify:track:1"), ad, song("spotify:track:2")),
            listOf(state("song", 0, advance = 1, skip = 2), state("ad1", 1, advance = 2),
                state("ad2", 1, advance = 3), state("next", 2)))
        assertEquals(Ads.End.Ad(ad, "spotify:track:2"), Ads.onEnd(m, 0))
        val loop = StateMachine("loop", m.tracks, m.states.take(2) + state("ad2", 1, advance = 1))
        assertEquals(Ads.End.Ad(ad, null), Ads.onEnd(loop, 0))
    }
}
