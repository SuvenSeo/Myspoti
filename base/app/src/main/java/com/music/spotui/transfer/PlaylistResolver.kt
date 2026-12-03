/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Spotify's track search, as the transfer needs it (a plain function, so tests use a fake). */
fun interface CatalogSearch {
    suspend fun search(query: String, limit: Int): List<CatalogTrack>
}

/**
 * Looks every row up, a few at a time, and hands each answer back as it comes: a 500-row file is
 * half a thousand searches, and waiting for all of them before showing anything would read as a
 * frozen screen. Rows are scored by [MatchRules], with one retry on the title alone when the
 * artist's name hides the song from Spotify's search.
 */
class PlaylistResolver(
    private val search: CatalogSearch,
    private val parallel: Int = 3,
) {

    suspend fun resolve(rows: List<SourceTrack>, onEach: (Int, ResolvedRow) -> Unit) {
        coroutineScope {
            val gate = Semaphore(parallel.coerceAtLeast(1))
            val out = Channel<Pair<Int, ResolvedRow>>(Channel.UNLIMITED)
            val jobs = rows.mapIndexed { index, row ->
                launch(Dispatchers.IO) {
                    val resolved = gate.withPermit { resolveOne(row) }
                    out.send(index to resolved)
                }
            }
            launch {
                jobs.joinAll()
                out.close()
            }
            for ((index, row) in out) onEach(index, row)
        }
    }

    private suspend fun resolveOne(source: SourceTrack): ResolvedRow {
        val strict = listOf(source.artist, source.title).filter { it.isNotBlank() }.joinToString(" ")
        val first = searchCatching(strict)
            ?: return ResolvedRow(source, state = RowState.MISSING, failed = true)
        var resolved = MatchRules.resolve(source, first)
        // "Nothing on the page" is often the artist's own spelling ("AC/DC" in a file, "ACDC" there).
        if (resolved.match == null && source.artist.isNotBlank()) {
            val loose = searchCatching(source.title) ?: return resolved
            val second = MatchRules.resolve(source, loose)
            if (second.match != null) resolved = second
        }
        return resolved
    }

    private suspend fun searchCatching(query: String): List<CatalogTrack>? {
        if (query.isBlank()) return emptyList()
        return withContext(Dispatchers.IO) { runCatching { search.search(query, 10) }.getOrNull() }
    }
}
