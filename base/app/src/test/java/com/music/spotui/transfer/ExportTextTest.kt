/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportTextTest {

    private val rows = listOf(
        ExportRow("Get Lucky", "Daft Punk", "Random Access Memories", 369_000, "t1", "Mix"),
        ExportRow("Say \"Hello\", Twice", "A; B", "", 0, "t2"),
    )

    @Test fun theCsvIsTheFileTheImportReadsBack() {
        val csv = ExportText.csv(rows)
        val parsed = CsvParser.parse(csv).tracks
        assertEquals(listOf("Get Lucky", "Say \"Hello\", Twice"), parsed.map { it.title })
        assertEquals(listOf("Daft Punk", "A; B"), parsed.map { it.artist })
        assertEquals(369_000L, parsed.first().durationMs)
    }

    @Test fun quotesAndCommasAndSemicolonsAreEscaped() {
        val csv = ExportText.csv(rows)
        assertTrue(csv.contains("\"Say \"\"Hello\"\", Twice\""))
        assertTrue(csv.contains("\"A; B\""))
    }

    @Test fun theJsonIsTheFileTheImportReadsBack() {
        val json = ExportText.json(rows, "Mix", "2026-12-03T00:00:00Z")
        val parsed = JsonParser.parse(json).tracks
        assertEquals(listOf("Get Lucky", "Say \"Hello\", Twice"), parsed.map { it.title })
        assertEquals(369_000L, parsed.first().durationMs)
    }

    @Test fun theJsonCarriesItsSourceAndCount() {
        val json = ExportText.json(rows, "Liked Songs", "2026-12-03T00:00:00Z")
        assertTrue(json.contains("\"source\":\"Liked Songs\""))
        assertTrue(json.contains("\"count\":2"))
    }

    @Test fun anEmptyExportIsAHeaderOnlyCsv() {
        val csv = ExportText.csv(emptyList())
        assertEquals("Title,Artist,Album,Duration,Spotify ID,Collection\r\n", csv)
        assertTrue(CsvParser.parse(csv).tracks.isEmpty())
    }
}
