/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti.engine

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/** A pause asked here silences the player at once, before Spotify's answer; a resume brings it back. */
class PauseAheadTest {
    @Test
    fun a_pause_stops_the_sound_before_spotify_answers() = runTest {
        val rig = Rig(backgroundScope)
        rig.start()
        rig.engine.handleDealerFrame(rig.replaceState(2, paused = false, seekTo = 0))
        rig.engine.handlePlayerEvent(PlayerEvent.Playing(0))
        rig.player.calls.clear()
        rig.engine.pause()
        assertEquals("pause", rig.player.calls.first())
        rig.engine.handlePlayerEvent(PlayerEvent.Paused(1_000))
        // Spotify's answer: no second pause asked of the player.
        rig.engine.handleDealerFrame(rig.replaceState(2, paused = true))
        assertEquals(1, rig.player.calls.count { it == "pause" })
    }

    @Test
    fun a_pause_spotify_never_confirmed_is_undone_by_resume() = runTest {
        val rig = Rig(backgroundScope)
        rig.start()
        rig.engine.handleDealerFrame(rig.replaceState(2, paused = false, seekTo = 0))
        rig.engine.handlePlayerEvent(PlayerEvent.Playing(0))
        rig.player.calls.clear()
        rig.engine.pause()
        rig.engine.handlePlayerEvent(PlayerEvent.Paused(1_000))
        rig.engine.resume()
        assertTrue("resume" in rig.player.calls)
    }
}
