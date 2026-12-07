/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti.handoff

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Phone ↔ desktop handoff, "continue on my laptop": what one device publishes so another can
 * pick the music up where it is. This file is the protocol — the wire types, their JSON form and
 * the names both ends look for — shared by the Android app, the desktop client and the tests.
 * Nothing here touches a player: see [HandoffSession] for pairing and ownership.
 */
object HandoffProtocol {
    const val VERSION = 1

    /** The mDNS service both ends look for (NsdManager's form, with its trailing dot). */
    const val SERVICE_TYPE = "_sonnet-handoff._tcp."
    /** The port tried first; the OS's choice when it is taken. */
    const val DEFAULT_PORT = 8766

    const val PATH_INFO = "/handoff/info"
    const val PATH_STATE = "/handoff/state"
    const val PATH_PAIR = "/handoff/pair"
    const val PATH_TAKEOVER = "/handoff/takeover"
    const val PATH_CONTROL = "/handoff/control"

    /** The mDNS text record carrying the publishing device's id, so a client skips itself. */
    const val TXT_DEVICE_ID = "id"

    /** A pairing code is exactly six digits; [HandoffSession] makes them. */
    fun isCode(text: String): Boolean = text.length == 6 && text.all { it in '0'..'9' }
}

/** One row of the queue a handoff carries over, newest after the playing song. */
@Serializable
data class HandoffQueueItem(
    val uri: String = "",
    val title: String = "",
    val artist: String = "",
    val cover: String = "",
)

/**
 * Where playback is: the song, how far into it, whether it was playing, the context and the rows
 * that follow. [publishedAtMs] is the publishing device's clock; while [playing] the position
 * advances with real time (see [positionAt]) so a device that takes over a minute later starts
 * where the song actually is, not where it was when the point was written.
 */
@Serializable
data class HandoffResumePoint(
    val trackUri: String = "",
    val title: String = "",
    val artist: String = "",
    val cover: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playing: Boolean = false,
    val contextUri: String = "",
    val contextName: String = "",
    val queue: List<HandoffQueueItem> = emptyList(),
    val deviceId: String = "",
    val deviceName: String = "",
    val ownerDeviceId: String = "",
    val ownerDeviceName: String = "",
    val publishedAtMs: Long = 0L,
) {
    val hasTrack: Boolean get() = trackUri.isNotBlank()

    /** The position now: the saved one plus the time since, while it was playing, never past the end. */
    fun positionAt(nowMs: Long): Long {
        val elapsed = if (playing) (nowMs - publishedAtMs).coerceAtLeast(0L) else 0L
        val moved = positionMs.coerceAtLeast(0L) + elapsed
        return if (durationMs > 0L) moved.coerceIn(0L, durationMs) else moved
    }

    /** The same point, its position moved up to [nowMs] and its clock re-set: written by the publisher. */
    fun retimed(nowMs: Long): HandoffResumePoint = copy(positionMs = positionAt(nowMs), publishedAtMs = nowMs)
}

/** What a discovering client learns about a device before pairing (nothing about the account). */
@Serializable
data class HandoffInfo(
    val service: String = "myspoti-handoff",
    val version: Int = HandoffProtocol.VERSION,
    val deviceId: String = "",
    val deviceName: String = "",
    val ownerDeviceId: String = "",
    val ownerDeviceName: String = "",
    val playing: Boolean = false,
)

@Serializable
data class HandoffPairRequest(
    val code: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
)

@Serializable
data class HandoffPairResponse(
    val ok: Boolean = false,
    val token: String = "",
    val expiresAtMs: Long = 0L,
    val error: String = "",
)

@Serializable
data class HandoffTakeoverRequest(val token: String = "")

/** The resume point and the token the new owner uses for pause/play/seek/queue of the handoff. */
@Serializable
data class HandoffTakeoverResponse(
    val ok: Boolean = false,
    val ownerToken: String = "",
    val ownerTokenExpiresAtMs: Long = 0L,
    val resume: HandoffResumePoint? = null,
    val error: String = "",
)

@Serializable
enum class HandoffAction { PAUSE, PLAY, SEEK, QUEUE }

/**
 * A command the current owner may send, and nothing else: the account is never reachable through
 * the handoff, only the playback of the handoff itself.
 */
@Serializable
data class HandoffControlRequest(
    val ownerToken: String = "",
    val action: HandoffAction = HandoffAction.PAUSE,
    val positionMs: Long? = null,
    val queue: List<HandoffQueueItem> = emptyList(),
)

@Serializable
data class HandoffControlResponse(
    val ok: Boolean = false,
    val error: String = "",
)

/** The one JSON dialect: unknown keys from a newer peer are ignored, defaults are written. */
object HandoffJson {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        coerceInputValues = true
    }

    inline fun <reified T> encode(value: T): String = json.encodeToString(value)
    inline fun <reified T> decode(text: String): T? = runCatching { json.decodeFromString<T>(text) }.getOrNull()
}
