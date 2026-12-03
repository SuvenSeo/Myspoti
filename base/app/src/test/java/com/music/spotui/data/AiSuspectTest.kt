package com.music.spotui.data

import com.music.spotui.data.index.AiSuspect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSuspectTest {
    private fun verdict(name: String = "Song", artists: List<String> = listOf("Someone"), album: String = "", genres: List<String> = emptyList()) =
        AiSuspect.check(name, artists, album, genres)

    @Test fun aGenerativeServiceInTheCreditsIsASuspect() {
        val v = verdict(artists = listOf("Suno AI"))
        assertTrue(v.suspect)
        assertTrue(AiSuspect.Reason.SERVICE_NAME in v.reasons)
    }

    @Test fun theServiceIsFoundHoweverItIsWritten() {
        assertTrue(verdict(album = "Made with UDIO").suspect)
        assertTrue(verdict(name = "boomy mix").suspect)
    }

    @Test fun anExplicitPhraseIsASuspect() {
        val v = verdict(album = "AI Generated Vol. 2")
        assertTrue(v.suspect)
        assertTrue(AiSuspect.Reason.PHRASE in v.reasons)
    }

    @Test fun theHyphenatedPhraseCountsToo() {
        assertTrue(verdict(artists = listOf("The AI-Generated Band")).suspect)
    }

    @Test fun aStandaloneAiInTheArtistLineIsASuspect() {
        val v = verdict(artists = listOf("AI"))
        assertTrue(v.suspect)
        assertTrue(AiSuspect.Reason.STANDALONE_AI in v.reasons)
    }

    @Test fun aStandaloneAiInTheAlbumIsASuspect() {
        assertTrue(verdict(album = "AI").suspect)
    }

    @Test fun aiInTheMiddleOfANameIsNotAStandaloneAi() {
        val v = verdict(artists = listOf("Kaisa"))
        assertFalse(v.suspect)
    }

    @Test fun theTitleAloneDoesNotMakeTheStandaloneGuess() {
        // Plenty of songs are called "AI" for other reasons: the byline is what the guess reads.
        assertFalse(verdict(name = "AI").suspect)
    }

    @Test fun aGenreOfAiIsASuspect() {
        val v = verdict(genres = listOf("AI"))
        assertTrue(v.suspect)
        assertTrue(AiSuspect.Reason.GENRE in v.reasons)
    }

    @Test fun anOrdinarySongIsNotASuspect() {
        val v = verdict(name = "Rolling in the Deep", artists = listOf("Adele"), album = "21", genres = listOf("pop"))
        assertFalse(v.suspect)
        assertEquals(emptyList<AiSuspect.Reason>(), v.reasons)
    }

    @Test fun reasonsAreNotRepeated() {
        val v = verdict(name = "AI music", artists = listOf("Suno"), album = "AI generated")
        assertEquals(v.reasons.size, v.reasons.distinct().size)
    }
}
