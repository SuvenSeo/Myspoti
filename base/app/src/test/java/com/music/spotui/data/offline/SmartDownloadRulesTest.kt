package com.music.spotui.data.offline

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartDownloadRulesTest {
    private val day = SmartDownloadRules.DAY_MS
    private val now = Instant.parse("2026-12-07T12:00:00Z").toEpochMilli()

    private fun track(
        id: String,
        liked: Boolean = false,
        addedDaysAgo: Double? = null,
        plays: Int = 0,
        playedDaysAgo: Double? = null,
        downloaded: Boolean = false,
    ) = RuleTrack(
        trackId = id,
        liked = liked,
        addedAtMs = addedDaysAgo?.let { now - (it * day).toLong() } ?: 0L,
        playCount = plays,
        lastPlayedMs = playedDaysAgo?.let { now - (it * day).toLong() } ?: 0L,
        downloaded = downloaded,
    )

    // ── The window ──

    @Test fun windowAcrossMidnightCoversEveningAndMorning() {
        val start = 22 * 60
        val end = 6 * 60
        assertTrue(SmartDownloadRules.inWindow(23 * 60, start, end))
        assertTrue(SmartDownloadRules.inWindow(0, start, end))
        assertTrue(SmartDownloadRules.inWindow(2 * 60 + 30, start, end))
        assertTrue(SmartDownloadRules.inWindow(6 * 60 - 1, start, end))
        assertFalse(SmartDownloadRules.inWindow(6 * 60, start, end))
        assertFalse(SmartDownloadRules.inWindow(12 * 60, start, end))
        assertFalse(SmartDownloadRules.inWindow(22 * 60 - 1, start, end))
    }

    @Test fun windowInsideOneDayIsStartInclusiveAndEndExclusive() {
        val start = 9 * 60
        val end = 17 * 60
        assertTrue(SmartDownloadRules.inWindow(9 * 60, start, end))
        assertTrue(SmartDownloadRules.inWindow(16 * 60 + 59, start, end))
        assertFalse(SmartDownloadRules.inWindow(17 * 60, start, end))
        assertFalse(SmartDownloadRules.inWindow(8 * 60 + 59, start, end))
    }

    @Test fun equalEndsAreAWindowThatNeverCloses() {
        assertTrue(SmartDownloadRules.inWindow(0, 0, 0))
        assertTrue(SmartDownloadRules.inWindow(13 * 60 + 7, 3 * 60, 3 * 60))
    }

    @Test fun windowEndsAreWrappedIntoTheDay() {
        // -60 is 23:00; 24:00 is midnight again.
        assertTrue(SmartDownloadRules.inWindow(23 * 60 + 30, -60, 60))
        assertFalse(SmartDownloadRules.inWindow(12 * 60, -60, 60))
        assertTrue(SmartDownloadRules.inWindow(23 * 60 + 30, 24 * 60 - 60, 24 * 60 + 60))
    }

    @Test fun minutesOfDayFollowThePhoneZone() {
        val colombo = ZoneId.of("Asia/Colombo") // UTC+5:30, so a half-hour offset is kept
        val midnightHere = Instant.parse("2026-12-06T18:30:00Z").toEpochMilli()
        assertEquals(0, SmartDownloadRules.minutesOfDay(midnightHere, colombo))
        val utc = Instant.parse("2026-12-07T20:45:00Z").toEpochMilli()
        assertEquals(2 * 60 + 15, SmartDownloadRules.minutesOfDay(utc, colombo))
    }

    // ── The gates ──

    @Test fun gatesAreCheckedNetworkThenPowerThenWindow() {
        val rules = SmartRules(wifiOnly = true, chargingOnly = true, windowStartMin = 22 * 60, windowEndMin = 6 * 60)
        // All three hold: the network is named first.
        assertEquals(RuleBlock.Wifi, SmartDownloadRules.blocked(rules, 12 * 60, metered = true, charging = false))
        assertEquals(RuleBlock.Charging, SmartDownloadRules.blocked(rules, 12 * 60, metered = false, charging = false))
        assertEquals(RuleBlock.Window, SmartDownloadRules.blocked(rules, 12 * 60, metered = false, charging = true))
        assertEquals(RuleBlock.None, SmartDownloadRules.blocked(rules, 23 * 60, metered = false, charging = true))
    }

    @Test fun gatesThatAreOffNeverBlock() {
        val free = SmartRules(wifiOnly = false, chargingOnly = false)
        assertEquals(RuleBlock.None, SmartDownloadRules.blocked(free, 12 * 60, metered = true, charging = false))
    }

    // ── The rules ──

    @Test fun topIsTheMostPlayedOfTheLastThirtyDays() {
        val tracks = listOf(
            track("old", plays = 90, playedDaysAgo = 40.0),   // played, but outside the window
            track("a", plays = 5, playedDaysAgo = 1.0),
            track("b", plays = 12, playedDaysAgo = 20.0),
            track("c", plays = 12, playedDaysAgo = 2.0),     // same plays as b, more recent
            track("never", plays = 99),                      // plays but no listen recorded
        )
        assertEquals(setOf("b", "c", "a"), SmartDownloadRules.topIds(tracks, now, 3))
        assertEquals(setOf("c", "b"), SmartDownloadRules.topIds(tracks, now, 2))
        assertEquals(emptySet<String>(), SmartDownloadRules.topIds(tracks, now, 0))
    }

    @Test fun theTopRulePicksOnlyTheTopIds() {
        val rules = SmartRules(top = true, topCount = 1)
        val tracks = listOf(track("a", plays = 1, playedDaysAgo = 1.0), track("b", plays = 9, playedDaysAgo = 2.0))
        assertEquals(listOf("b"), SmartDownloadRules.picks(tracks, rules, now).map { it.trackId })
    }

    @Test fun newThisWeekIsSevenDaysFromTheDateAdded() {
        val rules = SmartRules(newThisWeek = true)
        val fresh = track("fresh", addedDaysAgo = 6.9)
        val edge = track("edge", addedDaysAgo = 7.0)
        val old = track("old", addedDaysAgo = 7.1)
        val undated = track("undated")
        assertTrue(SmartDownloadRules.isNew(fresh, rules, now))
        assertTrue(SmartDownloadRules.isNew(edge, rules, now))
        assertFalse(SmartDownloadRules.isNew(old, rules, now))
        assertFalse(SmartDownloadRules.isNew(undated, rules, now))
        assertEquals(listOf("fresh", "edge"), SmartDownloadRules.picks(listOf(fresh, edge, old, undated), rules, now).map { it.trackId })
    }

    @Test fun likedSongsArePickedOnlyWhenTheRuleIsOn() {
        val song = track("liked", liked = true)
        assertEquals(emptyList<String>(), SmartDownloadRules.picks(listOf(song), SmartRules(), now).map { it.trackId })
        assertEquals(listOf("liked"), SmartDownloadRules.picks(listOf(song), SmartRules(liked = true), now).map { it.trackId })
    }

    @Test fun aSongTwoRulesWantIsPickedOnceAndDownloadedSongsAreLeftOut() {
        val rules = SmartRules(liked = true, newThisWeek = true)
        val both = track("both", liked = true, addedDaysAgo = 1.0)
        val here = track("here", liked = true, downloaded = true)
        val picks = SmartDownloadRules.picks(listOf(both, here), rules, now)
        assertEquals(listOf("both"), picks.map { it.trackId })
    }

    @Test fun picksComeNewestAdditionFirst() {
        val rules = SmartRules(liked = true)
        val older = track("b", liked = true, addedDaysAgo = 20.0)
        val newer = track("a", liked = true, addedDaysAgo = 1.0)
        val undated = track("c", liked = true)
        assertEquals(listOf("a", "b", "c"), SmartDownloadRules.picks(listOf(older, newer, undated), rules, now).map { it.trackId })
    }

    // ── The ceiling ──

    @Test fun evictionTakesTheLeastRecentlyPlayedFirst() {
        val downloads = listOf(
            OfflineCopy("yesterday", bytes = 100, lastPlayedMs = now - day, addedAtMs = now - 3 * day),
            OfflineCopy("never", bytes = 100, lastPlayedMs = 0, addedAtMs = now),
            OfflineCopy("lastMonth", bytes = 100, lastPlayedMs = now - 30 * day, addedAtMs = now - 40 * day),
            OfflineCopy("today", bytes = 100, lastPlayedMs = now, addedAtMs = now - 50 * day),
        )
        val plan = SmartDownloadRules.eviction(downloads, ceilingBytes = 250, protected = emptySet())
        assertEquals(listOf("never", "lastMonth"), plan.evict)
        assertEquals(200, plan.freedBytes)
        assertEquals(200, plan.keptBytes)
        assertEquals(0, plan.overBy)
    }

    @Test fun evictionSparesProtectedSongsAndSaysHowFarOverTheCeilingIs() {
        val downloads = listOf(
            OfflineCopy("playing", bytes = 200, lastPlayedMs = 0, addedAtMs = now),
            OfflineCopy("keptByList", bytes = 200, lastPlayedMs = 0, addedAtMs = now),
            OfflineCopy("spare", bytes = 100, lastPlayedMs = now - 100 * day, addedAtMs = now),
        )
        val protected = setOf("playing", "keptByList")
        val plan = SmartDownloadRules.eviction(downloads, ceilingBytes = 350, protected = protected)
        assertEquals(listOf("spare"), plan.evict)
        assertEquals(400, plan.keptBytes)
        assertEquals(50, plan.overBy)
    }

    @Test fun nothingIsDroppedUnderTheCeilingOrWithNoCeiling() {
        val downloads = listOf(OfflineCopy("a", bytes = 100, lastPlayedMs = 0, addedAtMs = 0))
        assertTrue(SmartDownloadRules.eviction(downloads, 100, emptySet()).evict.isEmpty())
        val unlimited = SmartDownloadRules.eviction(downloads, 0, emptySet())
        assertTrue(unlimited.evict.isEmpty())
        assertEquals(0, unlimited.freedBytes)
    }

    @Test fun evictionOrderBreaksTiesByAdditionThenId() {
        val downloads = listOf(
            OfflineCopy("b", bytes = 10, lastPlayedMs = 0, addedAtMs = now - day),
            OfflineCopy("a", bytes = 10, lastPlayedMs = 0, addedAtMs = now - day),
            OfflineCopy("newest", bytes = 10, lastPlayedMs = 0, addedAtMs = now),
        )
        val plan = SmartDownloadRules.eviction(downloads, ceilingBytes = 10, protected = emptySet())
        assertEquals(listOf("a", "b"), plan.evict)
    }

    @Test fun gigabytesAreBinaryGigabytes() {
        assertEquals(0, SmartDownloadRules.gb(0))
        assertEquals(5L * 1024 * 1024 * 1024, SmartDownloadRules.gb(5))
    }

    // ── The status card's reasons ──

    @Test fun failuresAreReadFromTheDownloadersMarks() {
        assertNull(SmartDownloadRules.failureOf(null, null, null))
        assertNull(SmartDownloadRules.failureOf(OfflineStatus.Queued, null, null))
        assertNull(SmartDownloadRules.failureOf(OfflineStatus.Done, null, null))
        assertEquals(DownloadFailure.Unavailable, SmartDownloadRules.failureOf(OfflineStatus.Unavailable, null, null))
        assertEquals(DownloadFailure.NeedsRoom, SmartDownloadRules.failureOf(OfflineStatus.Failed, "Source", 42L))
        assertEquals(DownloadFailure.NotAnswering, SmartDownloadRules.failureOf(OfflineStatus.Failed, "Qobuz", null))
        assertEquals(DownloadFailure.Error, SmartDownloadRules.failureOf(OfflineStatus.Failed, null, null))
    }
}
