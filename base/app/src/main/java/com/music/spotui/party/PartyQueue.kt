/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

/** A song a guest asked for, as the party screen shows it. */
internal data class PartyTrack(
    val uri: String,
    val title: String,
    val artist: String,
    val cover: String,
    val guestName: String,
)

/**
 * A row of the up-next strip: [guestName] is set when a guest asked for it, [votes] is the room's
 * upvotes for it and [mine] tells one viewer their own vote.
 */
internal data class PartyQueueRow(
    val uri: String,
    val title: String,
    val artist: String,
    val cover: String,
    val guestName: String?,
    val votes: Int = 0,
    val mine: Boolean = false,
)

internal enum class PartyAddResult { ADDED, DUPLICATE, FULL, UNKNOWN }

/**
 * What the guests asked for, in the order they asked. The queue the player actually has belongs
 * to Spotify and can show a song a second late; this list is what the party knows to expect, and
 * [merge] lays it over the player's own order so the screen never shows a guest's song twice or
 * loses one still on its way.
 */
internal class PartyQueue(private val capacity: Int = 40) {
    private val asked = mutableListOf<PartyTrack>()

    fun add(track: PartyTrack): PartyAddResult = when {
        asked.any { it.uri == track.uri } -> PartyAddResult.DUPLICATE
        asked.size >= capacity -> PartyAddResult.FULL
        else -> { asked += track; PartyAddResult.ADDED }
    }

    fun contains(uri: String): Boolean = asked.any { it.uri == uri }

    fun remove(uri: String): PartyTrack? = asked.firstOrNull { it.uri == uri }?.also { asked -= it }

    fun drop(uri: String) { asked.removeAll { it.uri == uri } }

    fun clear() = asked.clear()

    fun size(): Int = asked.size

    fun snapshot(): List<PartyTrack> = asked.toList()

    /** The guests' order with [from] moved to [to]; false when either is out of the list. */
    fun move(from: Int, to: Int): Boolean {
        if (from !in asked.indices || to !in asked.indices || from == to) return false
        asked.add(to, asked.removeAt(from))
        return true
    }

    /**
     * The player's own up-next order, each row marked with the guest who asked for it, then the
     * guest rows the player has not caught up with yet, in the order they were asked. A song is
     * listed once whatever it appears in.
     */
    fun merge(engine: List<PartyQueueRow>): List<PartyQueueRow> {
        val byUri = asked.associateBy { it.uri }
        val seen = HashSet<String>(engine.size + asked.size)
        val out = ArrayList<PartyQueueRow>(engine.size + asked.size)
        for (row in engine) {
            if (!seen.add(row.uri)) continue
            out += row.copy(guestName = row.guestName ?: byUri[row.uri]?.guestName)
        }
        for (track in asked) {
            if (!seen.add(track.uri)) continue
            out += PartyQueueRow(track.uri, track.title, track.artist, track.cover, track.guestName)
        }
        return out
    }
}
