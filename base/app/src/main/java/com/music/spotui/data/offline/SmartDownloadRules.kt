package com.music.spotui.data.offline

import java.time.Instant
import java.time.ZoneId

/**
 * The smart download rules: which songs the app keeps on the phone by itself, when it may
 * download them, and how much room they may take. Nothing here touches the phone or a file: the
 * decisions are pure functions over a track and its [LibraryIndex] row, so they can be tested and
 * so the same answer is given to the screen's preview and to the downloader.
 */
data class SmartRules(
    /** Every liked song goes on the phone. */
    val liked: Boolean = false,
    /** The [topCount] most played songs of the last 30 days go on the phone. */
    val top: Boolean = false,
    val topCount: Int = 50,
    /** Anything added to the library in the last seven days goes on the phone. */
    val newThisWeek: Boolean = false,
    /** Downloads of the rules wait for an unmetered network. */
    val wifiOnly: Boolean = true,
    /** Downloads of the rules wait for the charger. */
    val chargingOnly: Boolean = false,
    /** Minutes after midnight the window opens and closes; equal means any time (see [SmartDownloadRules.inWindow]). */
    val windowStartMin: Int = 0,
    val windowEndMin: Int = 0,
    /** The most the downloads may take, in GB; 0 is no ceiling (see [SmartDownloadRules.eviction]). */
    val ceilingGb: Int = 0,
) {
    /** At least one rule asks for songs. The gates and the ceiling work with no rule on. */
    val anyRule: Boolean get() = liked || top || newThisWeek

    val ceilingBytes: Long get() = SmartDownloadRules.gb(ceilingGb)
}

/**
 * A track as the rules see it: the index row ([com.music.spotui.data.index.IndexedItem]) reduced to
 * what decides, plus whether it is a liked song (the index knows the rows, Liked Songs knows the id).
 */
data class RuleTrack(
    val trackId: String,
    val liked: Boolean,
    /** Added to the library, epoch ms; 0 when the source gave no date. */
    val addedAtMs: Long,
    /** Listens counted on this phone. */
    val playCount: Int,
    /** Newest listen on this phone, epoch ms; 0 when never played. */
    val lastPlayedMs: Long,
    val downloaded: Boolean,
)

/** A song already on the phone, for the ceiling's eviction order. */
data class OfflineCopy(val trackId: String, val bytes: Long, val lastPlayedMs: Long, val addedAtMs: Long)

/** Why the rules are not downloading right now. */
enum class RuleBlock { None, Wifi, Charging, Window }

/** What an over-the-ceiling sweep does: what it drops, what that frees, what is left over. */
data class EvictionPlan(val evict: List<String>, val freedBytes: Long, val keptBytes: Long, val overBy: Long)

/** Why a download failed, as the status card says it. */
enum class DownloadFailure { Unavailable, NotAnswering, NeedsRoom, Error }

object SmartDownloadRules {
    const val DAY_MS = 24L * 60 * 60 * 1000
    const val TOP_DAYS = 30
    const val NEW_DAYS = 7
    const val MINUTES_PER_DAY = 24 * 60

    /** [gb] gigabytes in bytes (0: no ceiling). */
    fun gb(gb: Int): Long = if (gb <= 0) 0 else gb * 1024L * 1024 * 1024

    /** The minute of the day [ms] falls on, in [zone] (the phone's own by default). */
    fun minutesOfDay(ms: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val t = Instant.ofEpochMilli(ms).atZone(zone)
        return t.hour * 60 + t.minute
    }

    /**
     * Whether [nowMin] is inside the nightly window that runs from [startMin] to [endMin]. The
     * window may run past midnight (22:00 to 06:00 covers the evening and the morning), it is
     * read as start inclusive and end exclusive, and equal ends mean a window that never closes.
     */
    fun inWindow(nowMin: Int, startMin: Int, endMin: Int): Boolean {
        val now = floorMod(nowMin)
        val start = floorMod(startMin)
        val end = floorMod(endMin)
        if (start == end) return true
        val open = if (start < end) now >= start && now < end else now >= start || now < end
        return open
    }

    private fun floorMod(minute: Int): Int = ((minute % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY

    /**
     * The first gate that holds the rules back right now: the network's cost, the charger, the
     * window. [RuleBlock.None] when downloads may run.
     */
    fun blocked(rules: SmartRules, nowMin: Int, metered: Boolean, charging: Boolean): RuleBlock = when {
        rules.wifiOnly && metered -> RuleBlock.Wifi
        rules.chargingOnly && !charging -> RuleBlock.Charging
        !inWindow(nowMin, rules.windowStartMin, rules.windowEndMin) -> RuleBlock.Window
        else -> RuleBlock.None
    }

    /** The user's liked songs. */
    fun isLiked(track: RuleTrack, rules: SmartRules): Boolean = rules.liked && track.liked

    /** Added to the library within [NEW_DAYS] (a date in the future counts as just added). */
    fun isNew(track: RuleTrack, rules: SmartRules, now: Long): Boolean =
        rules.newThisWeek && track.addedAtMs > 0 && now - track.addedAtMs <= NEW_DAYS * DAY_MS

    /** One of the [topIds] the last 30 days' plays put at the top. */
    fun isTop(track: RuleTrack, rules: SmartRules, topIds: Set<String>): Boolean =
        rules.top && track.trackId in topIds

    /**
     * The [count] most played songs among those played in the last [TOP_DAYS] days. Plays are the
     * ones counted on this phone and are all-time, so the window picks the songs that were played
     * recently and the count ranks them. Ties: the most recent listen, then the track id, so the
     * same songs are picked at every run.
     */
    fun topIds(tracks: Collection<RuleTrack>, now: Long, count: Int): Set<String> {
        if (count <= 0) return emptySet()
        val window = TOP_DAYS * DAY_MS
        return tracks.asSequence()
            .filter { it.lastPlayedMs > 0 && now - it.lastPlayedMs <= window }
            .sortedWith(
                compareByDescending<RuleTrack> { it.playCount }
                    .thenByDescending { it.lastPlayedMs }
                    .thenBy { it.trackId },
            )
            .take(count)
            .mapTo(HashSet()) { it.trackId }
    }

    /**
     * The songs the rules ask for now, newest addition first: songs already on the phone are left
     * out, and a song two rules both pick is queued once.
     */
    fun picks(tracks: Collection<RuleTrack>, rules: SmartRules, now: Long): List<RuleTrack> {
        if (!rules.anyRule) return emptyList()
        val top = topIds(tracks, now, rules.topCount)
        return tracks.asSequence()
            .filter { !it.downloaded && (isLiked(it, rules) || isNew(it, rules, now) || isTop(it, rules, top)) }
            .distinctBy { it.trackId }
            .sortedWith(compareByDescending<RuleTrack> { it.addedAtMs }.thenBy { it.trackId })
            .toList()
    }

    /**
     * What the ceiling drops to bring [downloads] under [ceilingBytes]: the least recently played
     * first (never played is the least recent of all), so what comes back on next is not what goes.
     * A song in [protected] is never dropped, even when it alone is over the ceiling: the plan then
     * drops every unprotected one and says how far over the phone still is.
     */
    fun eviction(downloads: Collection<OfflineCopy>, ceilingBytes: Long, protected: Set<String>): EvictionPlan {
        val total = downloads.sumOf { it.bytes }
        if (ceilingBytes <= 0 || total <= ceilingBytes) return EvictionPlan(emptyList(), 0, total, 0)
        val order = downloads.asSequence()
            .filter { it.trackId !in protected }
            .sortedWith(
                compareBy<OfflineCopy> { it.lastPlayedMs }
                    .thenBy { it.addedAtMs }
                    .thenBy { it.trackId },
            )
        val evict = mutableListOf<String>()
        var kept = total
        for (copy in order) {
            if (kept <= ceilingBytes) break
            evict += copy.trackId
            kept -= copy.bytes
        }
        return EvictionPlan(evict, total - kept, kept, (kept - ceilingBytes).coerceAtLeast(0))
    }

    /** Why the download of [status] failed, from the three marks the downloader keeps for it. */
    fun failureOf(status: OfflineStatus?, notAnswering: String?, needsSpaceBytes: Long?): DownloadFailure? = when (status) {
        OfflineStatus.Unavailable -> DownloadFailure.Unavailable
        OfflineStatus.Failed -> when {
            needsSpaceBytes != null -> DownloadFailure.NeedsRoom
            !notAnswering.isNullOrBlank() -> DownloadFailure.NotAnswering
            else -> DownloadFailure.Error
        }
        else -> null
    }
}
