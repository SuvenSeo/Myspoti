/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import kotlin.math.abs

/**
 * How a source row is scored against a Spotify search answer, and which answer wins.
 *
 * The title weighs most, the artist next, an album the file also names is a small bonus. Lengths
 * are the cross-check: Spotify's own track list often carries a different take (live, remix,
 * extended) under the same names, and the file's length is the only thing that tells them apart.
 * A candidate more than a minute off is not a match at all; under that, the closest length wins
 * and the score pays for the difference.
 */
object MatchRules {

    const val HIGH = 0.86
    const val MEDIUM = 0.60

    /** Rows whose best score is below this are "not found", not "uncertain". */
    const val FLOOR = 0.42

    /** Alternatives offered beside the chosen answer. */
    const val MAX_ALTERNATIVES = 3
    private const val MAX_RANKED = MAX_ALTERNATIVES + 1

    private const val CLOSE_MS = 4_000L
    private const val NEAR_MS = 12_000L
    private const val LOOSE_MS = 30_000L
    private const val WRONG_MS = 60_000L

    fun score(source: SourceTrack, candidate: CatalogTrack): Double {
        val title = TrackText.similarity(source.title, candidate.title)
        if (title < 0.55) return 0.0
        val artist = if (source.artist.isBlank() || candidate.artist.isBlank()) 0.55
        else TrackText.similarity(source.artist, candidate.artist)
        var score = title * 0.68 + artist * 0.32
        if (source.album.isNotBlank() && candidate.album.isNotBlank() &&
            TrackText.similarity(source.album, candidate.album) >= 0.9
        ) score += 0.04
        if (source.durationMs > 0 && candidate.durationMs > 0) {
            val diff = abs(source.durationMs - candidate.durationMs)
            score -= when {
                diff <= CLOSE_MS -> 0.0
                diff <= NEAR_MS -> 0.05
                diff <= LOOSE_MS -> 0.14
                diff <= WRONG_MS -> 0.30
                else -> return 0.0
            }
        }
        return score.coerceIn(0.0, 1.0)
    }

    fun confidence(score: Double): Confidence = when {
        score >= HIGH -> Confidence.HIGH
        score >= MEDIUM -> Confidence.MEDIUM
        else -> Confidence.LOW
    }

    /** Every candidate scored, best first, at most [MAX_RANKED] kept (the choice and its alternatives). */
    fun rank(source: SourceTrack, candidates: List<CatalogTrack>): List<ScoredCandidate> =
        candidates.asSequence()
            .distinctBy { it.id }
            .map { ScoredCandidate(it, score(source, it)) }
            .filter { it.score > 0.0 }
            .sortedWith(
                compareByDescending<ScoredCandidate> { it.score }
                    .thenBy { durationGap(source, it.track) },
            )
            .take(MAX_RANKED)
            .toList()

    /**
     * The best candidate: the highest score, and when two are within a whisker the one whose
     * length is closer to the file's (the studio take over the extended one).
     */
    fun best(source: SourceTrack, candidates: List<CatalogTrack>): ScoredCandidate? {
        val ranked = rank(source, candidates)
        val top = ranked.firstOrNull() ?: return null
        if (top.score < FLOOR) return null
        if (source.durationMs <= 0) return top
        val rival = ranked.drop(1).firstOrNull { top.score - it.score <= 0.05 && it.score >= FLOOR } ?: return top
        return if (durationGap(source, rival.track) < durationGap(source, top.track)) rival else top
    }

    private fun durationGap(source: SourceTrack, track: CatalogTrack): Long =
        if (source.durationMs <= 0 || track.durationMs <= 0) Long.MAX_VALUE / 2
        else abs(source.durationMs - track.durationMs)

    /** A row with its match (or not) and alternatives, its state ready for the review. */
    fun resolve(source: SourceTrack, candidates: List<CatalogTrack>): ResolvedRow {
        val ranked = rank(source, candidates)
        val choice = best(source, candidates)
            ?: return ResolvedRow(source, alternatives = ranked, state = RowState.MISSING)
        val confidence = confidence(choice.score)
        return ResolvedRow(
            source = source,
            match = choice.track,
            score = choice.score,
            confidence = confidence,
            alternatives = ranked.filter { it.track.id != choice.track.id }.take(MAX_ALTERNATIVES),
            state = if (confidence == Confidence.HIGH) RowState.ACCEPTED else RowState.UNCERTAIN,
        )
    }
}
