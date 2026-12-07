/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The page a guest loads: the room's code is in it, and the room's controls are wired to routes. */
class PartyPageTest {
    private val page = PartyPage.html("418204")

    @Test fun theCodeIsFilledIn() {
        assertTrue(page.contains("\"418204\""))
        assertFalse(page.contains("__CODE__"))
    }

    @Test fun theRoomsControlsAreWired() {
        assertTrue(page.contains("/api/vote"))
        assertTrue(page.contains("/api/add"))
        assertTrue(page.contains("/api/skip"))
    }

    @Test fun nothingIsBuiltFromHtml() {
        // Song titles and guest names are written with textContent, never with innerHTML.
        assertFalse(page.contains("innerHTML"))
        assertFalse(page.contains("insertAdjacentHTML"))
    }
}
