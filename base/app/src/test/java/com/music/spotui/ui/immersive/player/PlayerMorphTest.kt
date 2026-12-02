/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.ui.immersive.player

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The numbers of the capsule-to-player morph: the player starts exactly on the capsule's artwork
 * and ends exactly on the window, and never leaves the corner it comes out of in between.
 */
class PlayerMorphTest {
    private val window = 1176f
    private val art = Rect(28f * 3f, 692f * 3f, 68f * 3f, 732f * 3f)

    private fun morph(p: Float) = playerMorph(p, art, window)

    @Test fun atTheStartItIsTheCapsulesArtwork() {
        val m = morph(0f)
        // Its corner on the thumbnail's, and its width the thumbnail's: the artwork it comes out of.
        assertEquals(art.left, m.x, 0.01f)
        assertEquals(art.top, m.y, 0.01f)
        assertEquals(art.width, window * m.scale, 0.01f)
    }

    @Test fun atTheEndItIsTheWholeWindow() {
        val m = morph(1f)
        assertEquals(1f, m.scale, 0.0001f)
        assertEquals(0f, m.x, 0.0001f)
        assertEquals(0f, m.y, 0.0001f)
    }

    @Test fun itGrowsAllTheWayAndKeepsItsCorner() {
        var last = -1f
        for (step in 0..20) {
            val p = step / 20f
            val m = morph(p)
            assertTrue("scale must not go back at $p", m.scale > last)
            last = m.scale
            // The corner travels from the artwork's to the window's origin, and no further.
            assertTrue(m.x in 0f..art.left)
            assertTrue(m.y in 0f..art.top)
        }
    }

    @Test fun withNoCapsuleItComesUpFromTheFoot() {
        val empty = artRect(window, 2490f, Rect.Zero)
        assertEquals(window / 2f, empty.center.x, 0.5f)
        assertTrue("starts at the foot of the window", empty.bottom <= 2490f)
        assertTrue("and is smaller than it", empty.width < window)
        // A capsule's own artwork is used as it is.
        assertEquals(art, artRect(window, 2490f, art))
    }
}
