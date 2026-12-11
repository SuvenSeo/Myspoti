package com.music.spotui.ui.immersive.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.myspoti.engine.R

/**
 * One place that turns a failure's raw text into words a person can read in their own language.
 * The raw text (an exception message, often English and technical) never reaches the screen: it
 * goes to the log for "Stats for nerds" and bug reports.
 */
object ErrorCopy {
    enum class Kind { NETWORK, NOT_FOUND, OTHER }

    private val network = listOf(
        "unable to resolve host", "unknownhost", "timeout", "timed out", "failed to connect",
        "connection", "network", "socket", "ssl", "unreachable",
    )

    fun kind(raw: String): Kind {
        val text = raw.lowercase()
        return when {
            network.any { it in text } -> Kind.NETWORK
            "404" in text || "not found" in text -> Kind.NOT_FOUND
            else -> Kind.OTHER
        }
    }

    /** The message to show for [raw]. A message the app already wrote for people passes through. */
    @Composable
    fun of(raw: String): String {
        val signedOut = stringResource(R.string.not_signed_in)
        if (raw == signedOut) return raw
        logOnce(raw)
        return when (kind(raw)) {
            Kind.NETWORK -> stringResource(R.string.error_offline)
            Kind.NOT_FOUND -> stringResource(R.string.error_not_found)
            Kind.OTHER -> stringResource(R.string.page_load_failed)
        }
    }

    private var lastLogged: String? = null
    private fun logOnce(raw: String) {
        if (raw == lastLogged) return
        lastLogged = raw
        runCatching { app.myspoti.host.android.Logbook.log("page error: $raw") }
    }
}
