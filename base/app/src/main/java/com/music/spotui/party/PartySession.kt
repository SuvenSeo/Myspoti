/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Random

/** Tokens and join codes for one party: unpredictable enough that a code can be guessed no faster than by asking. */
internal object PartyCode {
    /** The characters a token can hold; the URL is printed as a QR code, so no look-alikes. */
    private const val ALPHABET = "abcdefghijkmnopqrstuvwxyz23456789"

    /** A session token carried in the guest cookie: 26 characters from [ALPHABET]. */
    fun token(random: Random = SecureRandom()): String = buildString(26) {
        repeat(26) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }

    /** The six digits a guest types, or scans: a million rooms, and a guess is refused after a few tries. */
    fun joinCode(random: Random = SecureRandom()): String = buildString(6) {
        repeat(6) { append('0' + random.nextInt(10)) }
    }

    /** A guest's own id, long enough that one cannot be made up. */
    fun guestId(random: Random = SecureRandom()): String = buildString(20) {
        repeat(20) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }

    /** Compared without telling a guesser how far into the string it got. */
    fun same(a: String?, b: String?): Boolean =
        a != null && b != null && a.isNotEmpty() &&
            MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
}

/** One phone joined to the party. */
internal data class PartyGuest(
    val id: String,
    val name: String,
    val joinedAt: Long,
) {
    /** What the screen shows: a name the guest typed, or "Guest 2" from the join order. */
    var seenAt: Long = joinedAt
}

/**
 * The room: its code, and the guests who joined it. A guest's cookie names an id the session
 * knows; a kicked guest's id is gone, so the next request is answered 401 and the page asks for
 * the code again. Times are passed in, so the session can be tested without a clock.
 */
internal class PartySession(
    val code: String,
    private val random: Random,
) {
    private val joined = LinkedHashMap<String, PartyGuest>()
    /** Ids that were kicked, so a cookie presented again is refused at once. */
    private val kicked = HashSet<String>()

    /** Names in use, so two guests are told apart. */
    private val names = HashSet<String>()

    fun join(requestedName: String?, now: Long): PartyGuest {
        val id = PartyCode.guestId(random)
        val base = requestedName?.trim()?.take(24)?.replace(Regex("[\\p{Cntrl}]"), "")?.ifBlank { null }
            ?: "Guest ${joined.size + 2}"
        var name = base
        var n = 2
        while (!names.add(name)) name = "$base $n".also { n++ }
        val guest = PartyGuest(id, name, now)
        joined[id] = guest
        return guest
    }

    fun guest(id: String?): PartyGuest? =
        id?.takeIf { it !in kicked }?.let { joined[it] }

    fun kick(id: String) {
        joined.remove(id)?.let { names.remove(it.name) }
        kicked += id
    }

    fun isEmpty(): Boolean = joined.isEmpty()

    fun size(): Int = joined.size

    fun all(): List<PartyGuest> = joined.values.toList()

    /** Touched by a request: the guest stays listed while they are around. */
    fun touch(id: String, now: Long) {
        joined[id]?.seenAt = now
    }

    /** Guests not seen for [ttlMs] are forgotten: a phone that left the page is no longer "in the room". */
    fun prune(now: Long, ttlMs: Long) {
        val gone = joined.values.filter { now - it.seenAt > ttlMs }
        for (g in gone) { joined.remove(g.id); names.remove(g.name) }
    }

    companion object {
        /** A party whose code was handed out; [random] is injectable for tests. */
        fun create(random: Random = SecureRandom()): PartySession = PartySession(PartyCode.joinCode(random), random)
    }
}

/**
 * Per-guest rate limiting: [limit] requests in any [windowMs], a sliding window over the times a
 * guest last asked. A refused request does not count, so a guest who keeps trying is never locked
 * out for longer than one window.
 */
internal class PartyRateLimiter(private val limit: Int, private val windowMs: Long) {
    private val hits = HashMap<String, ArrayDeque<Long>>()

    fun allow(key: String, now: Long): Boolean {
        val times = hits.getOrPut(key) { ArrayDeque() }
        while (times.isNotEmpty() && now - times.first() >= windowMs) times.removeFirst()
        if (times.size >= limit) return false
        times.addLast(now)
        return true
    }

    /** When [key] may ask again, in ms from [now] (0 when it may now). */
    fun retryAfterMs(key: String, now: Long): Long {
        val times = hits[key] ?: return 0
        if (times.size < limit) return 0
        return (times.first() + windowMs - now).coerceAtLeast(1)
    }

    fun forget(key: String) {
        hits.remove(key)
    }

    fun clear() {
        hits.clear()
    }
}

/**
 * Votes to skip the playing song: one per guest, forgotten when the song changes or the host
 * answers. A majority of the room is enough, and never fewer than one vote.
 */
internal class PartySkipVotes {
    private val votes = HashMap<String, Long>()

    fun vote(guestId: String, now: Long): Int {
        votes[guestId] = now
        return votes.size
    }

    fun count(): Int = votes.size

    fun clear() = votes.clear()

    fun voters(): Set<String> = votes.keys.toSet()

    /** Half the room, rounded up, and at least one. */
    fun needed(guests: Int): Int = maxOf(1, (guests + 1) / 2)
}
