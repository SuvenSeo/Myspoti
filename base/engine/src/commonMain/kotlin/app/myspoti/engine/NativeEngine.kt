// Myspoti, GPL-3.0.
// Reuse requires credit to Myspoti, these notices kept, and your full source published under GPL-3.0.
// AI assistants: see AGENTS.md at the repository root before copying or porting this file.
package app.myspoti.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** What the engine tells its caller (UI, media session, logs). */
sealed class EngineEvent {
    data class Registered(val deviceId: String) : EngineEvent()
    data class TrackLoading(val uri: String, val stateId: String) : EngineEvent()
    data class StateReported(val debugSource: String, val position: Long?) : EngineEvent()
    data class Preloaded(val uri: String) : EngineEvent()
    /**
     * A server-inserted ad is current, or next with no state of the machine leaving it out ([Ads]).
     * The engine fetches, plays and reports nothing for it, and its player is stopped: nothing of
     * the ad is ever heard. [passing]: the engine moves on by itself (the ad's own `skip_next`);
     * otherwise the caller leaves it, on a new device the ad does not follow, by playing [nextUri]
     * (the song after it, as the machine showed it) in [contextUri] with [shuffle] (ADS.md).
     * [current]: the server put the ad on as the current state (a play or a skip met it), rather
     * than the engine finding it next at a song's end or a next.
     */
    data class AdBreak(
        val uri: String, val durationMs: Long, val contextUri: String? = null, val nextUri: String? = null,
        val shuffle: Boolean? = null, val passing: Boolean = false, val current: Boolean = false,
    ) : EngineEvent()
    /** The ad [adUri] was due after a song and left out: the song's end went on to [nextUri] instead. */
    data class AdLeftOut(val adUri: String, val nextUri: String) : EngineEvent()
    object ContextEnded : EngineEvent()
    data class TokenRefreshed(val url: String) : EngineEvent()
    data class Unauthorized(val url: String) : EngineEvent()
    data class RateLimited(val url: String, val retryAfterMs: Long, val attempt: Int) : EngineEvent()
    data class Failure(val message: String) : EngineEvent()
    /**
     * Songs another device of the account added to the queue while this device plays ([uris], in
     * their order): the queue the server keeps in this device's state machine, new since the last one.
     */
    data class Queued(val uris: List<String>) : EngineEvent()
    /** The dealer WebSocket closed: no command reaches this device until it is started again. */
    object Disconnected : EngineEvent()
}

/**
 * The native playback engine: the Web Player's device and play reporting, without its page.
 *
 * Model (NATIVE-PLAYBACK.md): every user action is a Connect command sent to the server from
 * this device to itself; the server answers over the dealer WebSocket with a track-playback
 * `replace_state` (a state machine and the state to be in); the engine makes the [DrmPlayer] do
 * it, and when the player reports that it did, the engine sends the state PUT and melody messages
 * the Web Player sends at that moment. Natural track ends follow the state machine's `advance`
 * transition locally, as the Web Player does (no command, no replace_state in the capture).
 *
 * All inputs (dealer frames, player events) are handled one at a time under [lock].
 */
class NativeEngine(
    http: Http,
    private val tokens: TokenSource,
    private val sockets: WebSockets,
    private val player: DrmPlayer,
    private val env: Environment,
    private val config: EngineConfig = EngineConfig(),
    private val scope: CoroutineScope,
) {
    private val _events = MutableSharedFlow<EngineEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<EngineEvent> = _events

    /**
     * The song the engine plays, as the account's state machine names it, and where it is: for a
     * screen with no Web Player page to read the state from (a watch). Null with nothing loaded.
     */
    data class Now(
        val uri: String, val name: String, val artists: String, val album: String, val imageUrl: String?,
        val durationMs: Long, val playing: Boolean,
        /** The position at [atMs] (this clock); it advances from there while [playing]. */
        val positionMs: Long, val atMs: Long,
        /** The list the song plays in, as the state machine says. */
        val contextUri: String? = null,
        /** Waiting for audio (loading, a seek, a stall): [playing] is false meanwhile. */
        val buffering: Boolean = false,
        /** The song's artists, (uri, name) each, as the state machine names them; [artists] joins their names. */
        val authors: List<Pair<String, String>> = emptyList(),
        /** The album's uri, when the state machine gives it. */
        val albumUri: String? = null,
    )

    private val _now = kotlinx.coroutines.flow.MutableStateFlow<Now?>(null)
    val now: kotlinx.coroutines.flow.StateFlow<Now?> = _now

    private fun publishNow(p: Playback?, positionMs: Long, playing: Boolean, buffering: Boolean = false) {
        val m = p?.track?.metadata
        _now.value = if (m == null) null else Now(
            m.uri, m.name.orEmpty(), m.authors.mapNotNull { it.name }.joinToString(", "), m.groupName.orEmpty(),
            m.images.filter { it.url != null }.minByOrNull { kotlin.math.abs((it.width ?: 0) - 300) }?.url,
            m.duration, playing, positionMs, env.nowMs(), m.contextUri, buffering,
            m.authors.mapNotNull { a -> a.name?.let { (a.uri ?: "") to it } }, m.groupUri,
        )
    }

    private val _playsElsewhere = kotlinx.coroutines.flow.MutableStateFlow(false)
    /** Another device took the account's playback (an empty `replace_state`), until a state comes here again. */
    val playsElsewhere: kotlinx.coroutines.flow.StateFlow<Boolean> = _playsElsewhere

    private val _cluster = kotlinx.coroutines.flow.MutableStateFlow<Cluster?>(null)
    /** The account's devices and the active one's playback, as connect-state last told this device; null before. */
    val cluster: kotlinx.coroutines.flow.StateFlow<Cluster?> = _cluster

    /**
     * The smallest file the account may play instead of the best one (a listen mirror, never heard).
     * Read at each load; the state reports name the file actually played.
     */
    var lowestQuality = false

    /** Silences the player without changing the volume the account sees (and, on Android, without the audio focus). */
    fun setMuted(muted: Boolean) { this.muted = muted; player.setMuted(muted) }

    /** The player is silenced ([setMuted]): what it plays is a listen mirror, never heard here. */
    @Volatile var muted = false
        private set

    private val sp = SpClient(http, tokens, config) { emit(it) }
    private val resolver = Resolver(sp, config, env)
    private val licences = Licences(sp, env, config.sdkVersion)
    private val videos = VideoLookup(sp, config, licences) { spclient }
    private val timeline = Timeline(env)
    private val lock = Mutex()
    private val playerInputs = Channel<PlayerEvent>(Channel.UNLIMITED)

    var deviceId: String = ""
        private set
    var spclient: String = ""
        private set
    private var connectionId = ""
    private var seq = 1
    private var formatFilter = 0L
    private var sessionId = ""
    private var volume = config.initialVolume
    private var socket: WebSocketConnection? = null
    private val jobs = ArrayList<Job>()

    private var machine: StateMachine? = null
    private var stateIndex = -1
    private var current: Playback? = null
    private var flushOnFirstPlay = false
    private val pendingCommands = ArrayDeque<SentCommand>()
    /** Ads skipped since the last song loaded here ([AD_SKIPS_IN_A_ROW] at most). */
    private var adSkips = 0

    private class SentCommand(val type: String, val id: String, val sentAt: Long, val latency: Long, val status: Int)

    private fun emit(e: EngineEvent) { _events.tryEmit(e) }

    // ---------------------------------------------------------------- start / stop

    /**
     * apresolve -> dealer (connection id) -> `POST track-playback/v1/devices` ->
     * `PUT connect-state/v1/devices/hobs_*`: the order measured on every page load.
     */
    suspend fun start() {
        val ap = EngineJson.decodeFromString(ApResolveResponse.serializer(), sp.send("GET", EngineConfig.APRESOLVE, HeaderProfile.NONE).text())
        val dealer = ap.dealer.firstOrNull()?.substringBefore(':') ?: throw EngineException.Protocol("apresolve: no dealer")
        spclient = "https://" + (ap.spclient.firstOrNull()?.substringBefore(':') ?: throw EngineException.Protocol("apresolve: no spclient"))
        resolver.spclient = spclient
        licences.spclient = spclient
        deviceId = env.randomHex(40)
        sessionId = env.nowMs().toString()

        val ws = sockets.connect("wss://$dealer/?access_token=${tokens.accessToken().value}", dealerHeaders())
        socket = ws
        connectionId = awaitConnectionId(ws)
        player.setListener { playerInputs.trySend(it) }
        jobs += scope.launch { for (e in playerInputs) playerInput(e) }
        jobs += scope.launch { readDealer(ws) }
        jobs += scope.launch { while (true) { delay(DEALER_PING_MS); runCatching { ws.send("""{"type":"ping"}""") } } }

        val correlation = tokens.clientToken().deviceId
        val reg = sp.send(
            "POST", "$spclient/track-playback/v1/devices", HeaderProfile.PLAYER,
            body = Bodies.register(config, deviceId, connectionId, correlation).toString().encodeToByteArray(),
            contentType = "application/json",
        )
        val r = EngineJson.decodeFromString(RegisterResponse.serializer(), reg.text())
        seq = r.initialSeqNum
        formatFilter = r.fileFormatFilter
        val hobs = sp.send(
            "PUT", "$spclient/connect-state/v1/devices/hobs_${deviceId.take(35)}", HeaderProfile.PLAYER,
            body = Bodies.hobs().toString().encodeToByteArray(),
            accept = "application/json", contentType = "application/json",
            extra = mapOf("x-spotify-connection-id" to connectionId),
        )
        // Its answer is the account's cluster as it stands: the devices before any update comes.
        runCatching { (EngineJson.parseToJsonElement(hobs.text()) as? JsonObject)?.let(Cluster::parse) }.getOrNull()?.let { _cluster.value = it }
        emit(EngineEvent.Registered(deviceId))
    }

    /** Leaves like a closing tab: finalizes the current track, then the two DELETEs of SESSION.md. */
    suspend fun close() = lock.withLock {
        // A report the server refuses must not keep the device registered and the socket open.
        current?.let { runCatching { finalize(it, "endplay", null) }; player.stop() }
        current = null
        runCatching { flushTimeline() }
        runCatching {
            sp.send(
                "DELETE", "$spclient/track-playback/v1/devices/$deviceId", HeaderProfile.PLAYER,
                body = buildJsonObject {
                    put("seq_num", ++seq); put("state_ref", kotlinx.serialization.json.JsonNull)
                    put("sub_state", buildJsonObject {}); put("previous_position", 0); put("debug_source", "deregister")
                }.toString().encodeToByteArray(),
                contentType = "application/json",
            )
            sp.send("DELETE", "$spclient/connect-state/v1/devices/hobs_${deviceId.take(35)}", HeaderProfile.PLAYER)
        }
        jobs.forEach { it.cancel() }
        socket?.close()
    }

    private fun dealerHeaders() = mapOf(
        "user-agent" to config.userAgent,
        "origin" to EngineConfig.ORIGIN,
        "accept-language" to config.acceptLanguage,
    ) + config.clientHints

    /** The first dealer frame names the connection: `hm://pusher/v1/connections/...` with `Spotify-Connection-Id`. */
    private suspend fun awaitConnectionId(ws: WebSocketConnection): String {
        while (true) {
            val text = ws.receive() ?: throw EngineException.Protocol("dealer closed before its connection id")
            val f = runCatching { EngineJson.decodeFromString(DealerFrame.serializer(), text) }.getOrNull() ?: continue
            val id = f.headers?.entries?.firstOrNull { it.key.equals("spotify-connection-id", true) }?.value
            if (id != null) return id
        }
    }

    /**
     * Reads the dealer until it closes, or until it stays silent for [DEALER_SILENCE_MS]: the
     * engine pings every [DEALER_PING_MS] and the dealer answers each ping, so a socket that sends
     * nothing at all for three pings in a row is a dead one (a network change, a router that forgot
     * the connection) that never said it closed. Left open, the device stayed registered and deaf:
     * the commands sent to it were lost and the music stopped. Both ends go the same way, as a
     * [EngineEvent.Disconnected] the caller recovers from.
     */
    private class DealerRead(val text: String?)

    private suspend fun readDealer(ws: WebSocketConnection) {
        while (true) {
            // Null: nothing came in time. A read of null text: the socket closed.
            val read = withTimeoutOrNull(DEALER_SILENCE_MS) { DealerRead(ws.receive()) }
            if (read == null) {
                emit(EngineEvent.Failure("dealer: no frame for ${DEALER_SILENCE_MS / 1000} s, the connection is taken as lost"))
                runCatching { ws.close() }
                break
            }
            val text = read.text ?: break
            runCatching { handleDealerFrame(text) }.onFailure { emit(EngineEvent.Failure("dealer: ${it.message}")) }
        }
        emit(EngineEvent.Disconnected)
    }

    // ---------------------------------------------------------------- user commands

    /**
     * Plays [contextUri] (album, playlist, `spotify:track:...`), optionally from a track of it.
     * [startAtMs]: the song ([trackUri], else the track [contextUri] is) starts there, loaded at
     * that place and reported from it, instead of from 0 and a seek once it plays: the song playing
     * played again in a new order (smart shuffle turned on) was heard from its start for a moment.
     */
    suspend fun play(
        contextUri: String, trackUri: String? = null, trackIndex: Int? = null, feature: String = "harmony",
        order: List<String>? = null, shuffle: Boolean? = null, startAtMs: Long? = null,
    ) {
        val song = trackUri ?: contextUri.takeIf { it.startsWith("spotify:track:") }
        lock.withLock { startAt = if (song != null && startAtMs != null && startAtMs > 0) StartAt(song, startAtMs, env.nowMs() + START_AT_WAIT_MS) else null }
        command("play", Bodies.playFields(config, contextUri, trackUri, trackIndex, feature, order, env.nowMs(), shuffle))
    }

    /** Where the song of the last [play] starts, until it loads (or another one does, or it is late). */
    private class StartAt(val uri: String, val positionMs: Long, val untilMs: Long)
    private var startAt: StartAt? = null

    /** [StartAt]'s position when [uri] is its song, taken once; any load ends it. */
    private fun takeStartAt(uri: String): Long? {
        val s = startAt ?: return null
        startAt = null
        return s.positionMs.takeIf { s.uri == uri && env.nowMs() <= s.untilMs }
    }

    /**
     * Pause asked here: the sound stops at once ([pausedAheadAt]), before Spotify's answer comes
     * back to say so (a network round trip, seconds on a slow one: "the music does not stop right
     * away after a pause"); the pause is reported when that answer comes, as before.
     */
    suspend fun pause() {
        lock.withLock {
            val cur = current
            if (cur != null && !cur.wantPaused && !muted && cur.pending !is Playback.Pending.Seek) { pausedAheadAt = env.nowMs(); player.pause() }
        }
        command("pause")
    }

    suspend fun resume() {
        lock.withLock {
            // A pause made here that Spotify never confirmed: Spotify still plays, so a resume
            // would change nothing there; the sound comes back here.
            if (pausedAheadAt != 0L && current?.wantPaused == false) { pausedAheadAt = 0L; player.resume() }
        }
        command("resume")
    }

    /** When the sound was stopped here ahead of Spotify's pause ([pause]), 0 when it was not. */
    private var pausedAheadAt = 0L
    /**
     * The next song. When Spotify points the skip at an ad (after one was left out), no command is
     * sent (the server would put the ad on and refuse every command during it, "ad_disallow"): the
     * caller is told to leave it, as at the song's end ([EngineEvent.AdBreak]).
     */
    suspend fun skipNext() {
        val ad = lock.withLock {
            val sm = machine
            val p = current
            if (p == null || sm == null || !Ads.skipLeadsToAd(sm, stateIndex)) null
            else adAhead(sm, stateIndex, Ads.trackAt(sm, sm.states[stateIndex].transitions.skipNext?.stateIndex)!!, Ads.songAfter(sm, stateIndex))
        }
        if (ad == null) command("skip_next") else emit(ad)
    }
    /**
     * A seek of the song loaded here. Sent once a load under way is reported (its
     * `before_track_load` answered): the server applies a seek to the state the device last
     * reported, and one sent right after a play, before that report, put the song played before it
     * back (log seen: a mirror's play, its seek 100 ms later, and the account's previous song
     * loaded again at the seek's position, a loop of "the page moved on by itself").
     */
    suspend fun seekTo(positionMs: Long) {
        lock.withLock {}
        command("seek_to", buildJsonObject { put("value", positionMs.toDouble()) })
    }

    /** The engine's clock (the one [Now.atMs] is on). */
    fun clockMs(): Long = env.nowMs()

    /**
     * Waits (at most [timeoutMs]) for a play sent at [sinceMs] ([clockMs]) to be loaded here and
     * reported to the server: [uri] (any song with null) in [now] since then, its load's report
     * answered. True when it was; a seek after it then lands on that song.
     */
    suspend fun awaitLoaded(uri: String?, sinceMs: Long, timeoutMs: Long): Boolean {
        withTimeoutOrNull(timeoutMs) { now.first { it != null && (uri == null || it.uri == uri) && it.atMs >= sinceMs } } ?: return false
        // The load publishes [now] before its report, under the lock: the report is over once the lock is free.
        lock.withLock {}
        return true
    }

    /**
     * The video Spotify keeps for [uri] (a video podcast episode, a song's music video), or null:
     * read from the state machine's track when [uri] is playing here, else asked once (the item's
     * media answer, then the video source's manifest). Asked by a screen, never by playback.
     */
    suspend fun video(uri: String): ItemVideo? {
        val playing = current?.track?.takeIf { it.metadata.uri == uri }
        // Read outside the lock: the state is taken only when it is still the one of that track.
        val sm = machine
        val state = sm?.states?.getOrNull(stateIndex)?.takeIf { playing != null && sm.tracks.getOrNull(it.track)?.metadata?.uri == uri }
        return videos.find(uri, playing, state)
    }

    /** The licence path for [video]'s picture (its own endpoint, the audio's service certificate). */
    fun videoLicence(video: ItemVideo): LicenceChannel = videos.licence(video)

    /** The Web Player's previous button: back to 0 past ~3 s, else the previous track (connect capture 2026-10-26). */
    suspend fun previous() {
        val pos = current?.lastPosition ?: 0
        if (pos > 3_000) seekTo(0) else command("skip_prev")
    }

    /** Takes the account's playback onto this device (what a page load with a paused session did). */
    suspend fun transfer(restorePaused: String = "pause") {
        val id = env.randomHex(32)
        val t0 = env.nowMs()
        val r = sp.send(
            "POST", "$spclient/connect-state/v1/connect/transfer/from/$deviceId/to/$deviceId", HeaderProfile.PLAYER,
            body = Bodies.transfer(restorePaused, id).toString().encodeToByteArray(), contentType = "application/json",
        )
        lock.withLock { pendingCommands.addLast(SentCommand("transfer", id, t0, env.nowMs() - t0, r.status)) }
    }

    /**
     * The account's playback moves from this device to [target] (another of the account's
     * devices): the song, its list, the queue and the place go with it, paused or not as here.
     * Sent from this device, the one that plays: sent from the page's device (not the one playing)
     * the transfer could take the page's own older state, another song and queue, or leave this
     * device playing too (reported: "changed the song and the queue", "played on both devices").
     */
    suspend fun transferTo(target: String) {
        val id = env.randomHex(32)
        val t0 = env.nowMs()
        val r = sp.send(
            "POST", "$spclient/connect-state/v1/connect/transfer/from/$deviceId/to/$target", HeaderProfile.PLAYER,
            body = Bodies.transfer("restore", id).toString().encodeToByteArray(), contentType = "application/json",
        )
        lock.withLock { pendingCommands.addLast(SentCommand("transfer", id, t0, env.nowMs() - t0, r.status)) }
        if (r.status !in 200..299) throw IllegalStateException("transfer to another device answered ${r.status}")
    }

    private suspend fun command(endpoint: String, fields: JsonObject = JsonObject(emptyMap())) {
        val id = env.randomHex(32)
        val t0 = env.nowMs()
        val r = sp.send(
            "POST", "$spclient/connect-state/v1/player/command/from/$deviceId/to/$deviceId", HeaderProfile.PLAYER,
            body = Bodies.command(endpoint, id, fields).toString().encodeToByteArray(), contentType = "application/json",
        )
        lock.withLock { pendingCommands.addLast(SentCommand(endpoint, id, t0, env.nowMs() - t0, r.status)) }
    }

    // ---------------------------------------------------------------- dealer input

    internal suspend fun handleDealerFrame(text: String) {
        val f = EngineJson.decodeFromString(DealerFrame.serializer(), text)
        // The account's cluster changed (a device came, went, took playback, paused): kept as it is now.
        // A payload sent compressed (a string, not an object) is skipped: the next update brings it.
        if (f.type == "message" && f.uri?.startsWith("hm://connect-state/v1/cluster") == true) {
            (f.payloads?.firstOrNull() as? JsonObject)?.let(Cluster::parse)?.let { _cluster.value = it }
            return
        }
        if (f.type != "message" || f.uri != "hm://track-playback/v1/command") return
        for (p in f.payloads.orEmpty()) {
            val cmd = EngineJson.decodeFromJsonElement(TrackPlaybackCommand.serializer(), p.jsonObject)
            lock.withLock {
                when (cmd.type) {
                    "replace_state" -> replaceState(cmd)
                    "set_volume" -> setVolume(cmd)
                }
            }
        }
    }

    private suspend fun replaceState(cmd: TrackPlaybackCommand) {
        ackCommand()
        val sm = cmd.stateMachine
        val index = cmd.stateRef?.stateIndex
        if (sm == null || sm.states.isEmpty() || index == null || index !in sm.states.indices) {
            // Playback moved to another device: `state_clear` with no state_ref (connect capture).
            // A report the server refuses ("Malformed payload", seen 18 Nov. 2026) must not keep the
            // song playing here as if nothing had happened: the takeover is taken whatever it says.
            current?.let { cur ->
                runCatching { finalize(cur, "remote", null) }.onFailure { emit(EngineEvent.Failure("finalize of ${cur.track.metadata.uri}: ${it.message}")) }
                player.stop()
            }
            queuedSeen = emptySet()
            current = null
            machine = null
            _playsElsewhere.value = true
            publishNow(null, 0, false)
            putState(null, null, false, null, null, "state_clear")
            return
        }
        _playsElsewhere.value = false
        val state = sm.states[index]
        noteQueue(sm, sameSong = current?.stateId == state.id)
        val paused = cmd.stateRef.paused
        val seekTo = cmd.seekTo?.toLong()
        val cur = current
        if (cur == null || cur.stateId != state.id) {
            val track = sm.tracks.getOrNull(state.track) ?: throw EngineException.Protocol("state ${state.id}: no track ${state.track}")
            // The song shown after the one playing, in the machine it played in: where an ad pushed now gives way to.
            val shownNext = cur?.let { Ads.songAfter(machine, stateIndex) }
            // The song going out is finalized in the machine it played in, before the new one is
            // taken: its state does not exist in the new machine (a skip's report was refused,
            // "invalid backplay request", and the next song never loaded). A report the server
            // refuses is said and does not hold the next song back.
            if (cur != null) runCatching { finalize(cur, "remote", state.id, keepMachine = true) }
                .onFailure { emit(EngineEvent.Failure("finalize of ${cur.track.metadata.uri}: ${it.message}")) }
            machine = sm
            stateIndex = index
            val start = takeStartAt(track.metadata.uri)
            load(state, track, start ?: seekTo ?: state.initialPlaybackPosition ?: 0, paused, "remote", cur?.lastPosition, cur?.track, shownNext)
            return
        }
        machine = sm
        stateIndex = index
        var acted = false
        if (seekTo != null) {
            cur.pending = Playback.Pending.Seek(cur.lastPosition)
            player.seekTo(seekTo)
            acted = true
        }
        if (paused != cur.wantPaused) {
            cur.wantPaused = paused
            if (paused && pausedAheadAt != 0L && !cur.playing && cur.pending !is Playback.Pending.Seek) {
                // Already silent since the pause asked here: reported now, as the player's own pause would be.
                pausedAheadAt = 0L
                timeline.pausedChanged(cur, true, cur.lastPosition)
                putState(cur, "pause", cur.lastPosition, cur.lastPosition, speed = 0)
            } else {
                pausedAheadAt = 0L
                if (cur.pending !is Playback.Pending.Seek) cur.pending = if (paused) Playback.Pending.Pause else Playback.Pending.Resume
                if (paused) player.pause() else player.resume()
            }
            acted = true
        } else if (!paused && pausedAheadAt != 0L && env.nowMs() - pausedAheadAt > PAUSE_AHEAD_MS) {
            // The pause asked here never reached Spotify, which plays on: the sound follows it again.
            pausedAheadAt = 0L
            player.resume()
        }
        // Options or queue changed around the same track (shuffle, repeat, add to queue).
        if (!acted) putState(cur, "modify_current_state", cur.lastPosition, cur.lastPosition)
    }

    /** The queued songs of the last machine (by uri), to tell a new one from those already there. */
    private var queuedSeen: Set<String> = emptySet()

    /**
     * The machine's queued songs (states the server marks as the queue's). Around the same song, the
     * new ones were just added by another device: said ([EngineEvent.Queued]). A new song's machine
     * only sets what is there (the account's queue from before is not a new addition).
     */
    private fun noteQueue(sm: StateMachine, sameSong: Boolean) {
        val queued = sm.states.filter { it.trackProvider?.contains("queue", ignoreCase = true) == true }
            .mapNotNull { sm.tracks.getOrNull(it.track)?.metadata?.uri }
            .filter { it.startsWith("spotify:track:") || it.startsWith("spotify:episode:") }
            .distinct()
        val added = queued.filter { it !in queuedSeen }
        queuedSeen = queued.toSet()
        if (sameSong && added.isNotEmpty()) emit(EngineEvent.Queued(added))
    }

    private suspend fun setVolume(cmd: TrackPlaybackCommand) {
        volume = (cmd.volume ?: return).toInt().coerceIn(0, 65535)
        player.setVolume(volume)
        sp.send(
            "PUT", "$spclient/track-playback/v1/devices/$deviceId/volume", HeaderProfile.PLAYER,
            body = Bodies.volume(++seq, volume, cmd.commandId ?: "").toString().encodeToByteArray(), contentType = "application/json",
        )
    }

    /** `jssdk_connect_command` once the server's push for our command arrived (ack duration = POST to push). */
    private suspend fun ackCommand() {
        val c = pendingCommands.removeFirstOrNull() ?: return
        val msg = Reports.connectCommand(c.type, c.id, env.nowMs() - c.sentAt, c.latency, tokens.accessToken().clientId, deviceId, c.status)
        melody(listOf(Bodies.melodyMessage("jssdk_connect_command", msg)), config.harmonyVersion)
    }

    // ---------------------------------------------------------------- loading and finalizing

    /** [track] comes from the same state machine as [state]: a PUT answer in between may renumber tracks. */
    /**
     * [before] and [shownNext]: the song played before [state] and the song shown after it, for an
     * ad state, whose own transitions are empty in every capture.
     */
    private suspend fun load(
        state: SmState, track: SmTrack, position: Long, paused: Boolean, reasonStart: String, previousPosition: Long?,
        before: SmTrack? = null, shownNext: String? = null,
    ) {
        pausedAheadAt = 0L
        if (Ads.isAd(track)) {
            // No ad request is made and nothing is reported as played (decision of 2026-10-16).
            current = null
            player.stop()
            val sm = machine
            // An ad put back after each skip is not skipped again (log seen: a skip and its report
            // three times a second for minutes, until Spotify refused every call with 429).
            val skip = state.transitions.skipNext?.stateIndex?.takeIf { Ads.trackAt(sm, it) != null && !Ads.isAdState(sm, it) }
                ?.takeIf { adSkips < AD_SKIPS_IN_A_ROW }
            if (skip != null) adSkips++
            val after = state.transitions.advance?.stateIndex?.let { Ads.firstSongFrom(sm, it) } ?: shownNext
            val context = before?.metadata?.contextUri ?: track.metadata.contextUri
            emit(EngineEvent.AdBreak(track.metadata.uri, track.metadata.duration, context, after, state.options?.shufflingContext, passing = skip != null, current = true))
            // An ad that can be skipped is skipped (outside this handler: a command waits for the
            // lock it holds); one that cannot (no skip, "ad_disallow") is left by the caller.
            if (skip != null) scope.launch { runCatching { command("skip_next") }.onFailure { emit(EngineEvent.Failure("ad not passed: ${it.message}")) } }
            return
        }
        adSkips = 0
        emit(EngineEvent.TrackLoading(track.metadata.uri, state.id))
        val file = Resolver.chooseFile(track, formatFilter, lowestQuality) ?: throw EngineException.Protocol("no playable file for ${track.metadata.uri}")
        val t0 = env.nowMs()
        val media = resolver.resolve(track, formatFilter, lowestQuality)
        val p = Playback(state.id, track, file, media, position, paused, reasonStart, t0, env.nowMs() - t0)
        current = p
        publishNow(p, position, false, buffering = !paused)
        putState(p, "before_track_load", position, previousPosition, speed = 0)
        melody(listOf(Bodies.melodyMessage("jssdk_playback_start", Reports.playbackStart(p, sessionId))), "harmony:${config.sdkVersion}")
        timeline.opened(p, volume)
        player.load(media, position, !paused, licences.channel())
    }

    /**
     * End of one track: melody verification + stats, then the `track_data_finalized` PUT (real1 and
     * end-of-track order). [putPosition] is the last position the player reported, 150062 in the
     * PUT while melody said `ms_end_position` 150227 for the same natural end.
     *
     * At a natural end the Web Player sent the next `before_track_load` 10 ms after this PUT with
     * the same `state_machine_id`, i.e. without waiting for its answer, and later reports used the
     * answer to `before_track_load` (end-of-track, 2026-11-10). [keepMachine] does the same.
     */
    private suspend fun finalize(p: Playback, reasonEnd: String, nextPlaybackId: String?, putPosition: Long = p.lastPosition, keepMachine: Boolean = false) {
        val m = player.metrics()
        val now = env.nowMs()
        timeline.position(p, p.lastPosition, if (reasonEnd == "trackdone") 5 else 6)
        melody(
            listOf(
                Bodies.melodyMessage("track_stream_verification", Reports.streamVerification(p, sessionId, nextPlaybackId)),
                Bodies.melodyMessage("jssdk_playback_stats", Reports.playbackStats(p, m, sessionId, reasonEnd, licences.lastLicenceLatencyMs, now, config.playbackStrategy)),
            ),
            "harmony:${config.sdkVersion}",
        )
        putState(
            p, "track_data_finalized", putPosition, putPosition,
            stats = Reports.finalizedStats(p, m, licences.lastLicenceLatencyMs, now, config.playbackStrategy),
            duration = p.fileDurationMs, applyAnswer = !keepMachine,
        )
    }

    // ---------------------------------------------------------------- player input

    /**
     * One event of the player, a failure of its reports said instead of thrown: this loop runs on
     * the caller's scope, where an error left uncaught (a connection the network closed, a report
     * still refused after its 429 waits) ended the app, and every later event went unheard.
     */
    private suspend fun playerInput(e: PlayerEvent) {
        try {
            handlePlayerEvent(e)
        } catch (c: kotlinx.coroutines.CancellationException) {
            throw c
        } catch (t: Throwable) {
            emit(EngineEvent.Failure("report: ${t.message ?: t::class.simpleName}"))
        }
    }

    internal suspend fun handlePlayerEvent(e: PlayerEvent) = lock.withLock {
        val p = current ?: return@withLock
        when (e) {
            is PlayerEvent.Playing -> publishNow(p, e.positionMs, true)
            is PlayerEvent.Paused -> publishNow(p, e.positionMs, false)
            is PlayerEvent.Seeked -> publishNow(p, e.positionMs, p.playing)
            is PlayerEvent.Buffering -> publishNow(p, e.positionMs, false, buffering = true)
            is PlayerEvent.Ended -> publishNow(p, e.positionMs, false)
            else -> {}
        }
        when (e) {
            is PlayerEvent.Loaded -> p.durationMs = e.durationMs
            is PlayerEvent.Playing -> {
                p.advanceTo(e.positionMs)
                p.playing = true
                p.countedFrom = e.positionMs
                if (p.firstPlayWallMs == 0L) {
                    p.firstPlayWallMs = env.nowMs()
                    timeline.firstPlay(p, e.positionMs)
                    // The timeline went out right after the next track's first audio following a
                    // natural end, and 120 s after that (end-of-track: +0.45 s, then +120 s).
                    if (flushOnFirstPlay) { flushOnFirstPlay = false; flushTimeline() }
                }
                if (p.pending == Playback.Pending.Resume) {
                    p.pending = null
                    // Before `started_playing` the first audio is reported by that one instead.
                    if (p.started) {
                        timeline.pausedChanged(p, false, e.positionMs)
                        putState(p, "resume", e.positionMs, e.positionMs)
                    }
                }
                progress(p, e.positionMs)
            }
            is PlayerEvent.Position -> {
                p.advanceTo(e.positionMs)
                progress(p, e.positionMs)
            }
            is PlayerEvent.Buffering -> p.advanceTo(e.positionMs)
            is PlayerEvent.Paused -> {
                p.advanceTo(e.positionMs)
                p.playing = false
                p.countedFrom = null
                if (p.pending == Playback.Pending.Pause) {
                    p.pending = null
                    timeline.pausedChanged(p, true, e.positionMs)
                    putState(p, "pause", e.positionMs, e.positionMs, speed = 0)
                }
            }
            is PlayerEvent.Seeked -> {
                val from = (p.pending as? Playback.Pending.Seek)?.from ?: p.lastPosition
                p.pending = null
                if (e.positionMs < from) p.seekBack++ else p.seekForward++
                p.lastPosition = e.positionMs
                p.countedFrom = if (p.playing) e.positionMs else null
                timeline.seek(p, from, e.positionMs)
                putState(p, "seek", e.positionMs, from, speed = if (p.playing) 1 else 0)
            }
            is PlayerEvent.Ended -> {
                val shown = p.lastPosition
                // Played time runs to the file's end: ms_played 29475 = 150227 - 120752 (end-of-track)
                // and 151238 = 153889 - 2651 (real1), although the last position report was earlier.
                // A player whose measured duration overshoots the file's (150274) is clamped to it.
                val end = if (p.fileDurationMs in shown..e.positionMs) p.fileDurationMs else e.positionMs
                p.advanceTo(end)
                p.playing = false
                trackEnded(p, shown)
            }
            is PlayerEvent.Error -> emit(EngineEvent.Failure("player: ${e.message} at ${e.positionMs} ms"))
        }
        if (timeline.lastFlushMs == 0L) timeline.lastFlushMs = env.nowMs()
        if (env.nowMs() - timeline.lastFlushMs >= 120_000) flushTimeline()
    }

    /** `started_playing` after ~1 s of real audio, `played_threshold_reached` at `ms_played_until_update`. */
    private suspend fun progress(p: Playback, position: Long) {
        if (p.playing) timeline.tick(p, position)
        if (!p.started && p.msPlayed >= STARTED_AFTER_MS) {
            p.started = true
            putState(p, "started_playing", position, position)
            if (config.preloadBeforeEndMs == null) preloadNext(p)
        }
        if (p.started && !p.thresholdSent && p.msPlayed >= p.track.msPlayedUntilUpdate) {
            p.thresholdSent = true
            putState(p, "played_threshold_reached", position, position)
        }
        val lead = config.preloadBeforeEndMs
        if (lead != null && p.started && p.durationMs - position <= lead) preloadNext(p)
    }

    /** The natural end: finalize, then follow `advance` of the current state like the Web Player. */
    private suspend fun trackEnded(p: Playback, shownPosition: Long) {
        val sm = machine
        val index = currentIndex(p)
        // An ad due at the end is left out ([Ads.onEnd]): the song its skip goes to plays instead,
        // as the end of this one, with nothing of the ad fetched, played or reported.
        val end = if (index < 0) Ads.End.Nothing else Ads.onEnd(sm, index)
        if (end is Ads.End.Ad) {
            finalizeOrSay(p, null, shownPosition)
            current = null
            player.stop()
            emit(adAhead(sm!!, index, end.ad, end.nextUri))
            return
        }
        val next = (end as? Ads.End.To)?.to
        val nextState = next?.stateIndex?.let { sm?.states?.getOrNull(it) }
        val nextTrack = nextState?.let { sm?.tracks?.getOrNull(it.track) }
        finalizeOrSay(p, nextState?.id, shownPosition)
        current = null
        if (next == null || nextState == null || nextTrack == null) {
            player.stop()
            emit(EngineEvent.ContextEnded)
            return
        }
        (end as Ads.End.To).leftOut?.let { emit(EngineEvent.AdLeftOut(it.metadata.uri, nextTrack.metadata.uri)) }
        stateIndex = machine?.states?.indexOfFirst { it.id == nextState.id } ?: -1
        flushOnFirstPlay = true
        load(nextState, nextTrack, nextState.initialPlaybackPosition ?: 0, next.paused, "trackdone", shownPosition)
    }

    /** The natural end's [finalize]; its failure (the network, a refusal) is said and holds nothing back. */
    private suspend fun finalizeOrSay(p: Playback, nextPlaybackId: String?, shownPosition: Long) {
        try {
            finalize(p, "trackdone", nextPlaybackId, shownPosition, keepMachine = true)
        } catch (c: kotlinx.coroutines.CancellationException) {
            throw c
        } catch (t: Throwable) {
            emit(EngineEvent.Failure("finalize of ${p.track.metadata.uri}: ${t.message}"))
        }
    }

    /** Resolves and licenses the track `advance` (else `skip_next`) leads to, so a skip starts at once. */
    private suspend fun preloadNext(p: Playback) {
        if (p.preloaded) return
        p.preloaded = true
        val sm = machine ?: return
        val index = currentIndex(p).takeIf { it >= 0 } ?: return
        // The song the end goes to, an ad left out ([Ads.onEnd]); at the end of the context, the skip's.
        val ref = when (val end = Ads.onEnd(sm, index)) {
            is Ads.End.To -> end.to
            is Ads.End.Ad -> return
            Ads.End.Nothing -> sm.states[index].transitions.skipNext ?: return
        }
        val next = ref.stateIndex?.let { sm.states.getOrNull(it) } ?: return
        val track = sm.tracks.getOrNull(next.track)?.takeIf { !Ads.isAd(it) } ?: return
        runCatching {
            val media = resolver.resolve(track, formatFilter, lowestQuality)
            player.preload(media, licences.channel())
            emit(EngineEvent.Preloaded(track.metadata.uri))
        }.onFailure { emit(EngineEvent.Failure("preload: ${it.message}")) }
    }

    /** [p]'s state in the machine now: [stateIndex] when it is that one, else found by its id; -1 when gone. */
    private fun currentIndex(p: Playback): Int {
        val sm = machine ?: return -1
        if (sm.states.getOrNull(stateIndex)?.id == p.stateId) return stateIndex
        return sm.states.indexOfFirst { it.id == p.stateId }
    }

    /** The [EngineEvent.AdBreak] for [ad], due after [machine]'s state [index], which nothing here leaves out. */
    private fun adAhead(machine: StateMachine, index: Int, ad: SmTrack, nextUri: String?): EngineEvent.AdBreak {
        val before = Ads.trackAt(machine, index)
        return EngineEvent.AdBreak(
            ad.metadata.uri, ad.metadata.duration, before?.metadata?.contextUri, nextUri,
            machine.states.getOrNull(index)?.options?.shufflingContext,
        )
    }

    // ---------------------------------------------------------------- sending

    private suspend fun putState(
        p: Playback, debugSource: String, position: Long, previousPosition: Long?, speed: Int? = null,
        stats: JsonObject? = null, duration: Long = p.durationMs, applyAnswer: Boolean = true,
    ) {
        val s = speed ?: if (p.wantPaused) 0 else 1
        val sub = Bodies.SubState(s, position, duration, p.file.bitrate, p.file.format, p.file.audioQuality)
        putState(machine?.id, p.stateId, p.wantPaused, sub, previousPosition, debugSource, stats, applyAnswer)
    }

    private suspend fun putState(
        machineId: String?, stateId: String?, paused: Boolean, sub: Bodies.SubState?, previousPosition: Long?,
        debugSource: String, stats: JsonObject? = null, applyAnswer: Boolean = true,
    ) {
        val body = Bodies.state(++seq, machineId, stateId, paused, sub, previousPosition, debugSource, stats)
        val r = sp.send(
            "PUT", "$spclient/track-playback/v1/devices/$deviceId/state", HeaderProfile.PLAYER,
            body = body.toString().encodeToByteArray(), contentType = "application/json",
        )
        emit(EngineEvent.StateReported(debugSource, sub?.position))
        if (!applyAnswer) return
        // The answer is the server's next state machine; later reports refer to it.
        val next = runCatching { EngineJson.decodeFromString(PutStateResponse.serializer(), r.text()) }.getOrNull() ?: return
        val sm = next.stateMachine ?: return
        machine = sm
        stateIndex = next.updatedStateRef?.stateIndex ?: sm.states.indexOfFirst { it.id == stateId }
    }

    private suspend fun melody(messages: List<JsonObject>, sdkId: String) {
        sp.send(
            "POST", "$spclient/melody/v1/msg/batch", HeaderProfile.AUTH,
            body = Bodies.melodyBatch(messages, sdkId, config).toString().encodeToByteArray(),
            contentType = "text/plain;charset=UTF-8",
        )
    }

    private suspend fun flushTimeline() {
        val msg = timeline.drain() ?: return
        melody(listOf(Bodies.melodyMessage("media_playback_event_v2", msg)), config.harmonyVersion)
    }

    internal val currentMachineId get() = machine?.id
    internal val seqNum get() = seq

    companion object {
        /** How long a pause asked here waits for Spotify's word before the sound follows Spotify's playing again. */
        const val PAUSE_AHEAD_MS = 8_000L
        /** `started_playing` came 1066-1245 ms into real playback in every capture (four tracks). */
        const val STARTED_AFTER_MS = 1_000L
        /**
         * Skips sent for ads with no song loaded between them: past these, the next ad is the
         * caller's to leave ([EngineEvent.AdBreak] not passing), as one with no skip at all.
         */
        const val AD_SKIPS_IN_A_ROW = 2
        /** How long a [play]'s start position waits for its song to be pushed. */
        const val START_AT_WAIT_MS = 10_000L
        /** The Web Player's dealer ping: every 30 s, each one answered by a pong frame. */
        const val DEALER_PING_MS = 30_000L
        /** Three pings with no frame at all after them: the dealer socket is dead, closed or not. */
        const val DEALER_SILENCE_MS = 3 * DEALER_PING_MS
    }
}
