/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartyQueueTest {
    private fun track(id: String, guest: String = "Sam") =
        PartyTrack(uri = "spotify:track:$id", title = "Song $id", artist = "Artist", cover = "https://img/$id", guestName = guest)

    private fun row(id: String, guest: String? = null) =
        PartyQueueRow(uri = "spotify:track:$id", title = "Song $id", artist = "Artist", cover = "https://img/$id", guestName = guest)

    @Test fun aSongIsAddedOnce() {
        val queue = PartyQueue()
        assertEquals(PartyAddResult.ADDED, queue.add(track("a")))
        assertEquals(PartyAddResult.DUPLICATE, queue.add(track("a")))
        assertEquals(1, queue.size())
    }

    @Test fun aFullQueueRefusesMore() {
        val queue = PartyQueue(capacity = 2)
        assertEquals(PartyAddResult.ADDED, queue.add(track("a")))
        assertEquals(PartyAddResult.ADDED, queue.add(track("b")))
        assertEquals(PartyAddResult.FULL, queue.add(track("c")))
    }

    @Test fun theEnginesOrderIsKeptAndMarked() {
        val queue = PartyQueue()
        queue.add(track("b", guest = "Ana"))
        val merged = queue.merge(listOf(row("a"), row("b"), row("c")))
        assertEquals(listOf("a", "b", "c"), merged.map { it.uri.substringAfterLast(':') })
        assertEquals("Ana", merged[1].guestName)
        assertNull(merged[0].guestName)
    }

    @Test fun aSongIsListedOnceWhateverArrivesFirst() {
        val queue = PartyQueue()
        queue.add(track("b"))
        val merged = queue.merge(listOf(row("a"), row("b"), row("a")))
        assertEquals(2, merged.size)
        assertEquals(listOf("a", "b"), merged.map { it.uri.substringAfterLast(':') })
    }

    @Test fun aRowThePlayerHasNotShownYetIsStillListed() {
        val queue = PartyQueue()
        queue.add(track("x", guest = "Ana"))
        queue.add(track("y", guest = "Ben"))
        val merged = queue.merge(listOf(row("a")))
        assertEquals(listOf("a", "x", "y"), merged.map { it.uri.substringAfterLast(':') })
        assertEquals("Ana", merged[1].guestName)
        assertEquals("Ben", merged[2].guestName)
    }

    @Test fun aRemovedSongLeavesTheQueue() {
        val queue = PartyQueue()
        queue.add(track("a"))
        queue.add(track("b"))
        assertEquals("spotify:track:a", queue.remove("spotify:track:a")?.uri)
        assertFalse(queue.contains("spotify:track:a"))
        assertNull(queue.remove("spotify:track:a"))
        assertEquals(1, queue.size())
    }

    @Test fun aMoveReordersTheQueue() {
        val queue = PartyQueue()
        listOf("a", "b", "c").forEach { queue.add(track(it)) }
        assertTrue(queue.move(0, 2))
        assertEquals(listOf("spotify:track:b", "spotify:track:c", "spotify:track:a"), queue.snapshot().map { it.uri })
        assertFalse(queue.move(0, 9))
        assertFalse(queue.move(1, 1))
    }

    @Test fun clearingEmptiesTheQueue() {
        val queue = PartyQueue()
        queue.add(track("a"))
        queue.clear()
        assertEquals(0, queue.size())
        assertEquals(emptyList<PartyTrack>(), queue.snapshot())
    }
}
