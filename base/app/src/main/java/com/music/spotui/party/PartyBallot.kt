/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

/**
 * Upvotes on the queue: each guest may vote once per song, and a vote is theirs to take back.
 * Every count here is a plain read of the map, so the host's screen, the guests' page and the
 * ordering rule all see the same arithmetic.
 */
internal class PartyBallot {
    /** Song uri to the guests who voted for it, in the order they voted. */
    private val bySong = HashMap<String, MutableSet<String>>()

    /** Sets [guestId]'s vote for [uri] and returns the song's votes after it. */
    fun set(guestId: String, uri: String, on: Boolean): Int {
        val voters = bySong.getOrPut(uri) { LinkedHashSet() }
        if (on) voters += guestId else voters -= guestId
        val count = voters.size
        if (count == 0) bySong.remove(uri)
        return count
    }

    /** A tap on the vote button: on, or off when that guest already voted for the song. */
    fun toggle(guestId: String, uri: String): Int = set(guestId, uri, !voted(guestId, uri))

    fun voted(guestId: String, uri: String): Boolean = bySong[uri]?.contains(guestId) == true

    fun count(uri: String): Int = bySong[uri]?.size ?: 0

    fun counts(): Map<String, Int> = bySong.entries.associate { it.key to it.value.size }

    fun voters(uri: String): Set<String> = bySong[uri]?.toSet() ?: emptySet()

    /** A guest who left or was removed takes their votes with them. */
    fun forget(guestId: String) {
        val it = bySong.entries.iterator()
        while (it.hasNext()) {
            val voters = it.next().value
            voters -= guestId
            if (voters.isEmpty()) it.remove()
        }
    }

    /** Only the votes of the guests still in the room: a phone gone for good cannot keep a song up. */
    fun retain(guestIds: Set<String>) {
        val it = bySong.entries.iterator()
        while (it.hasNext()) {
            val voters = it.next().value
            voters.retainAll(guestIds)
            if (voters.isEmpty()) it.remove()
        }
    }

    fun clearSong(uri: String) { bySong.remove(uri) }

    fun clear() = bySong.clear()
}

/** One song moved to sit right after another, which is what the player's queue can do. */
internal data class PartyMove(val uri: String, val after: String)

/**
 * The queue's order: the room's votes first, then the order the songs were asked for, so two songs
 * with the same votes keep the one added first ahead of the other. Nothing here reads the network:
 * the host applies [plan] to the player's queue and the tests pin the rule down on its own.
 */
internal object PartyRanking {
    /** [added] in the order the guests asked for it, ranked by [votes] (missing: none). */
    fun rank(added: List<String>, votes: Map<String, Int>): List<String> =
        added.withIndex()
            .sortedWith(compareByDescending<IndexedValue<String>> { votes[it.value] ?: 0 }.thenBy { it.index })
            .map { it.value }

    /**
     * The moves that take [current] to [want] among the songs both hold: each move brings a song
     * right after the one it should follow, front to back, so applying them in order settles the
     * queue. Songs in [current] but not in [want] are never touched.
     */
    fun plan(current: List<String>, want: List<String>): List<PartyMove> {
        val order = current.toMutableList()
        val wanted = want.filter { it in order }
        val moves = ArrayList<PartyMove>()
        for (i in 1 until wanted.size) {
            val uri = wanted[i]
            val after = wanted[i - 1]
            val at = order.indexOf(uri)
            val target = order.indexOf(after)
            if (at < target) {
                order.removeAt(at)
                order.add(order.indexOf(after) + 1, uri)
                moves += PartyMove(uri, after)
            }
        }
        return moves
    }
}
