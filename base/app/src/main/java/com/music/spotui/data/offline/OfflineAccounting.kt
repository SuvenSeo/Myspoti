package com.music.spotui.data.offline

import android.content.Context
import com.music.spotui.data.preferences.DownloadQuality
import com.music.spotui.di.Graph

/** A size on the phone, and whether it was measured on the files or estimated from the song's length. */
data class OfflineSize(val bytes: Long, val estimated: Boolean)

/**
 * What downloads take: what one costs before it starts, what a downloaded list takes, and the
 * budget the whole library has. The same rates size the room a download is checked against
 * ([DownloadSpace]), so the line before a download and the room it needs never disagree.
 */
object OfflineAccounting {
    /** Bytes per second of audio a download takes: a CD FLAC is ~1000 kbit/s, a hi-res one ~2300. */
    private const val BYTES_PER_SECOND_CD = 125_000L
    private const val BYTES_PER_SECOND_HI_RES = 290_000L

    /** A cover and its share of the index, per song. */
    const val PER_SONG_OVERHEAD = 1L * 1024 * 1024

    /** The length counted for a song Spotify gave none for: four minutes, the usual one. */
    const val ASSUMED_DURATION_MS = 240_000L

    /**
     * What downloading [durationMs] of audio in [quality] takes. "Smallest" fetches a FLAC that is
     * then encoded down, so both count.
     */
    fun cost(durationMs: Long, quality: DownloadQuality): Long {
        val seconds = (if (durationMs > 0) durationMs else ASSUMED_DURATION_MS) / 1000
        val fetched = seconds * when (quality) {
            DownloadQuality.HI_RES -> BYTES_PER_SECOND_HI_RES
            else -> BYTES_PER_SECOND_CD
        }
        val kept = if (quality == DownloadQuality.SMALL) seconds * (AacTranscoder.BITRATE / 8) else 0L
        return fetched + kept + PER_SONG_OVERHEAD
    }

    /**
     * [cost], unless the source said what it sends ([reportedBytes]): then that size is shown as
     * measured rather than estimated. A report under a kilobyte is no size at all.
     */
    fun cost(durationMs: Long, quality: DownloadQuality, reportedBytes: Long?): OfflineSize =
        if (reportedBytes != null && reportedBytes >= 1024) OfflineSize(reportedBytes + PER_SONG_OVERHEAD, estimated = false)
        else OfflineSize(cost(durationMs, quality), estimated = true)

    /** What [tracks] take, as the index recorded their sizes. */
    fun size(tracks: Collection<OfflineTrack>): Long = tracks.sumOf { it.bytes }

    /** How full the library is of its [budgetBytes]: 0..1, 0 when there is no budget (no limit). */
    fun ringFraction(usedBytes: Long, budgetBytes: Long): Float =
        if (budgetBytes <= 0) 0f else (usedBytes.toDouble() / budgetBytes).coerceIn(0.0, 1.0).toFloat()

    // ── The budget ──

    private const val PREFS = "offline_budget"
    private const val KEY_MB = "budget_mb"

    /** The library sizes offered, in MB; 0 is "no limit". */
    val BUDGET_CHOICES_MB = listOf(1024, 2048, 5120, 10240, 0)

    /** No budget below this, whatever the choice and the library: the ring has to mean something. */
    const val HARD_FLOOR_MB = 512

    /** The budget as chosen, in MB (0: no limit). */
    fun budgetMb(context: Context = Graph.app): Int =
        context.getSharedPreferences(PREFS, 0).getInt(KEY_MB, BUDGET_CHOICES_MB[1])

    /**
     * Saves a new budget. Never below [HARD_FLOOR_MB], and never below what is already on the
     * phone: a budget the library already passed would leave nothing to prune but the songs.
     */
    fun setBudgetMb(mb: Int, usedBytes: Long = OfflineStore.totalBytes(), context: Context = Graph.app) {
        context.getSharedPreferences(PREFS, 0).edit().putInt(KEY_MB, settle(mb, usedBytes)).apply()
    }

    /** [mb] as it is saved: 0 for no limit, else at least the hard floor and the size already used. */
    fun settle(mb: Int, usedBytes: Long): Int {
        if (mb <= 0) return 0
        val floor = maxOf(HARD_FLOOR_MB.toLong(), (usedBytes + 1024L * 1024 - 1) / (1024L * 1024))
        return maxOf(mb.toLong(), floor).toInt()
    }

    /** The budget in bytes, 0 for no limit. */
    fun budgetBytes(context: Context = Graph.app): Long = budgetMb(context) * 1024L * 1024
}
