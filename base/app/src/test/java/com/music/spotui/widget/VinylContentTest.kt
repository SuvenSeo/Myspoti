package com.music.spotui.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VinylContentTest {

    @Test fun theTrackOnScreenIsWhatTheWidgetShows() {
        val c = VinylContent.of("  Nightcall ", "Kavinsky", "spotify:image:abc", playing = true)
        assertEquals("Nightcall", c.title)
        assertEquals("Kavinsky", c.artist)
        assertEquals("spotify:image:abc", c.coverUrl)
        assertTrue(c.hasCover)
    }

    @Test fun theRecordTurnsOnlyWhileASongPlays() {
        assertTrue(VinylContent.of("Song", "Artist", null, playing = true).spinning)
        assertFalse(VinylContent.of("Song", "Artist", null, playing = false).spinning)
    }

    @Test fun nothingPlayingLeavesTheRecordStill() {
        assertFalse(VinylContent.of("", "", null, playing = true).spinning)
    }

    @Test fun removeAnimationsLeavesTheRecordStill() {
        assertFalse(VinylContent.of("Song", "Artist", null, playing = true, animations = false).spinning)
    }

    @Test fun aBlankCoverIsNoCover() {
        val c = VinylContent.of("Song", "Artist", "  ", playing = true)
        assertNull(c.coverUrl)
        assertFalse(c.hasCover)
    }
}
