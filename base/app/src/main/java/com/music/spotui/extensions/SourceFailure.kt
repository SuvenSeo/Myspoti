package com.music.spotui.extensions

import app.myspoti.extensions.Outcome

/** Stable display categories; provider-controlled details are not shown as user-facing errors. */
enum class SourceFailure(val label: String) {
    NO_MATCH("no source found this recording"),
    STARTING("source still starting"),
    INACTIVE("source not active"),
    COOLDOWN("source is temporarily cooling down"),
    TIMEOUT("source did not respond in time"),
    TEMPORARY("source temporarily unreachable"),
    UNVERIFIED("source did not verify a playable stream"),
    SIGN_IN("source requires sign-in"),
    NO_FLAC("no FLAC was reported"),
    INVALID_RESPONSE("source returned an unusable response");

    /** No automatic Spotify handoff without an explicit, completed negative. */
    val confirmsFlacUnavailable: Boolean get() = this == NO_MATCH || this == NO_FLAC

    companion object {
        fun from(outcome: Outcome): SourceFailure = fromKey(outcome.key, outcome.detail)

        fun fromKey(key: String, detail: String? = null): SourceFailure = when (key) {
            "not-found" -> NO_MATCH
            "quality-unavailable", "quality_unavailable" -> NO_FLAC
            "sign-in" -> SIGN_IN
            "rate-limited" -> COOLDOWN
            "unverified" -> UNVERIFIED
            "network" -> when {
                detail?.startsWith("Unverified:", ignoreCase = true) == true -> UNVERIFIED
                detail?.contains("timeout", true) == true || detail?.contains("timed out", true) == true -> TIMEOUT
                else -> TEMPORARY
            }
            "server-down" -> TEMPORARY
            "skipped" -> when {
                detail?.startsWith("inactive:", true) == true -> INACTIVE
                detail?.startsWith("set aside:", true) == true -> COOLDOWN
                else -> TEMPORARY
            }
            else -> INVALID_RESPONSE
        }

        /** A genuine miss is safe to cache only when every considered source said so. */
        fun aggregate(failures: List<SourceFailure>): SourceFailure = when {
            failures.isEmpty() -> INACTIVE
            failures.all { it == NO_MATCH } -> NO_MATCH
            failures.all { it == NO_MATCH || it == NO_FLAC } -> NO_FLAC
            else -> listOf(SIGN_IN, COOLDOWN, TIMEOUT, TEMPORARY, UNVERIFIED, INVALID_RESPONSE, STARTING, INACTIVE)
                .firstOrNull { it in failures } ?: TEMPORARY
        }
    }
}
