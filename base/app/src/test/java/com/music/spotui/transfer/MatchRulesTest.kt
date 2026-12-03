/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchRulesTest {

    private fun source(title: String, artist: String, album: String = "", ms: Long = 0) =
        SourceTrack(title, artist, album, ms)

    private fun track(title: String, artist: String, album: String = "", ms: Long = 0, id: String = title) =
        CatalogTrack(id, title, artist, album, ms)

    @Test fun theSameTitleAndArtistIsCertain() {
        val row = MatchRules.resolve(source("Get Lucky", "Daft Punk"), listOf(track("Get Lucky", "Daft Punk")))
        assertEquals(Confidence.HIGH, row.confidence)
        assertEquals(RowState.ACCEPTED, row.state)
        assertNotNull(row.match)
    }

    @Test fun accentsAndPunctuationDoNotLowerTheMatch() {
        val row = MatchRules.resolve(source("Déjà Vu", "Beyoncé"), listOf(track("Deja Vu", "Beyonce")))
        assertEquals(Confidence.HIGH, row.confidence)
    }

    @Test fun aRemasteredSuffixStillMatches() {
        val row = MatchRules.resolve(source("Bohemian Rhapsody", "Queen"), listOf(track("Bohemian Rhapsody (Remastered 2011)", "Queen")))
        assertEquals(Confidence.HIGH, row.confidence)
    }

    @Test fun aFeaturingSuffixIsIgnored() {
        val row = MatchRules.resolve(source("Get Lucky", "Daft Punk"), listOf(track("Get Lucky (feat. Pharrell Williams)", "Daft Punk")))
        assertEquals(Confidence.HIGH, row.confidence)
    }

    @Test fun anotherArtistLowersTheConfidence() {
        val right = MatchRules.score(source("Hello", "Adele"), track("Hello", "Adele"))
        val wrong = MatchRules.score(source("Hello", "Adele"), track("Hello", "Lionel Richie"))
        assertTrue(right > wrong)
    }

    @Test fun aLengthMoreThanAMinuteOffIsNotAMatch() {
        val row = MatchRules.resolve(source("Song", "Artist", ms = 200_000), listOf(track("Song", "Artist", ms = 400_000)))
        assertNull(row.match)
        assertEquals(RowState.MISSING, row.state)
    }

    @Test fun theCloserLengthWinsBetweenTwoNearEqualScores() {
        val closer = track("Song", "Artist", ms = 198_000, id = "closer")
        val further = track("Song", "Artist", ms = 203_500, id = "further")
        val row = MatchRules.resolve(source("Song", "Artist", ms = 200_000), listOf(further, closer))
        assertEquals("closer", row.match?.id)
    }

    @Test fun threeAlternativesAreKeptBesideTheChoice() {
        val candidates = (1..6).map { track("Song", "Artist", "Album $it", id = "id$it") }
        val row = MatchRules.resolve(source("Song", "Artist"), candidates)
        assertEquals(MatchRules.MAX_ALTERNATIVES, row.alternatives.size)
        assertTrue(row.alternatives.none { it.track.id == row.match?.id })
    }

    @Test fun rankedCandidatesAreBestFirst() {
        val good = track("Song", "Artist", id = "good")
        val bad = track("Something Else Entirely", "Nobody", id = "bad")
        val ranked = MatchRules.rank(source("Song", "Artist"), listOf(bad, good))
        assertEquals("good", ranked.first().track.id)
    }

    @Test fun anUnrelatedTitleScoresZero() {
        assertEquals(0.0, MatchRules.score(source("Song", "Artist"), track("Completely Different", "X")), 0.0001)
    }

    @Test fun aMediumScoreIsLeftForReview() {
        val row = MatchRules.resolve(source("Song Name", "Artist One"), listOf(track("Song Name Extended Mix", "Band Two")))
        assertNotNull(row.match)
        assertEquals(RowState.UNCERTAIN, row.state)
        assertTrue(row.confidence != Confidence.HIGH)
    }

    @Test fun nothingFoundStaysMissing() {
        val row = MatchRules.resolve(source("Song", "Artist"), emptyList())
        assertEquals(RowState.MISSING, row.state)
        assertNull(row.match)
    }

    @Test fun anUnknownDurationNeverBlocksAMatch() {
        val row = MatchRules.resolve(source("Song", "Artist"), listOf(track("Song", "Artist", ms = 900_000)))
        assertEquals(Confidence.HIGH, row.confidence)
    }

    @Test fun durationTextIsReadInEveryFormATableUses() {
        assertEquals(225_000L, TrackText.durationMs("3:45"))
        assertEquals(3_723_000L, TrackText.durationMs("1:02:03"))
        assertEquals(225_000L, TrackText.durationMs("225"))
        assertEquals(225_000L, TrackText.durationMs("225000"))
        assertEquals(1_234_000L, TrackText.durationMs("1,234"))
        assertEquals(0L, TrackText.durationMs(""))
        assertEquals(0L, TrackText.durationMs("soon"))
    }
}
