/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

/** One row read from a file, before it is looked up on Spotify. */
data class SourceTrack(
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    /** The line or cell set that produced it, shown under the match so the user can judge it. */
    val origin: String = "",
)

/** What one file gave: the rows kept, and what was left out. */
data class ImportResult(
    val tracks: List<SourceTrack>,
    val skipped: Int = 0,
    val duplicates: Int = 0,
    val problems: List<String> = emptyList(),
    val format: String = "",
)

/** A track as Spotify's search answered it. */
data class CatalogTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
)

/** How sure the match is; the review screen groups rows by it. */
enum class Confidence { HIGH, MEDIUM, LOW }

/** Where a row of the review stands. Only [ACCEPTED] rows are written to Spotify. */
enum class RowState { ACCEPTED, UNCERTAIN, MISSING, DROPPED }

data class ScoredCandidate(val track: CatalogTrack, val score: Double)

/** A row after resolution: the choice, up to three alternatives, and its state. */
data class ResolvedRow(
    val source: SourceTrack,
    val match: CatalogTrack? = null,
    val score: Double = 0.0,
    val confidence: Confidence = Confidence.LOW,
    val alternatives: List<ScoredCandidate> = emptyList(),
    val state: RowState = RowState.MISSING,
    /** The row could not be looked up (network, refused search): it was not "not found". */
    val failed: Boolean = false,
) {
    val accepted: Boolean get() = state == RowState.ACCEPTED && match != null
}

/** Everything the import screen draws, in one immutable value. */
data class ImportState(
    val fileName: String = "",
    val format: String = "",
    val rows: List<ResolvedRow> = emptyList(),
    val skipped: Int = 0,
    val duplicates: Int = 0,
    val problems: List<String> = emptyList(),
    val resolving: Boolean = false,
    val resolvedCount: Int = 0,
    val error: String? = null,
) {
    val total: Int get() = rows.size
    val acceptedCount: Int get() = rows.count { it.accepted }
    val uncertainCount: Int get() = rows.count { it.state == RowState.UNCERTAIN }
    val missingCount: Int get() = rows.count { it.state == RowState.MISSING }
}
