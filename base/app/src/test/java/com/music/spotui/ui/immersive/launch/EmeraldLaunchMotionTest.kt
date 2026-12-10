package com.music.spotui.ui.immersive.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmeraldLaunchMotionTest {
    @Test fun aFastHomeDoesNotWait() {
        val motion = EmeraldLaunchMotion()
        assertFalse(motion.frame(0, false).finished)
        assertTrue(motion.frame(100, true).finished)
        assertTrue(motion.frame(120, false).finished)
    }

    @Test fun handoffCompletesTheStrokeAndEnlargesTheMarkWhileRevealingHome() {
        val motion = EmeraldLaunchMotion()
        val first = motion.frame(370, false)
        val start = motion.frame(370, true)
        val zoom = motion.frame(560, true)
        val almostDone = motion.frame(775, true)
        assertEquals(first.stroke, start.stroke, 0f)
        assertEquals(1f, start.zoom, 0f)
        assertEquals(1f, zoom.stroke, 0.0001f)
        assertTrue(zoom.zoom > start.zoom)
        assertTrue(almostDone.zoom > zoom.zoom)
        assertTrue(almostDone.surface < zoom.surface)
        assertTrue(almostDone.ink < zoom.ink)
        assertEquals(EmeraldFrame.Finished, motion.frame(860, true))
    }

    @Test fun anOfflineHomeCannotKeepTheIntroOnScreen() {
        val motion = EmeraldLaunchMotion()
        assertEquals(1f, motion.frame(780, false).surface, 0f)
        assertEquals(EmeraldFrame.Finished, motion.frame(1270, false))
    }
}
