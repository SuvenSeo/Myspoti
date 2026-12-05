/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti.catalog

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * How the LyricsPlus servers are asked, and what their answers mean (the public instances, with
 * their documented `/v2/lyrics/get`): the providers they pick (Apple Music, QQ Music, Deezer),
 * the track's title, artist and length in seconds as matching
 * hints, and an answer read for what it says, so a busy or limited server lets the next host
 * or source answer instead of passing for "no lyrics".
 */
object LyricsPlus {
    /** The public instances, asked in turn. */
    private const val BINIMUM = "https://lyricsplus.binimum.org"
    private const val PRJKTLA = "https://lyricsplus.prjktla.my.id"
    val HOSTS = listOf(BINIMUM, PRJKTLA)
    const val APPLE_PROVIDER = "Apple Music · LyricsPlus"

    data class Request(val host: String, val url: String, val fallback: Boolean = false)

    fun requests(title: String, artist: String, album: String?, durationMs: Long): List<Request> {
        val path = path(title, artist, album, durationMs)
        return listOf(
            Request(BINIMUM, BINIMUM + path),
            Request(PRJKTLA, PRJKTLA + path + "&source=apple"),
            Request(PRJKTLA, PRJKTLA + path, fallback = true),
        )
    }

    fun provider(source: String): String =
        if (source.contains("apple", ignoreCase = true)) APPLE_PROVIDER else "LyricsPlus"


    /** A server's whole answer waited for: a song it has not seen is raced across its providers, a few seconds each. */
    const val TIMEOUT_MS = 15_000

    /** Longer query values are refused by the server; no real title, artist or album comes near. */
    private const val MAX_VALUE = 200

    /**
     * The path and query asking for the lyrics of a song ([durationMs] 0 when it is not known): the
     * title, the artist and the length in whole seconds, nothing else. Checked on binimum on 17 Nov.
     * 2026: its providers are now qapple, qq and deezer, any `source` (even those names), an album or
     * a length with decimals each made it answer "not found" for songs it has (Starboy: found with
     * `duration=230`, not with `230.453`, an album or `source=qapple`), as they miss the answers it
     * keeps, and those were all it returned that day. [album] stays for the callers and is not sent.
     */
    @Suppress("UNUSED_PARAMETER")
    fun path(title: String, artist: String, album: String?, durationMs: Long): String = buildString {
        append("/v2/lyrics/get?title=").append(q(title)).append("&artist=").append(q(artist))
        if (durationMs > 0) append("&duration=").append(durationMs / 1000)
    }

    private fun q(s: String) = java.net.URLEncoder.encode(s.trim().take(MAX_VALUE), "UTF-8")

    /** What a server's answer means for the song and for the host. */
    sealed interface Answer {
        /** Lyrics (the body is the V2 payload). */
        data object Found : Answer
        /** The server looked in every provider it asked: none has the song. */
        data object Missing : Answer
        /** Not looked for properly (a provider timed out, every one was skipped, the server answers from its cache only): another host may have it. */
        data class Unsure(val timedOut: Boolean) : Answer
        /** Asked to wait ([retryAfterMs], null when it does not say): too many requests (429). */
        data class RateLimited(val retryAfterMs: Long?) : Answer
        /** Busy or under maintenance (503), for [retryAfterMs] when it says. */
        data class Busy(val retryAfterMs: Long?) : Answer
        /** Requests like ours refused (403), with the server's own [message]. */
        data class Refused(val message: String?) : Answer
        /** A server error (other 5xx, 408). */
        data object Failed : Answer
    }

    /** Statuses of a provider that was not asked to the end. */
    private val INCOMPLETE = setOf("RTO", "CANCEL", "WAIT")

    /** The meaning of an answer [status] with its [body]; [retryAfterMs] from its Retry-After header. */
    fun classify(status: Int, body: String, retryAfterMs: Long? = null): Answer = when {
        status == 200 -> Answer.Found
        status == 404 -> notFound(body)
        status == 429 -> Answer.RateLimited(retryAfterMs)
        status == 503 -> Answer.Busy(retryAfterMs)
        status == 403 -> Answer.Refused(runCatching { (parseObject("lyricsplus", body)["message"] as? JsonPrimitive)?.contentOrNull }.getOrNull())
        status == 408 || status >= 500 -> Answer.Failed
        // 400 / 414: the query itself is refused; asking again would not change it.
        else -> Answer.Missing
    }

    /**
     * A 404 is "not found" only when the providers it lists answered: one timed out, or none was
     * asked (all skipped: their circuit open, or the server answering from its cache only), and
     * the song may well be there.
     */
    private fun notFound(body: String): Answer {
        val o = runCatching { parseObject("lyricsplus", body) }.getOrNull() ?: return Answer.Missing
        val error = o["error"]
        val message = ((error as? JsonObject)?.get("message") ?: error as? JsonPrimitive)
            ?.let { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
        if (message.contains("timed out", true)) return Answer.Unsure(timedOut = true)
        val statuses = ((o["processingTime"] as? JsonObject)?.get("sourcesStatus") as? JsonObject)
            ?.values?.mapNotNull { ((it as? JsonObject)?.get("status") as? JsonPrimitive)?.contentOrNull?.uppercase() }
            .orEmpty()
        return when {
            statuses.any { it in INCOMPLETE } -> Answer.Unsure(timedOut = true)
            statuses.isNotEmpty() && statuses.none { it == "BAD" } -> Answer.Unsure(timedOut = false)
            else -> Answer.Missing
        }
    }

    /** Whether a payload's `type` ("Word", "syllable", "Line", "None") says its lines are timed: "None" is plain text. */
    fun timed(type: String?): Boolean = !type.equals("None", ignoreCase = true)
}
