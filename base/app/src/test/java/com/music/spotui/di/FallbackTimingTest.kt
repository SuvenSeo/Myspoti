package com.music.spotui.di

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FallbackTimingTest {
    @Test fun waitingForPlayerReadinessIsNotAPlaybackFailure() {
        val timing = FallbackTiming()
        assertFalse(timing.dispatched)
        assertFalse(timing.expired(12_000, 10_000))
        timing.onDispatch(12_000)
        assertTrue(timing.dispatched)
        assertFalse(timing.expired(21_999, 10_000))
        assertTrue(timing.expired(22_000, 10_000))
    }

    @Test fun transportResendDoesNotExtendTheWatchdog() {
        val timing = FallbackTiming()
        timing.onDispatch(12_000)
        timing.onDispatch(18_000)
        assertTrue(timing.expired(22_000, 10_000))
    }
}
