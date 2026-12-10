package com.music.spotui.extensions

import app.myspoti.extensions.Outcome
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceFailureTest {
    @Test fun typedFailuresDoNotBecomeNoMatch() {
        assertEquals(SourceFailure.TIMEOUT, SourceFailure.from(Outcome.Network("Timeout: budget elapsed")))
        assertEquals(SourceFailure.TEMPORARY, SourceFailure.from(Outcome.Network("Unverified: no result")))
        assertEquals(SourceFailure.COOLDOWN, SourceFailure.from(Outcome.RateLimited()))
        assertEquals(SourceFailure.INACTIVE, SourceFailure.from(Outcome.Skipped("inactive: not ready")))
        assertEquals(SourceFailure.NO_FLAC, SourceFailure.from(Outcome.QualityUnavailable(listOf("AAC"))))
        assertEquals(SourceFailure.NO_MATCH, SourceFailure.from(Outcome.NotFound))
    }

    @Test fun transientSourceFailureKeepsTrackEligibleForFutureLookup() {
        assertEquals(SourceFailure.TIMEOUT, SourceFailure.aggregate(listOf(SourceFailure.NO_MATCH, SourceFailure.TIMEOUT)))
        assertEquals(SourceFailure.NO_FLAC, SourceFailure.aggregate(listOf(SourceFailure.NO_MATCH, SourceFailure.NO_FLAC)))
        assertEquals(SourceFailure.NO_MATCH, SourceFailure.aggregate(listOf(SourceFailure.NO_MATCH, SourceFailure.NO_MATCH)))
        assertEquals(SourceFailure.INACTIVE, SourceFailure.aggregate(emptyList()))
    }
}
