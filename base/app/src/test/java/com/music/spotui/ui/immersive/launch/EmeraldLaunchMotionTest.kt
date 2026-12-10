package com.music.spotui.ui.immersive.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmeraldLaunchMotionTest {
    @Test fun alreadyVisibleHomeDoesNotInterruptTheStroke() {
        val motion = EmeraldLaunchMotion()
        assertFalse(motion.frame(0).finished)
        val midway = motion.frame(370)
        assertTrue(midway.stroke in 0.01f..0.99f)
        assertEquals(1f, midway.zoom, 0f)
        assertEquals(1f, midway.surface, 0f)
        val complete = motion.frame(735)
        assertEquals(1f, complete.stroke, 0f)
        assertEquals(1f, complete.zoom, 0f)
        assertEquals(1f, complete.ink, 0f)
        assertEquals(1f, motion.frame(779).surface, 0f)
    }

    @Test fun zoomOnlyStartsAfterTheCompleteMarkAndFinishesWithoutHomeReadiness() {
        val motion = EmeraldLaunchMotion()
        motion.frame(735)
        val zoom = motion.frame(970)
        val almostDone = motion.frame(1185)
        assertEquals(1f, zoom.stroke, 0f)
        assertTrue(zoom.zoom > 1f)
        assertTrue(almostDone.zoom > zoom.zoom)
        assertTrue(almostDone.surface < zoom.surface)
        assertTrue(almostDone.ink < zoom.ink)
        assertEquals(EmeraldFrame.Finished, motion.frame(1270))
        assertEquals(EmeraldFrame.Finished, motion.frame(1271))
    }

    @Test fun aLateFrameStillShowsTheCompleteMarkBeforeZooming() {
        val motion = EmeraldLaunchMotion()
        motion.frame(290)
        val complete = motion.frame(980)
        assertEquals(1f, complete.stroke, 0f)
        assertEquals(1f, complete.zoom, 0f)
        assertEquals(1f, complete.surface, 0f)
        assertTrue(motion.frame(1190).zoom > 1f)
        assertEquals(EmeraldFrame.Finished, motion.frame(1515))
    }
}
