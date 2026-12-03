package com.music.spotui.data.scrobble

import com.music.spotui.data.local.ListenHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** Sessions of an hour, for the Time Machine, and the history export. */
class TimeMachineTest {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0): Long =
        Calendar.getInstance(utc).apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis

    private fun listen(startMs: Long, playedMs: Long = 200_000, durationMs: Long = 240_000, key: String = "spotify:track:abc") =
        ListenHistory.Listen(startMs + playedMs, key, "Song", "Artist", "Album", "", playedMs,
            ListenHistory.Source.SPOTIFY, listOf("Artist"), durationMs = durationMs)

    @Test fun listensOfOneHourAreOneSession() {
        val days = TimeMachine.days(listOf(listen(at(2026, 11, 20, 19, 1)), listen(at(2026, 11, 20, 19, 40))), utc)
        assertEquals(1, days.size)
        assertEquals(1, days[0].sessions.size)
        assertEquals(2, days[0].sessions[0].tracks)
        assertEquals(at(2026, 11, 20, 19), days[0].sessions[0].startMs)
    }

    @Test fun differentHoursAreDifferentSessions() {
        val days = TimeMachine.days(listOf(listen(at(2026, 11, 20, 19)), listen(at(2026, 11, 20, 21))), utc)
        assertEquals(listOf(at(2026, 11, 20, 19), at(2026, 11, 20, 21)), days[0].sessions.map { it.startMs })
    }

    @Test fun daysComeNewestFirstAndSessionsOldestFirst() {
        val days = TimeMachine.days(listOf(
            listen(at(2026, 11, 19, 9)), listen(at(2026, 11, 20, 22)), listen(at(2026, 11, 20, 8)),
        ), utc)
        assertEquals(at(2026, 11, 20, 0), days[0].startMs)
        assertEquals(at(2026, 11, 20, 8), days[0].sessions[0].startMs)
        assertEquals(at(2026, 11, 19, 0), days[1].startMs)
    }

    @Test fun aSkipIsNotPartOfASession() {
        val days = TimeMachine.days(listOf(listen(at(2026, 11, 20, 19), playedMs = 10_000, durationMs = 240_000)), utc)
        assertTrue(days.isEmpty())
    }

    @Test fun sessionMinutesAddUp() {
        val days = TimeMachine.days(listOf(listen(at(2026, 11, 20, 19), playedMs = 120_000), listen(at(2026, 11, 20, 19, 5), playedMs = 180_000)), utc)
        assertEquals(5, days[0].sessions[0].minutes)
    }

    @Test fun theCsvHasAHeaderACountedColumnAndEscapedValues() {
        val row = listen(at(2026, 11, 20, 19)).copy(title = "Song, with \"quotes\"")
        val csv = HistoryExport.csv(listOf(row))
        val lines = csv.trim().split("\n")
        assertTrue(lines[0].startsWith("started_at,ended_at,title"))
        assertTrue(lines[0].endsWith("counted"))
        assertTrue(lines[1].contains("\"Song, with \"\"quotes\"\"\""))
        assertTrue(lines[1].endsWith(",true"))
    }

    @Test fun theJsonNamesEveryField() {
        val json = HistoryExport.json(listOf(listen(at(2026, 11, 20, 19))))
        assertTrue(json.contains("\"track_uri\""))
        assertTrue(json.contains("\"context_uri\""))
        assertTrue(json.contains("\"listened_ms\""))
        assertTrue(json.contains("\"counted\""))
    }
}
