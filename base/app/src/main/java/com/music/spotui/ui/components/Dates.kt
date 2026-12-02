package com.music.spotui.ui.components

import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The date shapes the lists print, built once. A formatter compiled inside a row's composition is a
 * regex parse and a pattern build per row per scroll pass; these are the same strings, made at the
 * one locale the app runs in.
 */
internal object Dates {
    val dayMonth: DateTimeFormatter by lazy { DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()) }
    val dayMonthYear: DateTimeFormatter by lazy { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()) }
    val hourMinute: DateTimeFormatter by lazy { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }
}
