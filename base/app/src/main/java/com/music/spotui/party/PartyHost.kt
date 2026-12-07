/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.data.api.Response
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.entity.SearchResults
import com.music.spotui.data.preferences.PartyPref
import com.music.spotui.di.Graph
import com.music.spotui.di.SongPlayer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

/** One guest as the host screen lists them. */
internal data class PartyGuestView(val id: String, val name: String)

/** What came of a guest's request; the server turns it into the page's answer. */
internal sealed interface PartyOutcome {
    data class Done(val message: String) : PartyOutcome
    data class Refused(val message: String) : PartyOutcome
}

/**
 * The party on this TV: the room, its guests, what they asked for, and the one server they talk
 * to. It runs only while the party screen is open ([start] / [stop] are called from it), and every
 * guest action goes through the player's own queue ([SongPlayer]), so a party never writes
 * anything to the Spotify account the host did not ask for.
 *
 * State is Compose state so the stage redraws as guests join and vote; the server calls in from
 * its own threads, and the reads it makes ([rows], [stateJson]) are plain snapshot reads.
 */
internal object PartyHost {
    const val COOKIE = "spotui_party"
    const val DEFAULT_PORT = 8765
    private const val GUEST_TTL_MS = 5 * 60_000L
    private const val CACHE = 200

    var running by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** The URL the QR code carries, or null until the server is listening. */
    var joinUrl by mutableStateOf<String?>(null)
        private set
    var port by mutableIntStateOf(DEFAULT_PORT)
        private set
    var code by mutableStateOf("")
        private set
    var guests by mutableStateOf<List<PartyGuestView>>(emptyList())
        private set
    var skipVotes by mutableIntStateOf(0)
        private set
    var skipNeeded by mutableIntStateOf(1)
        private set
    /** A skip the room agreed on, waiting for the host's yes. */
    var skipWaiting by mutableStateOf(false)
        private set
    var trustGuests by mutableStateOf(PartyPref.trust)
        private set
    /** The host closed the queue: guests can vote but not add or move songs. */
    var locked by mutableStateOf(false)
        private set
    /** The queue plays in the room's order: the most voted song next. */
    var autoOrder by mutableStateOf(PartyPref.autoOrder)
        private set
    /** Bumped on every join, request or skip: the stage reads it to leave its idle state. */
    var activity by mutableLongStateOf(0L)
        private set

    private var session: PartySession? = null
    private var server: PartyServer? = null
    private val queue = PartyQueue()
    private val ballot = PartyBallot()
    private val votes = PartySkipVotes()
    private val limiter = PartyRateLimiter(limit = 5, windowMs = 10_000L)
    // Votes are a tap each: generous, but a script still cannot draw the room's whole count.
    private val voteLimiter = PartyRateLimiter(limit = 20, windowMs = 10_000L)
    private val searchLimiter = PartyRateLimiter(limit = 20, windowMs = 10_000L)
    // The page reads the state every two seconds: generous, but still a ceiling.
    private val stateLimiter = PartyRateLimiter(limit = 60, windowMs = 10_000L)
    private val joinLimiter = PartyRateLimiter(limit = 6, windowMs = 60_000L)
    private val known = object : LinkedHashMap<String, SongsModel>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SongsModel>?) = size > CACHE
    }
    private var lastTrack = ""

    @Synchronized
    fun start(wantedPort: Int) {
        if (server != null) return
        val address = PartyNet.lanAddress()
        if (address == null) {
            error = "no-network"
            return
        }
        val s = PartySession.create(SecureRandom())
        val bound = PartyServer(this, s)
            .also { it.listen(address, wantedPort) }
        session = s
        server = bound
        port = bound.port
        code = s.code
        joinUrl = PartyJoin.url(PartyNet.host(address), bound.port, s.code)
        skipWaiting = false
        votes.clear()
        ballot.clear()
        queue.clear()
        locked = false
        autoOrder = PartyPref.autoOrder
        guests = emptyList()
        error = null
        running = true
        bump()
    }

    @Synchronized
    fun stop() {
        server?.stop()
        server = null
        session = null
        running = false
        joinUrl = null
        code = ""
        guests = emptyList()
        skipVotes = 0
        skipWaiting = false
        votes.clear()
        ballot.clear()
        queue.clear()
        locked = false
        limiter.clear()
        voteLimiter.clear()
        searchLimiter.clear()
        stateLimiter.clear()
        joinLimiter.clear()
    }

    fun setTrust(on: Boolean) {
        trustGuests = on
        PartyPref.setTrust(Graph.app, on)
        if (on && skipVotes > 0 && skipVotes >= skipNeeded) acceptSkip()
    }

    // ── From the server ───────────────────────────────────────────────────────────────────────

    fun join(requestedCode: String, name: String?, peer: String, now: Long): PartyGuest? {
        val s = session ?: return null
        if (!PartyCode.same(requestedCode.trim(), s.code)) return null
        if (!joinLimiter.allow(peer, now)) return null
        val guest = s.join(name, now)
        publish()
        bump()
        return guest
    }

    fun guest(id: String?, now: Long): PartyGuest? = session?.also { it.prune(now, GUEST_TTL_MS) }
        ?.guest(id)?.also { session?.touch(it.id, now) }

    fun allowed(guest: PartyGuest, now: Long): Boolean = limiter.allow(guest.id, now)

    fun voteAllowed(guest: PartyGuest, now: Long): Boolean = voteLimiter.allow(guest.id, now)

    fun searchAllowed(guest: PartyGuest, now: Long): Boolean = searchLimiter.allow(guest.id, now)

    fun stateAllowed(guest: PartyGuest, now: Long): Boolean = stateLimiter.allow(guest.id, now)

    fun retryAfter(guest: PartyGuest, now: Long): Long = limiter.retryAfterMs(guest.id, now)

    /** Spotify's songs matching [query], also kept so a guest's later "add" names a song the server knows. */
    fun search(query: String): List<PartyTrack> {
        val text = query.trim().take(80)
        if (text.isEmpty()) return emptyList()
        val results: SearchResults = runBlocking {
            runCatching { Graph.api.searchEverything(text).first { it !is Response.Loading } }.getOrNull()
                ?.let { (it as? Response.Success)?.data }
        } ?: return emptyList()
        val tracks = results.songs.filter { it.spotifyTrackId.isNotBlank() && it.playable }.take(20)
        synchronized(known) { tracks.forEach { known["spotify:track:${it.spotifyTrackId}"] = it } }
        return tracks.map { it.toPartyTrack(null) }
    }

    fun add(guest: PartyGuest, uri: String, next: Boolean, now: Long): PartyOutcome {
        if (locked) return PartyOutcome.Refused("The host locked the queue.")
        val song = synchronized(known) { known[uri] } ?: return PartyOutcome.Refused("That song is not in a search any more.")
        if (!song.playable || song.spotifyTrackId.isBlank()) return PartyOutcome.Refused("Spotify cannot play that song.")
        when (queue.add(song.toPartyTrack(guest.name))) {
            PartyAddResult.DUPLICATE -> return PartyOutcome.Refused("Already in the queue.")
            PartyAddResult.FULL -> return PartyOutcome.Refused("The queue is full. Let something play first.")
            else -> Unit
        }
        SongPlayer.queueSongs(listOf(song), next) { }
        publish()
        bump()
        return PartyOutcome.Done(if (next) "Up next: ${song.title}" else "Queued: ${song.title}")
    }

    /** A guest upvotes [uri] (or takes the vote back); null [on] is a tap on the same button. */
    fun upvote(guest: PartyGuest, uri: String, on: Boolean?): PartyOutcome {
        if (!queue.contains(uri)) return PartyOutcome.Refused("Only songs in the party queue can be voted for.")
        val count = if (on == null) ballot.toggle(guest.id, uri) else ballot.set(guest.id, uri, on)
        if (autoOrder) applyOrder()
        bump()
        return PartyOutcome.Done(if (count == 1) "1 vote" else "$count votes")
    }

    fun voteSkip(guest: PartyGuest): PartyOutcome {
        val s = session ?: return PartyOutcome.Refused("The party is closed.")
        votes.vote(guest.id, System.currentTimeMillis())
        skipVotes = votes.count()
        skipNeeded = votes.needed(s.size())
        bump()
        return when {
            trustGuests && skipVotes >= skipNeeded -> { acceptSkip(); PartyOutcome.Done("Skipped") }
            skipVotes >= skipNeeded -> { skipWaiting = true; PartyOutcome.Done("The host will decide") }
            else -> PartyOutcome.Done("${skipVotes} of ${skipNeeded} votes")
        }
    }

    /** A guest moves [uri] to [index] among the queue's rows the player already has. */
    fun reorder(guest: PartyGuest, uri: String, index: Int): PartyOutcome {
        if (locked) return PartyOutcome.Refused("The host locked the queue.")
        if (autoOrder) return PartyOutcome.Refused("The order follows the votes: vote a song up instead.")
        if (!queue.contains(uri)) return PartyOutcome.Refused("Only songs the party asked for can be moved.")
        val rows = SongPlayer.engineQueue.value.queued
        val item = rows.firstOrNull { it.uri == uri } ?: return PartyOutcome.Refused("Spotify has not queued that song yet.")
        val target = rows.getOrNull(index.coerceIn(0, rows.lastIndex.coerceAtLeast(0))) ?: return PartyOutcome.Refused("Nothing to move it to.")
        if (target.uri == uri) return PartyOutcome.Done("Already there")
        SongPlayer.reorder(item, target, after = false)
        bump()
        return PartyOutcome.Done("Moved")
    }

    // ── From the host screen ──────────────────────────────────────────────────────────────────

    fun kick(id: String) {
        session?.kick(id)
        ballot.forget(id)
        limiter.forget(id)
        publish()
    }

    fun clearQueue() {
        queue.clear()
        ballot.clear()
        SongPlayer.clearQueue()
        bump()
    }

    fun approveSkip() = acceptSkip()

    fun lockQueue(on: Boolean) {
        locked = on
        bump()
    }

    fun orderByVotes(on: Boolean) {
        autoOrder = on
        PartyPref.setAutoOrder(Graph.app, on)
        if (on) applyOrder()
        bump()
    }

    /** Every vote off every song: a fresh start that leaves the songs where they are. */
    fun clearVotes() {
        ballot.clear()
        bump()
    }

    /** The host's own skip, whatever the room asked. */
    fun skipNow() = acceptSkip()

    fun denySkip() {
        votes.clear()
        skipVotes = 0
        skipWaiting = false
        skipNeeded = votes.needed(session?.size() ?: 1)
    }

    private fun acceptSkip() {
        votes.clear()
        skipVotes = 0
        skipWaiting = false
        SongPlayer.next(by = "party")
        bump()
    }

    // ── What the stage and the page read ─────────────────────────────────────────────────────

    /** The queue as the strip shows it: the player's own order, guest rows marked, nothing twice. */
    fun rows(limit: Int = 12): List<PartyQueueRow> {
        val engine = SongPlayer.engineQueue.value.queued.map {
            PartyQueueRow(it.uri, it.song.title, it.song.singer, it.song.coverUri, null)
        }
        val counts = ballot.counts()
        return queue.merge(engine).take(limit).map { it.copy(votes = counts[it.uri] ?: 0) }
    }

    fun stateJson(viewer: String?): String {
        val s = session
        val song = Graph.currentSongState
        val now = System.currentTimeMillis()
        resetWhenTrackChanges()
        val next = JSONArray()
        val me = viewer?.let { id -> s?.guest(id) }
        rows(20).forEach { r ->
            next.put(JSONObject()
                .put("uri", r.uri).put("title", r.title).put("artist", r.artist).put("cover", r.cover)
                .put("guest", r.guestName ?: "")
                .put("votes", r.votes)
                .put("mine", me != null && ballot.voted(me.id, r.uri)))
        }
        return JSONObject()
            .put("code", s?.code ?: "")
            .put("joined", me != null)
            .put("me", JSONObject().put("name", me?.name ?: ""))
            .put("now", JSONObject()
                .put("title", song.title.value).put("artist", song.singer.value).put("cover", song.coverUri.value)
                .put("playing", song.playingState.value)
                .put("positionMs", SongPlayer.getCurrentPosition().coerceAtLeast(0L))
                .put("durationMs", SongPlayer.getDuration().coerceAtLeast(0L)))
            .put("next", next)
            .put("guests", s?.size() ?: 0)
            .put("locked", locked)
            .put("auto", autoOrder)
            .put("skip", JSONObject()
                .put("votes", votes.count())
                .put("needed", votes.needed(s?.size() ?: 1))
                .put("mine", me != null && me.id in votes.voters())
                .put("trust", trustGuests))
            .put("nowMs", now)
            .toString()
    }

    /** A skip of the old song must not carry into the new one. */
    private fun resetWhenTrackChanges() {
        val uri = SongPlayer.nowPlaying.value.uri
        if (uri != lastTrack) {
            lastTrack = uri
            if (votes.count() > 0) { votes.clear(); skipVotes = 0; skipWaiting = false }
            skipNeeded = votes.needed(session?.size() ?: 1)
            applyOrder()
        }
    }

    private fun publish() {
        val s = session ?: return
        val room = s.all()
        ballot.retain(room.mapTo(HashSet()) { it.id })
        guests = room.map { PartyGuestView(it.id, it.name) }
        skipNeeded = votes.needed(s.size())
    }

    /**
     * Puts the party's songs in the room's order, when the host lets the votes decide: the
     * player's queue is asked to move each song that is out of place, one after the other.
     */
    private fun applyOrder() {
        if (!autoOrder) return
        val engine = SongPlayer.engineQueue.value.queued.filter { queue.contains(it.uri) }
        if (engine.size < 2) return
        val want = PartyRanking.rank(queue.snapshot().map { it.uri }, ballot.counts())
        val plan = PartyRanking.plan(engine.map { it.uri }, want)
        if (plan.isEmpty()) return
        val byUri = engine.associateBy { it.uri }
        for (move in plan) {
            val item = byUri[move.uri] ?: continue
            val target = byUri[move.after] ?: continue
            SongPlayer.reorder(item, target, after = true)
        }
    }

    private fun bump() {
        activity = System.currentTimeMillis()
        publish()
    }

    private fun SongsModel.toPartyTrack(guest: String?) =
        PartyTrack(uri = "spotify:track:$spotifyTrackId", title = title, artist = singer, cover = coverUri, guestName = guest ?: "")
}
