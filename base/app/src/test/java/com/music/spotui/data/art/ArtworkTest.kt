package com.music.spotui.data.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkTest {
    @Test fun spotifyCoversClimbToTheLargestItHolds() {
        assertEquals("https://i.scdn.co/image/ab67616d0000b273aa11", Artwork.larger("https://i.scdn.co/image/ab67616d00001e02aa11"))
        assertEquals("https://i.scdn.co/image/ab67616d0000b273aa11", Artwork.larger("https://i.scdn.co/image/ab67616d00004851aa11"))
        // 640 is the ceiling: nothing bigger exists under that image id.
        assertEquals("https://i.scdn.co/image/ab67616d0000b273aa11", Artwork.larger("https://i.scdn.co/image/ab67616d0000b273aa11"))
    }

    @Test fun appleAndDeezerAreAskedForTheirMaster() {
        val apple = "https://is1-ssl.mzstatic.com/image/thumb/Music115/v4/e8/43/5f/x/886443919266.jpg/100x100bb.jpg"
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/Music115/v4/e8/43/5f/x/886443919266.jpg/10000x10000bb.jpg", Artwork.larger(apple))
        val deezer = "https://cdn-images.dzcdn.net/images/cover/5718f7c8/250x250-000000-80-0-0.jpg"
        assertEquals("https://cdn-images.dzcdn.net/images/cover/5718f7c8/1920x1920-000000-80-0-0.jpg", Artwork.larger(deezer))
        val archive = "https://coverartarchive.org/release/44e85a85/2687953789-500.jpg"
        assertEquals("https://coverartarchive.org/release/44e85a85/2687953789.jpg", Artwork.larger(archive))
    }

    @Test fun appleSleevesStayAtThePlayersDecodeSizeWithoutChangingListSizes() {
        val base = "https://is1-ssl.mzstatic.com/image/thumb/Music115/v4/x/886443919266.jpg"
        val master = Artwork.larger("$base/100x100bb.jpg")
        assertEquals("$base/10000x10000bb.jpg", master)
        val display = Artwork.cover(null, master)
        assertEquals("$base/2048x2048bb.jpg", display)
        assertEquals(display, Artwork.cover(null, display))
        assertEquals(display, Artwork.cover(null, "$base/100x100bb.jpg"))
        assertEquals("$base/640x640bb.jpg", Artwork.thumb(display, Artwork.LIST_PX))
    }

    @Test fun thePlayerKeepsProviderSupportedSizesAndLocalFiles() {
        val deezer = "https://cdn-images.dzcdn.net/images/cover/h/250x250-000000-80-0-0.jpg"
        val archive = "https://coverartarchive.org/release/a/123-500.jpg"
        val spotify = "https://i.scdn.co/image/ab67616d00004851aa11"
        for (source in listOf(deezer, archive, spotify, "content://media/external/audio/albumart/3", "file:///test.png", "")) {
            assertEquals(Artwork.larger(source), Artwork.cover(null, source))
        }
    }

    @Test fun anythingElseIsKept() {
        for (url in listOf("", "content://media/external/audio/albumart/3", "https://example.com/a.jpg",
                "https://i.scdn.co/image/ab6761610000f178cc", "https://i.scdn.co/image/ab67616d0000b273aa11-800x800.jpg")) {
            assertEquals(url, Artwork.larger(url))
        }
    }

    @Test fun aLookupIsKeyedByItsTrackElseByItsNames() {
        assertEquals("t:69kOkLUCkxIZYexIgSG8rq|random access memories", Artwork.lookup("69kOkLUCkxIZYexIgSG8rq", "Get Lucky", "Daft Punk", "Random Access Memories")!!.key)
        val byName = Artwork.lookup("", "Get Lucky (feat. Pharrell Williams)", "Daft  Punk", "Random Access Memories")!!
        assertEquals("n:get lucky feat pharrell williams|daft punk|random access memories", byName.key)
    }

    @Test fun nothingToLookUpByMeansNoLookup() {
        assertNull(Artwork.lookup("id", "  ", "Daft Punk", "Discovery"))
        assertNull(Artwork.lookup("id", "Get Lucky", "", "Discovery"))
    }

    private val lucky = Artwork.lookup("", "Get Lucky", "Daft Punk", "Random Access Memories")!!

    @Test fun namesMatchThroughCaseAccentsAndPunctuation() {
        assertTrue(Artwork.matches(lucky, "get lucky", "DAFT PUNK", "random access memories"))
        assertTrue(Artwork.matches(lucky, "Get Lucky", "Daft Punk", "Random  Access Memories"))
        assertTrue(Artwork.matches(Artwork.lookup("", "Beyoncé", "Beyoncé", "Lemonade")!!, "BEYONCE", "BEYONCE", "Lemonade"))
        assertFalse(Artwork.matches(lucky, "Get Lucky", "Daft Punk", "Random Access Memories (Drumless Edition)"))
    }

    @Test fun theArtistOnOurSideHasToBeCredited() {
        assertTrue(Artwork.matches(lucky, "Get Lucky", "Daft Punk, Pharrell Williams & Nile Rodgers", "Random Access Memories"))
        assertFalse(Artwork.matches(lucky, "Get Lucky", "Pharrell Williams", "Random Access Memories"))
    }

    @Test fun aRemixSingleIsNotTheAlbumTrack() {
        // Apple's search answers "Blinding Lights (Remix)" first for the plain title: the title
        // and the album are what keep it out.
        val blinding = Artwork.lookup("", "Blinding Lights", "The Weeknd", "After Hours")!!
        assertFalse(Artwork.matches(blinding, "Blinding Lights (Remix)", "The Weeknd", "Blinding Lights (Remix) - Single"))
        assertTrue(Artwork.matches(blinding, "Blinding Lights", "The Weeknd", "After Hours"))
    }
    @Test fun happierDoesNotGetTheCompilationSleeveEvenWithTheSameIsrc() {
        val single = Artwork.lookup("2dpaYNEQHiRxtZbfNsse99", "Happier", "Marshmello, Bastille", "Happier")!!
        assertFalse(Artwork.matchesIsrcRelease(single, "Happier", "4 ALL AGES: Pop Music", "USUG11801651", "USUG11801651"))
        assertFalse(Artwork.matchesIsrcRelease(single, "Happier", "Happier", "USUG11801651", "USUG11801652"))
        assertFalse(Artwork.matchesIsrcRelease(single, "Happier (Stripped)", "Happier", "USUG11801651", "USUG11801651"))
        assertTrue(Artwork.matchesIsrcRelease(single, "Happier", "Happier", "USUG11801651", "usug11801651"))
        assertTrue(Artwork.matches(single, "Happier", "Marshmello & Bastille", "Happier - Single"))
        assertFalse(Artwork.matches(single, "Happier", "Marshmello tribute", "Happier (Slowed + Reverb) - Single"))
        assertFalse(single.key == single.copy(album = "4 ALL AGES: Pop Music").key)
        assertNull(Artwork.lookup("same", "Happier", "Marshmello", ""))
    }

    @Test fun nonLatinNamesKeepTheirLettersAndVowelMarks() {
        val tamil = Artwork.lookup("track", "முன்பே வா", "ஏ. ஆர். ரகுமான்", "சில்லுனு ஒரு காதல்")!!
        assertTrue(Artwork.matches(tamil, "முன்பே வா", "ஏ ஆர் ரகுமான்", "சில்லுனு ஒரு காதல்"))
        assertFalse(Artwork.matches(tamil, "முன்பே வா", "ஏ ஆர் ரகுமான்", "தமிழ் பாடல்கள்"))
        assertFalse(Artwork.matches(tamil, "முன்பே வீ", "ஏ ஆர் ரகுமான்", "சில்லுனு ஒரு காதல்"))
        val hindi = Artwork.lookup("track", "केसरिया", "अरिजीत सिंह", "ब्रह्मास्त्र")!!
        assertFalse(Artwork.matches(hindi, "केसरिया", "अरिजीत सिंह", "संग्रह"))
    }
}
