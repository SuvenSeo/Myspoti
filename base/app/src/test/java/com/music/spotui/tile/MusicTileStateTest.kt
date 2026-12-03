package com.music.spotui.tile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicTileStateTest {

    @Test fun nothingPlayingOpensTheApp() {
        val s = MusicTileState(playing = false, hasSong = false)
        assertEquals(MusicTileState.Action.OPEN, s.action)
        assertFalse(s.active)
        assertFalse(s.showsPause)
    }

    @Test fun aPausedSongTogglesAndTheTileStaysOff() {
        val s = MusicTileState(playing = false, hasSong = true)
        assertEquals(MusicTileState.Action.TOGGLE, s.action)
        assertFalse(s.active)
        assertFalse(s.showsPause)
    }

    @Test fun aPlayingSongLightsTheTileAndShowsPause() {
        val s = MusicTileState(playing = true, hasSong = true)
        assertTrue(s.active)
        assertTrue(s.showsPause)
        assertEquals(MusicTileState.Action.TOGGLE, s.action)
    }

    @Test fun playingWithNoSongStillOpensTheApp() {
        val s = MusicTileState(playing = true, hasSong = false)
        assertEquals(MusicTileState.Action.OPEN, s.action)
        assertFalse(s.active)
    }
}
