/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The import's state and the user's decisions on it: nothing reaches Spotify until [selected] is
 * written by the caller after the user confirms. The controller is plain Kotlin (the Spotify
 * search is an injected [CatalogSearch]), so the review's rules are unit-tested.
 */
class ImportController(
    private val resolver: PlaylistResolver,
    private val search: CatalogSearch,
) {

    private val mutable = MutableStateFlow(ImportState())
    val state: StateFlow<ImportState> = mutable.asStateFlow()

    /** Bumped by every load: a lookup still running for the previous file must not touch the new one. */
    private var generation = 0

    fun load(fileName: String, text: String) {
        generation++
        val parsed = LibraryImport.parse(fileName, text)
        mutable.value = ImportState(
            fileName = fileName,
            format = parsed.format,
            rows = parsed.tracks.map { ResolvedRow(it) },
            skipped = parsed.skipped,
            duplicates = parsed.duplicates,
            problems = parsed.problems,
            error = if (parsed.tracks.isEmpty()) EMPTY_FILE else null,
        )
    }

    fun fail(message: String) {
        mutable.value = ImportState(error = message)
    }

    /** Reads every row against Spotify; the state grows a row at a time. */
    suspend fun resolve() {
        val sources = mutable.value.rows.map { it.source }
        if (sources.isEmpty() || mutable.value.resolving) return
        val gen = generation
        mutable.update { it.copy(resolving = true, resolvedCount = 0, error = null) }
        try {
            resolver.resolve(sources) { index, row ->
                if (gen != generation) return@resolve
                mutable.update { st ->
                    if (index !in st.rows.indices) st
                    else st.copy(
                        rows = st.rows.toMutableList().also { it[index] = row },
                        resolvedCount = st.resolvedCount + 1,
                    )
                }
            }
        } finally {
            if (gen == generation) mutable.update { it.copy(resolving = false) }
        }
    }

    fun accept(index: Int) = edit(index) { row ->
        if (row.match == null) row else row.copy(state = RowState.ACCEPTED)
    }

    fun drop(index: Int) = edit(index) { it.copy(state = RowState.DROPPED) }

    fun restore(index: Int) = edit(index) { restored(it) }

    /** The user picked one of the alternatives (or a result of their own search): it is their call. */
    fun replace(index: Int, candidate: CatalogTrack) = edit(index) { row ->
        val scored = MatchRules.score(row.source, candidate)
        row.copy(
            match = candidate,
            score = scored,
            confidence = MatchRules.confidence(scored),
            state = RowState.ACCEPTED,
        )
    }

    fun acceptAllHigh() {
        mutable.update { st ->
            st.copy(rows = st.rows.map { row ->
                if (row.state != RowState.DROPPED && row.match != null && row.confidence == Confidence.HIGH) row.copy(state = RowState.ACCEPTED) else row
            })
        }
    }

    /** Everything with no match at all goes; rows whose search failed stay for another try. */
    fun dropUnmatched() {
        mutable.update { st ->
            st.copy(rows = st.rows.map { row ->
                if (row.match == null && !row.failed) row.copy(state = RowState.DROPPED) else row
            })
        }
    }

    fun restoreAllDropped() {
        mutable.update { st ->
            st.copy(rows = st.rows.map { if (it.state == RowState.DROPPED) restored(it) else it })
        }
    }

    private fun restored(row: ResolvedRow): ResolvedRow = when {
        row.match == null -> row.copy(state = RowState.MISSING)
        row.confidence == Confidence.HIGH -> row.copy(state = RowState.ACCEPTED)
        else -> row.copy(state = RowState.UNCERTAIN)
    }

    /** A manual search from the review: the rows to offer instead of the ones found. */
    suspend fun search(query: String): List<CatalogTrack> {
        if (query.isBlank()) return emptyList()
        return runCatching { search.search(query, 10) }.getOrDefault(emptyList())
    }

    /** The rows to write, in file order, without the repeats a match may have made. */
    fun selected(): List<CatalogTrack> {
        val seen = HashSet<String>()
        return mutable.value.rows.mapNotNull { row -> row.match.takeIf { row.accepted } }
            .filter { seen.add(it.id) }
    }

    private fun edit(index: Int, change: (ResolvedRow) -> ResolvedRow) {
        mutable.update { st ->
            val row = st.rows.getOrNull(index) ?: return@update st
            st.copy(rows = st.rows.toMutableList().also { it[index] = change(row) })
        }
    }

    companion object {
        const val EMPTY_FILE = "No track found in this file."
    }
}
