package com.music.spotui.ui.components

import android.content.Context
import com.music.spotui.data.dj.DjLine
import com.music.spotui.data.dj.DjPeriod
import com.music.spotui.data.dj.DjTemplate
import app.myspoti.engine.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * The DJ's words: one string per template, filled from the facts the generator chose it from.
 * Everything here goes through `res/values` (English only; the other languages keep their own
 * files), so a translated build says its own line rather than an English one.
 */
object DjLineText {
    fun of(context: Context, line: DjLine): String {
        val f = line.facts
        return when (line.template) {
            DjTemplate.NEVER_PLAYED ->
                context.getString(R.string.dj_line_never_played, f.title, f.addedYear ?: (f.year - 1))
            DjTemplate.STRAIGHT_THROUGH ->
                context.getString(R.string.dj_line_straight_through, f.title, monthName(f.albumThrough?.month))
            DjTemplate.STREAK ->
                context.getString(R.string.dj_line_streak, f.albumStreak, f.album, f.title)
            DjTemplate.RETURNING ->
                context.getString(R.string.dj_line_returning, f.title, f.monthsSinceLastPlay ?: 2)
            DjTemplate.FIRST_ARTIST ->
                context.getString(R.string.dj_line_first_artist, f.artist, f.title)
            DjTemplate.MOST_PLAYED ->
                context.getString(R.string.dj_line_most_played, f.title, f.playsThisYear)
            DjTemplate.FIRST_PLAY ->
                context.getString(R.string.dj_line_first_play, f.title, f.artist)
            DjTemplate.FROM_ALBUM ->
                context.getString(R.string.dj_line_from_album, f.title, f.album)
            DjTemplate.FROM_PLAYLIST ->
                context.getString(R.string.dj_line_from_playlist, f.title, f.playlist ?: f.album)
            DjTemplate.TIME_OF_DAY ->
                context.getString(R.string.dj_line_time_of_day, periodWord(context, f.period), f.title, f.artist)
            DjTemplate.PLAIN ->
                context.getString(R.string.dj_line_plain, f.title, f.artist)
        }
    }

    private fun periodWord(context: Context, period: DjPeriod): String = context.getString(
        when (period) {
            DjPeriod.MORNING -> R.string.dj_period_morning
            DjPeriod.AFTERNOON -> R.string.dj_period_afternoon
            DjPeriod.EVENING -> R.string.dj_period_evening
            DjPeriod.NIGHT -> R.string.dj_period_night
        },
    )

    /** "March": the month's name in the phone's language, from its number (1–12). */
    private fun monthName(month: Int?): String {
        if (month == null) return ""
        val cal = Calendar.getInstance().apply { clear(); set(2000, month - 1, 1) }
        return SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time)
    }
}
