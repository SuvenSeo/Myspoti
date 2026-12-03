package com.music.spotui.data

import com.music.spotui.data.local.MilestoneKind
import com.music.spotui.data.local.RecapCard
import com.music.spotui.data.local.RecapPeriod
import com.music.spotui.data.local.RecapStats
import com.music.spotui.data.local.ListenHistory
import com.music.spotui.data.local.StreakRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * The recap's windows: what a month, a year and everything kept each count, the streak with its
 * one free day a week, the "on this day" memories and the milestones. Synthetic listens only.
 */
class RecapStatsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val colombo = TimeZone.getTimeZone("Asia/Colombo")

    private fun at(y: Int, m: Int, d: Int, h: Int = 12, min: Int = 0, zone: TimeZone = utc) =
        Calendar.getInstance(zone).apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis

    private fun listen(
        atMs: Long,
        key: String = "t1",
        minutes: Long = 4,
        artist: String = "A",
        album: String = "Album",
        artists: List<String> = listOf(artist),
        online: Boolean? = true,
    ) = ListenHistory.Listen(
        atMs, key, key, artist, album, "cover-$key", minutes * 60_000, ListenHistory.Source.SPOTIFY, artists,
        durationMs = minutes * 60_000, online = online,
    )

    private fun build(
        listens: List<ListenHistory.Listen>,
        period: RecapPeriod,
        now: Long,
        monthOffset: Int = 0,
        zone: TimeZone = utc,
    ) = RecapStats.build(listens, period, now, monthOffset, zone)

    // ---------------------------------------------------------------- windows

    @Test fun monthWindowStartsOnTheFirstAndEndsAtTheNext() {
        val now = at(2026, 12, 15)
        val stats = build(
            listOf(
                listen(at(2026, 11, 30, 23, 59), "nov"),
                listen(at(2026, 12, 1, 0, 0), "dec-start"),
                listen(at(2026, 12, 31, 23, 59), "dec-end"),
                listen(at(2027, 1, 1, 0, 0), "jan"),
            ),
            RecapPeriod.MONTH, at(2026, 12, 31, 23, 59),
        )
        assertEquals(2, stats.listens)
        assertEquals(at(2026, 12, 1, 0, 0), stats.startMs)
        assertEquals(at(2027, 1, 1, 0, 0), stats.endMs)
        assertEquals(12, stats.month)
        assertEquals(2026, stats.year)
        assertTrue(stats.inProgress)
    }

    @Test fun monthBoundaryFollowsTheZone() {
        // 19:00 UTC on 31 December is 00:30 on 1 January in Colombo.
        val late = at(2026, 12, 31, 19, 0)
        val january = build(listOf(listen(late)), RecapPeriod.MONTH, at(2027, 1, 10, 12, zone = colombo), zone = colombo)
        assertEquals(1, january.listens)
        assertEquals(1, january.month)
        assertEquals(2027, january.year)
        val december = build(listOf(listen(late)), RecapPeriod.MONTH, at(2026, 12, 20, 12, zone = colombo), zone = colombo)
        assertEquals(0, december.listens)
    }

    @Test fun monthOffsetStepsBackWholeMonths() {
        val now = at(2026, 3, 31)
        val stats = build(
            listOf(listen(at(2026, 2, 28, 20), "feb"), listen(at(2026, 3, 2), "mar"), listen(at(2026, 1, 31), "jan")),
            RecapPeriod.MONTH, now, monthOffset = -1,
        )
        assertEquals(2, stats.month)
        assertEquals(at(2026, 2, 1, 0, 0), stats.startMs)
        assertEquals(at(2026, 3, 1, 0, 0), stats.endMs)
        assertEquals(1, stats.listens)
    }

    @Test fun yearWindowIsTheCalendarYear() {
        val stats = build(
            listOf(
                listen(at(2025, 12, 31, 23, 59), "before"),
                listen(at(2026, 1, 1, 0, 0), "jan"),
                listen(at(2026, 12, 31, 23, 59), "dec"),
            ),
            RecapPeriod.YEAR, at(2026, 12, 31, 23, 59),
        )
        assertEquals(2, stats.listens)
        assertEquals(at(2026, 1, 1, 0, 0), stats.startMs)
        assertEquals(at(2027, 1, 1, 0, 0), stats.endMs)
        assertEquals(2026, stats.year)
        assertNull(stats.month)
    }

    @Test fun allTimeCountsEverythingReachingTheFirstListen() {
        val listens = listOf(listen(at(2019, 5, 4), "a"), listen(at(2021, 1, 1), "b"), listen(at(2026, 12, 1), "c"))
        val stats = build(listens, RecapPeriod.ALL, at(2026, 12, 3))
        assertEquals(3, stats.listens)
        assertEquals(at(2019, 5, 4), stats.firstListenMs)
        assertEquals(3, stats.days)
        assertTrue(stats.inProgress)
    }

    @Test fun listensAfterNowAreNotCounted() {
        val stats = build(listOf(listen(at(2026, 12, 2)), listen(at(2026, 12, 9))), RecapPeriod.MONTH, at(2026, 12, 3))
        assertEquals(1, stats.listens)
    }

    // ---------------------------------------------------------------- figures

    @Test fun aPauseAndItsResumeAreOneListen() {
        // The player writes a row when it pauses, so one play can leave two rows a few minutes apart.
        val listens = listOf(listen(at(2026, 12, 3, 20, 0), "same", minutes = 4), listen(at(2026, 12, 3, 20, 3), "same", minutes = 4))
        val stats = build(listens, RecapPeriod.MONTH, at(2026, 12, 5))
        assertEquals(1, stats.listens)
        assertEquals(8, stats.minutes)
        assertEquals(1, stats.topTracks.size)
        assertEquals(8, stats.topTracks.first().minutes)
    }

    @Test fun topTracksRankByPlaysThenMinutesThenName() {
        val listens = listOf(
            listen(at(2026, 12, 1), "b", minutes = 3), listen(at(2026, 12, 2), "b", minutes = 3),
            listen(at(2026, 12, 3), "a", minutes = 9), listen(at(2026, 12, 4), "a", minutes = 1),
            listen(at(2026, 12, 5), "c", minutes = 5),
        )
        val stats = build(listens, RecapPeriod.MONTH, at(2026, 12, 20))
        // Both a and b are played twice; a took more minutes, so it leads.
        assertEquals(listOf("a", "b", "c"), stats.topTracks.map { it.name })
        assertEquals(listOf(2, 2, 1), stats.topTracks.map { it.count })
    }

    @Test fun aFeatureWeighsLessThanTheFirstArtist() {
        val listens = listOf(
            listen(at(2026, 12, 1), "one", artist = "Lead, Guest", artists = listOf("Lead", "Guest")),
            listen(at(2026, 12, 2), "two", artist = "Other", artists = listOf("Other")),
            listen(at(2026, 12, 3), "three", artist = "Lead", artists = listOf("Lead")),
        )
        val stats = build(listens, RecapPeriod.MONTH, at(2026, 12, 20))
        assertEquals("Lead", stats.topArtists.first().name)
        assertEquals(3, stats.uniqueArtists)
        assertEquals(listOf("Lead", "Other", "Guest").toSet(), stats.topArtists.map { it.name }.toSet())
    }

    @Test fun hoursFollowTheLocalClock() {
        // 20:00 UTC is 01:30 the next morning in Colombo: the listen belongs to the 01:00 hour.
        val stats = build(listOf(listen(at(2026, 12, 3, 20, 0), minutes = 6)), RecapPeriod.MONTH, at(2026, 12, 10, zone = colombo), zone = colombo)
        assertEquals(6, stats.hours[1])
        assertEquals(0, stats.hours[20])
    }

    @Test fun busiestDayTakesTheMostMinutesAndTheEarliestOnATie() {
        val listens = listOf(
            listen(at(2026, 12, 1, 20), "a", minutes = 4), listen(at(2026, 12, 1, 21), "b", minutes = 4),
            listen(at(2026, 12, 2, 20), "a", minutes = 4), listen(at(2026, 12, 2, 21), "b", minutes = 4),
            listen(at(2026, 12, 3, 20), "a", minutes = 2),
        )
        val stats = build(listens, RecapPeriod.MONTH, at(2026, 12, 20))
        assertEquals(at(2026, 12, 1, 0, 0), stats.busiestDay?.dayMs)
        assertEquals(8L, stats.busiestDay?.minutes)
        assertEquals(2, stats.busiestDay?.listens)
    }

    @Test fun offlineAndUnrecordedNetworkListensAreCounted() {
        val listens = listOf(
            listen(at(2026, 12, 1), "a", online = false),
            listen(at(2026, 12, 2), "b", online = null),
            listen(at(2026, 12, 3), "c", online = true),
        )
        val stats = build(listens, RecapPeriod.MONTH, at(2026, 12, 20))
        assertEquals(1, stats.offlineListens)
        assertEquals(1, stats.unknownNetwork)
    }

    // ---------------------------------------------------------------- streaks

    @Test fun streakCountsConsecutiveDays() {
        val s = StreakRules.of(listOf(100L, 101L, 102L, 105L), 105L)
        assertEquals(3, s.longest)
        assertEquals(100L, s.longestStartDay)
        assertEquals(2, s.current)
    }

    @Test fun streakBridgesOneMissedDay() {
        val s = StreakRules.of(listOf(1L, 2L, 4L, 5L), 5L)
        assertEquals(5, s.longest)
        assertEquals(5, s.current)
        assertEquals(1, s.longestFreezes)
    }

    @Test fun streakDoesNotBridgeTwoMissedDays() {
        val s = StreakRules.of(listOf(1L, 2L, 5L, 6L), 6L)
        assertEquals(2, s.longest)
        assertEquals(3, s.current)
    }

    @Test fun streakFreezesOncePerWeek() {
        // Days 3 and 6 are both missed but inside one week of each other: only the first is bridged.
        val s = StreakRules.of(listOf(1L, 2L, 4L, 5L, 8L, 9L), 9L)
        assertEquals(5, s.longest)
        assertEquals(1L, s.longestStartDay)
        assertEquals(3, s.current)
    }

    @Test fun streakFreezesAgainInALaterWeek() {
        // The gap at day 3 and the gap at day 10 are a week apart: both bridged, one run of 12 days.
        val s = StreakRules.of(listOf(1L, 2L, 4L, 5L, 6L, 7L, 8L, 9L, 11L, 12L), 12L)
        assertEquals(12, s.longest)
        assertEquals(12, s.current)
        assertEquals(2, s.longestFreezes)
    }

    @Test fun currentStreakKeepsThroughAnOpenToday() {
        // Today has no listen yet, and it is not over: the streak that ended yesterday still stands.
        val s = StreakRules.of(listOf(10L, 11L, 12L), 13L)
        assertEquals(3, s.current)
        assertEquals(3, s.longest)
    }

    @Test fun currentStreakSpendsAFreezeOnAYesterdayMissed() {
        val s = StreakRules.of(listOf(10L, 11L, 13L), 14L)
        // 13 today, 12 missed (frozen), 11 and 10 heard.
        assertEquals(4, s.current)
    }

    @Test fun currentStreakIsZeroWhenTheRecordHasBeenQuiet() {
        assertEquals(0, StreakRules.of(listOf(10L, 11L), 14L).current)
        assertEquals(0, StreakRules.of(emptyList(), 14L).current)
        assertNull(StreakRules.of(emptyList(), 14L).longestStartDay)
    }

    @Test fun aPastWindowHasNoCurrentStreak() {
        val listens = listOf(listen(at(2026, 11, 1)), listen(at(2026, 11, 2)), listen(at(2026, 11, 3)))
        val stats = build(listens, RecapPeriod.MONTH, at(2026, 12, 20), monthOffset = -1)
        assertEquals(3, stats.streak.longest)
        assertEquals(0, stats.streak.current)
    }

    // ---------------------------------------------------------------- on this day

    @Test fun memoriesFindTheSameDayAMonthAndAYearAgo() {
        val listens = listOf(
            listen(at(2025, 12, 3, 20), "year", minutes = 7),
            listen(at(2026, 11, 3, 20), "month", minutes = 3),
            listen(at(2026, 12, 3, 20), "today", minutes = 5),
        )
        val stats = build(listens, RecapPeriod.MONTH, at(2026, 12, 3, 22))
        assertEquals(listOf(1, 12), stats.memories.map { it.monthsAgo })
        assertEquals(3, stats.memories.first().minutes)
        assertEquals("month", stats.memories.first().top?.name)
        assertEquals(7, stats.memories.last().minutes)
        assertTrue(stats.cards.contains(RecapCard.THROWBACK))
    }

    @Test fun memoryClampsToTheLastDayOfAShortMonth() {
        // A month before 31 March is 28 February, and its listens are the memory.
        val listens = listOf(listen(at(2026, 2, 28, 21), "feb", minutes = 9), listen(at(2026, 3, 31, 9), "mar"))
        val stats = build(listens, RecapPeriod.MONTH, at(2026, 3, 31, 12))
        assertEquals(1, stats.memories.size)
        assertEquals(at(2026, 2, 28, 0, 0), stats.memories.single().dayMs)
        assertEquals(9, stats.memories.single().minutes)
    }

    @Test fun quietDaysLeaveNoMemory() {
        val stats = build(listOf(listen(at(2026, 12, 3))), RecapPeriod.MONTH, at(2026, 12, 3, 22))
        assertTrue(stats.memories.isEmpty())
    }

    // ---------------------------------------------------------------- milestones

    @Test fun milestoneIsTheHighestRoundNumberReached() {
        val listens = (1..3).map { listen(at(2026, 11, it), "t$it", minutes = 4_000) }
        val stats = build(listens, RecapPeriod.ALL, at(2026, 12, 3))
        assertEquals(MilestoneKind.MINUTES, stats.milestone?.kind)
        assertEquals(10_000L, stats.milestone?.value)
        assertEquals(MilestoneKind.LISTENS, stats.nextMilestone?.kind)
        assertEquals(100L, stats.nextMilestone?.value)
        assertTrue(stats.cards.contains(RecapCard.MILESTONE))
    }

    @Test fun aRecordTooYoungForAnyMilestoneStillNamesTheNext() {
        val stats = build(listOf(listen(at(2026, 12, 3), minutes = 4)), RecapPeriod.MONTH, at(2026, 12, 3, 22))
        assertNull(stats.milestone)
        assertNotNull(stats.nextMilestone)
        assertTrue(!stats.cards.contains(RecapCard.MILESTONE))
    }

    @Test fun aLongStreakIsAMilestoneOfItsOwn() {
        val listens = (0 until 8).map { listen(at(2026, 11, 20 + it), "day$it") }
        val stats = build(listens, RecapPeriod.ALL, at(2026, 12, 3))
        assertEquals(8, stats.streak.longest)
        assertEquals(MilestoneKind.STREAK, stats.milestone?.kind)
        assertEquals(7L, stats.milestone?.value)
    }

    // ---------------------------------------------------------------- cards

    @Test fun anEmptyWindowCarriesOnlyTheCoverAndTheClose() {
        val stats = build(emptyList(), RecapPeriod.MONTH, at(2026, 12, 3))
        assertEquals(listOf(RecapCard.MINUTES, RecapCard.CLOSING), stats.cards)
        assertEquals(0, stats.minutes)
        assertEquals(0, stats.listens)
        assertNull(stats.busiestDay)
        assertNull(stats.firstListenMs)
    }

    @Test fun aFullWindowCarriesEveryCard() {
        val listens = (0 until 8).map {
            listen(at(2026, 12, 1 + it, 20), "t$it", minutes = 4, artist = "A$it")
        } + listOf(listen(at(2025, 12, 10, 20), "old"))
        val stats = build(listens, RecapPeriod.MONTH, at(2026, 12, 10))
        assertEquals(
            listOf(
                RecapCard.MINUTES, RecapCard.TRACK, RecapCard.ARTIST, RecapCard.ALBUM,
                RecapCard.STREAK, RecapCard.MILESTONE, RecapCard.THROWBACK, RecapCard.CLOSING,
            ),
            stats.cards,
        )
    }
}
