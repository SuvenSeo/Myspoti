/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportControllerTest {

    private val catalog = listOf(
        CatalogTrack("t1", "Get Lucky", "Daft Punk", "Random Access Memories", 369_000),
        CatalogTrack("t2", "Africa", "Toto", "Toto IV", 295_000),
    )

    private val search = CatalogSearch { query, _ ->
        catalog.filter { query.contains(it.title, ignoreCase = true) || query.contains(it.artist, ignoreCase = true) }
    }

    private fun controller() = ImportController(PlaylistResolver(search, parallel = 2), search)

    @Test fun loadReadsParsesAndDropsDuplicates() {
        val c = controller()
        c.load("list.txt", "Daft Punk - Get Lucky\nDaft Punk - Get Lucky\nToto - Africa\n")
        assertEquals(2, c.state.value.rows.size)
        assertEquals(1, c.state.value.duplicates)
    }

    @Test fun resolveAcceptsTheSureMatchesAndLeavesTheRest() = runBlocking {
        val c = controller()
        c.load("list.txt", "Daft Punk - Get Lucky\nNobody - Nothing At All\n")
        c.resolve()
        val rows = c.state.value.rows
        assertEquals(RowState.ACCEPTED, rows[0].state)
        assertEquals("t1", rows[0].match?.id)
        assertNull(rows[1].match)
        assertEquals(RowState.MISSING, rows[1].state)
        assertTrue(!c.state.value.resolving)
    }

    @Test fun droppingAndRestoringARow() = runBlocking {
        val c = controller()
        c.load("list.txt", "Daft Punk - Get Lucky\n")
        c.resolve()
        c.drop(0)
        assertEquals(RowState.DROPPED, c.state.value.rows[0].state)
        assertTrue(c.selected().isEmpty())
        c.restore(0)
        assertEquals(RowState.ACCEPTED, c.state.value.rows[0].state)
        assertEquals(1, c.selected().size)
    }

    @Test fun bulkActionsAcceptSureMatchesAndDropUnmatched() = runBlocking {
        val c = controller()
        c.load("list.txt", "Daft Punk - Get Lucky\nNobody - Nothing\nToto - Africa\n")
        c.resolve()
        c.dropUnmatched()
        c.acceptAllHigh()
        assertEquals(RowState.ACCEPTED, c.state.value.rows[0].state)
        assertEquals(RowState.DROPPED, c.state.value.rows[1].state)
        assertEquals(2, c.selected().size)
        assertEquals(2, c.state.value.acceptedCount)
    }

    @Test fun replacingARowWithAnotherAnswer() {
        val c = controller()
        c.load("list.txt", "Nobody - Nothing\n")
        c.replace(0, CatalogTrack("t2", "Africa", "Toto", "Toto IV", 295_000))
        assertEquals("t2", c.state.value.rows[0].match?.id)
        assertEquals(RowState.ACCEPTED, c.state.value.rows[0].state)
        assertEquals(1, c.selected().size)
    }

    @Test fun selectedKeepsFileOrderAndDropsRepeatedSongs() {
        val c = controller()
        c.load("list.txt", "Daft Punk - Get Lucky\nToto - Africa\n")
        c.replace(0, catalog[1])
        c.replace(1, catalog[1])
        assertEquals(listOf("t2"), c.selected().map { it.id })
    }

    @Test fun anEmptyFileIsReported() {
        val c = controller()
        c.load("empty.txt", "")
        assertEquals(ImportController.EMPTY_FILE, c.state.value.error)
    }

    @Test fun aFailedSearchIsNotAConfirmedAbsence() = runBlocking {
        val failing = CatalogSearch { _, _ -> throw IllegalStateException("offline") }
        val c = ImportController(PlaylistResolver(failing, parallel = 1), failing)
        c.load("list.txt", "Daft Punk - Get Lucky\n")
        c.resolve()
        assertTrue(c.state.value.rows[0].failed)
        c.dropUnmatched()
        assertEquals(RowState.MISSING, c.state.value.rows[0].state)
    }
}
