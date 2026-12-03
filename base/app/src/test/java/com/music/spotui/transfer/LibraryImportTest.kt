/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryImportTest {

    @Test fun theFormatIsGuessedFromTheFileName() {
        assertEquals(1, LibraryImport.parse("a.csv", "Title,Artist\nSong,A\n").tracks.size)
        assertEquals("JSON", LibraryImport.parse("a.json", """[{"title":"S","artist":"A"}]""").format)
        assertEquals("M3U", LibraryImport.parse("a.m3u8", "#EXTM3U\n#EXTINF:1,A - B\nb.mp3\n").format)
        assertEquals("TXT", LibraryImport.parse("a.txt", "A - B\n").format)
    }

    @Test fun aJsonFileNamedWithoutItsExtensionIsStillJson() {
        assertEquals("JSON", LibraryImport.parse("export", """{"tracks":[{"title":"S","artist":"A"}]}""").format)
    }

    @Test fun repeatedRowsAreCountedAndDropped() {
        val result = LibraryImport.parse("a.txt", "A - B\nA - B\na - b\nC - D\n")
        assertEquals(2, result.tracks.size)
        assertEquals(2, result.duplicates)
    }

    @Test fun fiveHundredRowsAreReadAndResolvedWithoutLosingAny() = runBlocking {
        val text = buildString {
            append("Title,Artist\n")
            for (i in 1..500) append("Song $i,Artist $i\n")
        }
        val parsed = LibraryImport.parse("big.csv", text)
        assertEquals(500, parsed.tracks.size)

        val catalogue = (1..500).map { CatalogTrack("id$it", "Song $it", "Artist $it", "Album", 180_000) }
        // "Artist 7 Song 7" -> the seventh track; no scoring cost in the fake.
        val search = CatalogSearch { query, _ ->
            val n = query.substringAfterLast(' ').toIntOrNull()
            if (n == null) emptyList() else listOfNotNull(catalogue.getOrNull(n - 1))
        }
        val controller = ImportController(PlaylistResolver(search, parallel = 4), search)
        controller.load("big.csv", text)
        controller.resolve()
        assertEquals(500, controller.state.value.rows.count { it.accepted })
        assertEquals(500, controller.selected().size)
        assertTrue(!controller.state.value.resolving)
    }
}
