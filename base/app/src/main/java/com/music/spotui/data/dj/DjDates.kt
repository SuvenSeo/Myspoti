package com.music.spotui.data.dj

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** The added-at dates Spotify sends ("2019-03-04T09:12:33Z"), as the DJ's "since 2019" needs them. */
object DjDates {
    /** Epoch ms for an ISO 8601 date or date-time; null when it is missing or unreadable. */
    fun parse(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { LocalDate.parse(iso).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
    }
}
