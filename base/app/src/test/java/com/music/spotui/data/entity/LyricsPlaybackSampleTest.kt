package com.music.spotui.data.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsPlaybackSampleTest {
    private val sample = LyricsPlaybackSample("spotify:track:test", 3_800L, 1_000L, 1.25, 4_500L)

    @Test fun followsFreshCorrectionAtActualSpeed() {
        assertEquals(3_800L, sample.positionFor(sample.uri, 1_000L, 600L))
        assertEquals(4_175L, sample.positionFor(sample.uri, 1_300L, 600L))
        assertEquals(4_500L, sample.positionFor(sample.uri, 9_000L, 600L))
    }

    @Test fun authoritativeSamplesCanCorrectBackwardAndForwardAtOneXOrRate() {
        val before = sample.copy(positionMs = 1_000L, elapsedMs = 1_000L, speed = 1.0)
        val backward = before.copy(positionMs = 900L, elapsedMs = 1_100L)
        val forward = backward.copy(positionMs = 1_600L, elapsedMs = 1_200L, speed = 0.75)
        assertEquals(1_100L, before.positionFor(sample.uri, 1_100L, 600L))
        assertEquals(900L, backward.positionFor(sample.uri, 1_100L, 600L))
        assertEquals(1_600L, forward.positionFor(sample.uri, 1_200L, 600L))
        assertEquals(1_900L, forward.positionFor(sample.uri, 1_600L, 600L))
    }

    @Test fun oldSampleDoesNotOverrideTrackChangeOrNewTransportAnchor() {
        assertNull(sample.positionFor("spotify:track:other", 1_100L, 900L))
        assertNull(sample.positionFor(sample.uri, 1_100L, 1_001L))
        assertNull(sample.positionFor(sample.uri, 999L, 900L))
    }
}
