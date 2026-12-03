package com.music.spotui.data.scrobble

import com.music.spotui.data.local.ListenHistory
import java.util.Calendar
import java.util.TimeZone

/**
 * The Time Machine: the counted plays on this phone, grouped into the local hours they were heard
 * in. Picking one rebuilds that hour as a queue. It reads only the local history.
 */
object TimeMachine {
    /** One hour of listening: its first instant, and the plays heard in it, in the order they played. */
    data class Session(val startMs: Long, val listens: List<ListenHistory.Listen>) {
        val minutes: Long get() = listens.sumOf { it.playedMs } / 60_000
        val tracks: Int get() = listens.size
    }

    /** A calendar day and the sessions in it, oldest session first. */
    data class Day(val startMs: Long, val sessions: List<Session>)

    /** Days with listening, newest day first. */
    fun days(listens: List<ListenHistory.Listen>, zone: TimeZone = TimeZone.getDefault()): List<Day> {
        val played = listens.filter { it.counted && it.title.isNotBlank() && it.startedAtMs > 0L }
        val byHour = played.groupBy { hourStart(it.startedAtMs, zone) }
        val sessions = byHour.map { (start, rows) ->
            Session(start, rows.sortedBy { it.startedAtMs })
        }.sortedBy { it.startMs }
        return sessions.groupBy { dayStart(it.startMs, zone) }
            .map { (day, list) -> Day(day, list.sortedBy { it.startMs }) }
            .sortedByDescending { it.startMs }
    }

    private fun hourStart(ms: Long, zone: TimeZone): Long = Calendar.getInstance(zone).apply {
        timeInMillis = ms
        set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun dayStart(ms: Long, zone: TimeZone): Long = Calendar.getInstance(zone).apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
