package com.music.spotui.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsRecordingMatchTest {
    @Test fun exactAlternateRecordingMatchesAcrossPunctuation() {
        assertTrue(LyricsRecordingMatch.sameTimedVariant("Blue Room - Live at Koko", "Blue Room (Live at Koko)"))
        assertEquals("Blue Room", LyricsRecordingMatch.withoutVariant("Blue Room — Live at Koko"))
        assertEquals("Living Room", LyricsRecordingMatch.withoutVariant("Living Room"))
    }

    @Test fun rejectsEvidenceOfDifferentTimingsNotRemasterOrMissingMetadata() {
        assertFalse(LyricsRecordingMatch.sameTimedVariant("Blue Room", "Blue Room (Radio Edit)"))
        assertFalse(LyricsRecordingMatch.sameTimedVariant("Blue Room (Live at Koko)", "Blue Room (Live at Glastonbury)"))
        assertFalse(LyricsRecordingMatch.sameTimedVariant("Blue Room (Sped Up)", "Blue Room (Slowed Down)"))
        assertTrue(LyricsRecordingMatch.sameTimedVariant("Blue Room", "Blue Room - 2011 Remaster"))
        assertTrue(LyricsRecordingMatch.sameTimedVariant("Blue Room (Live at Koko)", "Blue Room (Live)"))
        assertTrue(LyricsRecordingMatch.sameTimedVariant("Blue Room", ""))
    }

    @Test fun localRecordingsWithTheSameDisplayTitleDoNotShareCachedTimings() {
        val original = LyricsRecordingMatch.localCacheKey("Blue Room", "A and B", "Studio", 181_100L)
        assertNotEquals(original, LyricsRecordingMatch.localCacheKey("Blue Room", "A and B", "Live", 181_100L))
        assertNotEquals(original, LyricsRecordingMatch.localCacheKey("Blue Room", "A and B", "Studio", 180_000L))
        assertNotEquals(original, LyricsRecordingMatch.localCacheKey("Blue Room", "A and B", "", 0L))
        assertEquals(original, LyricsRecordingMatch.localCacheKey(" blue room ", "A AND B", "Studio", 181_100L))
    }

    @Test fun distinguishesConstantIntroShiftFromProgressiveDriftInEitherDirection() {
        val constant = listOf(400L, 390L, 420L, 460L, 395L, 410L)
        val drift = listOf(-900L, -700L, -420L, 500L, 1_200L, 1_380L)
        assertFalse(LyricsRecordingMatch.hasTimingDrift(constant, 1_500L))
        assertTrue(LyricsRecordingMatch.hasTimingDrift(drift, 1_500L))
        assertTrue(LyricsRecordingMatch.hasTimingDrift(drift.map(Long::unaryMinus), 1_500L))
        assertFalse(LyricsRecordingMatch.hasTimingDrift(drift.take(4), 1_500L))
    }

    @Test fun legacySearchCacheIsRecheckedWithoutExpiringSpotifyOrNewEntries() {
        assertTrue(LyricsRecordingMatch.needsTimingRecheck("Apple Music · LyricsPlus", 0))
        assertTrue(LyricsRecordingMatch.needsTimingRecheck("LRCLIB", 0))
        assertFalse(LyricsRecordingMatch.needsTimingRecheck("Musixmatch", 0))
        assertFalse(LyricsRecordingMatch.needsTimingRecheck("Spotify", 0))
        assertFalse(LyricsRecordingMatch.needsTimingRecheck("LRCLIB", LyricsRecordingMatch.CURRENT_POLICY))
    }
}
