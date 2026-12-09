package com.music.spotui.ui.screens

import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.index.IndexKind
import com.music.spotui.data.index.IndexedItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** "Year" and "Plays": the two orders the library index answers for. */
class TrackSortIndexTest {
    private fun song(title: String) =
        SongsModel(id = title.hashCode(), title = title, album = "", singer = "", coverUri = "", url = "",
            spotifyTrackId = title)

    private fun item(title: String, year: Int = 0, plays: Int = 0) =
        IndexedItem("spotify:track:$title", IndexKind.TRACK, name = title, year = year, playCount = plays)

    private val a = song("a")
    private val b = song("b")
    private val c = song("c")
    private val index = mapOf(
        "spotify:track:a" to item("a", year = 2024, plays = 2),
        "spotify:track:b" to item("b", year = 1999, plays = 9),
        // c is not indexed at all: its values are unknown.
    )

    @Test fun yearSortsByTheIndexedYear() {
        // 0 is "year unknown": it sorts first ascending, so the reversed order puts it last.
        assertEquals(listOf("c", "b", "a"), TrackSort.YEAR.natural(listOf(a, b, c), index).map { it.title })
    }

    @Test fun playsSortsByTheCountedPlays() {
        assertEquals(listOf("c", "a", "b"), TrackSort.PLAYS.natural(listOf(a, b, c), index).map { it.title })
    }

    @Test fun reversingTheYearOrderPutsTheNewestFirst() {
        assertEquals(listOf("a", "b", "c"), TrackOrder(TrackSort.YEAR, reversed = true).apply(listOf(a, b, c), index).map { it.title })
    }

    @Test fun reversingThePlaysOrderPutsTheMostPlayedFirst() {
        assertEquals(listOf("b", "a", "c"), TrackOrder(TrackSort.PLAYS, reversed = true).apply(listOf(a, b, c), index).map { it.title })
    }

    @Test fun largeTextOrdersMatchDirectLocaleComparisonIncludingStableTies() {
        val tracks = (0..300).map {
            val names = listOf("Łódź", "alpha", "Écho", "echo", "alpha")
            song(names[it % names.size]).copy(rowUid = "row-$it", singer = names[(it / 4) % names.size],
                album = names[(it / 7) % names.size])
        }.shuffled(kotlin.random.Random(69))
        val text = java.text.Collator.getInstance().apply { strength = java.text.Collator.PRIMARY }
        val sorts = mapOf(
            TrackSort.TITLE to Comparator<SongsModel> { a, b -> text.compare(a.title, b.title) },
            TrackSort.ARTIST to Comparator<SongsModel> { a, b ->
                text.compare(a.singer, b.singer).takeIf { it != 0 } ?: text.compare(a.album, b.album)
            },
            TrackSort.ALBUM to Comparator<SongsModel> { a, b ->
                text.compare(a.album, b.album).takeIf { it != 0 } ?: text.compare(a.title, b.title)
            },
        )
        sorts.forEach { (mode, comparator) ->
            assertEquals(mode.name, tracks.sortedWith(comparator).map { it.rowUid }, mode.natural(tracks).map { it.rowUid })
        }
    }

    @Test fun indexedOrderReadsEachRowOnlyOnce() {
        var reads = 0
        val counted = object : Map<String, IndexedItem> by index {
            override fun get(key: String): IndexedItem? {
                reads++
                return index[key]
            }
        }
        val tracks = List(1000) { listOf(a, b, c)[it % 3] }
        TrackSort.YEAR.natural(tracks, counted)
        assertEquals(tracks.size, reads)
    }

    @Test fun anEmptyIndexLeavesTheAlphabeticalOrderOfTheTies() {
        assertEquals(listOf("a", "b", "c"), TrackSort.PLAYS.natural(listOf(c, b, a), emptyMap()).map { it.title })
    }
}
