package app.myspoti.desktop

import app.myspoti.api.ItemKind
import app.myspoti.api.NowPlaying
import app.myspoti.api.PlayerRestrictions
import app.myspoti.api.PlayerState
import app.myspoti.api.Queue
import app.myspoti.api.Repeat
import app.myspoti.extensions.AudioStream
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Songs played by the extensions' audio sources on a desktop, as the phone's local player does: a
 * list of songs, each asked to the extensions when it plays ([DesktopExtensions.audio]), heard
 * through a page of the browser the app already runs ([StreamPage]). Its [state] and [queue] stand
 * for the account's player while it is [active]; a play of the account's songs ends it ([stop]).
 */
class ExtensionPlayer(
    private val extensions: DesktopExtensions,
    private val cdp: () -> String?,
    private val scope: CoroutineScope,
) {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active
    private val _state = MutableStateFlow<PlayerState?>(null)
    val state: StateFlow<PlayerState?> = _state
    private val _queue = MutableStateFlow<Queue?>(null)
    val queue: StateFlow<Queue?> = _queue

    private val lock = Mutex()
    private var page: StreamPage? = null
    private var list: List<NowPlaying> = emptyList()
    private var index = 0
    private var contextUri: String? = null
    private var nextUid = 0L
    /** Songs added to the queue: played before the list goes on, in the order they were added. */
    private val queued = ArrayDeque<NowPlaying>()
    /** Bumped at every load: an event of the song before is not this one's. */
    @Volatile private var loadId = 0

    /**
     * Plays [items] from [at] when an extension has the song's audio; false otherwise (nothing is
     * changed, the account plays it). Songs after it no extension has are passed over as they come.
     */
    suspend fun play(items: List<NowPlaying>, at: Int, context: String?, beforeStart: suspend () -> Unit = {}): Boolean = lock.withLock {
        val first = items.getOrNull(at) ?: return false
        val stream = extensions.audio(first) ?: return false
        val p = ensurePage() ?: return false
        // What played before (the account's song, heard) stops first: the listen mirror starts after.
        runCatching { beforeStart() }
        list = items.map { it.copy(uid = "myspoti-${nextUid++}") }; index = at; contextUri = context
        queued.clear()
        load(p, list[at], stream)
        _active.value = true
        true
    }

    fun pause() { if (_active.value) { page?.send("pause"); publish(paused = true) } }
    fun resume() { if (_active.value) { page?.send("resume"); publish(paused = false) } }
    fun toggle() { if (_state.value?.isPaused != false) resume() else pause() }
    fun seek(ms: Long) { if (_active.value) { page?.send("seek", ms); publish(positionMs = ms) } }
    fun next() = scope.launch { lock.withLock { step(+1) } }
    fun previous() = scope.launch {
        lock.withLock {
            // Past the first seconds, the song starts over, as everywhere.
            if ((_state.value?.positionAt(System.currentTimeMillis()) ?: 0) > RESTART_MS) { page?.send("seek", 0); publish(positionMs = 0) }
            else step(-1)
        }
    }
    fun skipTo(item: NowPlaying) = scope.launch {
        lock.withLock {
            // A queued song: the ones before it are dropped, as a skip into Spotify's queue does.
            val q = queued.indexOfFirst { it.uid == item.uid }
            if (q >= 0) { repeat(q) { queued.removeFirst() }; step(+1); return@withLock }
            val i = list.indexOfFirst { it.uid == item.uid }.takeIf { it > index } ?: return@withLock
            index = i - 1
            step(+1, useQueue = false)
        }
    }

    /** [item] at the end of the queue ([first]: before the others, played next); false when nothing plays here. */
    suspend fun addToQueue(item: NowPlaying, first: Boolean = false): Boolean = lock.withLock {
        if (!_active.value) return false
        val entry = item.copy(uid = "myspoti-${nextUid++}")
        if (first) queued.addFirst(entry) else queued.addLast(entry)
        publishQueue()
        true
    }

    /** [item] out of the queue, or out of what is left of the list. */
    suspend fun remove(item: NowPlaying): Boolean = lock.withLock {
        if (!_active.value) return false
        val q = queued.indexOfFirst { it.uid == item.uid }
        if (q >= 0) queued.removeAt(q)
        else {
            val i = list.withIndex().firstOrNull { (i, x) -> i > index && x.uid == item.uid }?.index ?: return false
            list = list.toMutableList().also { it.removeAt(i) }
        }
        publishQueue()
        true
    }

    private fun publishQueue() {
        val cur = _state.value?.item ?: return
        _queue.value = Queue(cur, queued.toList(), list.drop(index + 1))
        _state.value = _state.value?.copy(next = queued.firstOrNull() ?: list.getOrNull(index + 1))
    }

    /** Ends playback here (the account plays, or nothing is left). */
    fun stop() {
        if (!_active.value) return
        page?.send("stop")
        _active.value = false
        _state.value = null
        _queue.value = null
        queued.clear()
    }

    /** The next song an extension has, in [direction]; the end of the list stops. */
    private suspend fun step(direction: Int, useQueue: Boolean = true) {
        val p = page ?: return stop()
        // Forward, the queue comes first: its song joins the list where it plays (back goes to it again).
        while (direction > 0 && useQueue && queued.isNotEmpty()) {
            val item = queued.removeFirst()
            val stream = extensions.audio(item) ?: continue
            list = list.take(index + 1) + item + list.drop(index + 1)
            index += 1
            load(p, item, stream)
            return
        }
        var i = index + direction
        while (i in list.indices) {
            val stream = extensions.audio(list[i])
            if (stream != null) { index = i; load(p, list[i], stream); return }
            System.err.println("no extension has ${list[i].name}: passed over")
            i += direction
        }
        if (direction > 0) stop()
    }

    private fun load(p: StreamPage, item: NowPlaying, stream: AudioStream) {
        val id = ++loadId
        p.load(id, stream)
        val duration = stream.durationMs?.takeIf { it > 0 } ?: item.durationMs
        _state.value = PlayerState(
            item = item.copy(durationMs = duration), contextUri = contextUri,
            previous = list.getOrNull(index - 1), next = queued.firstOrNull() ?: list.getOrNull(index + 1),
            isPaused = false, isBuffering = true, positionMs = 0, timestampMs = System.currentTimeMillis(),
            speed = 1.0, shuffle = false, repeat = Repeat.OFF, restrictions = PlayerRestrictions(),
        )
        _queue.value = Queue(item, queued.toList(), list.drop(index + 1))
    }

    private fun publish(paused: Boolean? = null, buffering: Boolean? = null, positionMs: Long? = null, durationMs: Long? = null) {
        val s = _state.value ?: return
        val now = System.currentTimeMillis()
        _state.value = s.copy(
            item = durationMs?.takeIf { it > 0 }?.let { s.item?.copy(durationMs = it) } ?: s.item,
            isPaused = paused ?: s.isPaused, isBuffering = buffering ?: s.isBuffering,
            positionMs = positionMs ?: s.positionAt(now), timestampMs = now,
        )
    }

    private suspend fun ensurePage(): StreamPage? {
        page?.let { return it }
        val endpoint = cdp() ?: return null
        val p = StreamPage(::onEvent)
        withContext(Dispatchers.IO) { http.newCall(Request.Builder().url("$endpoint/json/new?${p.pageUrl}").put(RequestBody.EMPTY).build()).execute().close() }
        repeat(PAGE_WAIT_STEPS) { if (p.ready) return p.also { page = it }; delay(50) }
        p.close()
        System.err.println("the extensions' player page did not open")
        return null
    }

    private fun onEvent(e: JsonObject) {
        if (e["id"]?.jsonPrimitive?.content?.toIntOrNull()?.let { it != loadId } == true) return
        val at = e["positionMs"]?.jsonPrimitive?.longOrNull
        when (e["type"]?.jsonPrimitive?.content) {
            "loaded" -> publish(durationMs = e["durationMs"]?.jsonPrimitive?.longOrNull)
            "playing" -> publish(paused = false, buffering = false, positionMs = at)
            "paused" -> publish(paused = true, buffering = false, positionMs = at)
            "buffering" -> publish(buffering = true, positionMs = at)
            "position", "seeked" -> publish(positionMs = at)
            "ended" -> next()
            "error" -> {
                System.err.println("extension stream failed: ${e["message"]?.jsonPrimitive?.content}")
                next()
            }
        }
    }

    fun close() { stop(); page?.close(); page = null }

    private companion object {
        val http = OkHttpClient()
        const val RESTART_MS = 3_000L
        const val PAGE_WAIT_STEPS = 200
    }
}

/**
 * A page of the browser whose `<audio>` element plays an extension's stream: served from here
 * (`127.0.0.1`, under a folder name made for this run), it asks here for its commands (a long
 * poll) and reads the stream through here, with the headers the extension gave (an element
 * cannot send them), its ranges passed on so it seeks.
 */
internal class StreamPage(private val onEvent: (JsonObject) -> Unit) {
    private val key = ByteArray(12).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val commands = LinkedBlockingQueue<JsonObject>()
    private val streams = ConcurrentHashMap<Int, AudioStream>()
    private val counter = AtomicInteger()
    @Volatile var ready = false
        private set

    val pageUrl: String get() = "http://127.0.0.1:${server.address.port}/$key/player.html"

    init {
        server.executor = Executors.newCachedThreadPool { r -> Thread(r, "extension-player").apply { isDaemon = true } }
        server.createContext("/$key/") { x -> runCatching { serve(x) }.onFailure { runCatching { x.sendResponseHeaders(500, -1) }; x.close() } }
        server.start()
    }

    fun load(id: Int, stream: AudioStream) {
        streams.clear()
        val media = counter.incrementAndGet()
        streams[media] = stream
        commands.put(buildJsonObject { put("cmd", "load"); put("id", id); put("media", media) })
    }

    fun send(cmd: String, positionMs: Long? = null) =
        commands.put(buildJsonObject { put("cmd", cmd); if (positionMs != null) put("positionMs", positionMs) })

    fun close() { commands.clear(); server.stop(0) }

    private fun serve(x: HttpExchange) {
        val path = x.requestURI.path.removePrefix("/$key/")
        when {
            path == "player.html" -> send(x, 200, PAGE.encodeToByteArray(), "text/html; charset=utf-8")
            path == "poll" -> {
                val c = commands.poll(25, TimeUnit.SECONDS)
                if (c == null) send(x, 204, ByteArray(0)) else send(x, 200, c.toString().encodeToByteArray(), "application/json")
            }
            path == "event" -> {
                val e = Json.parseToJsonElement(x.requestBody.readBytes().decodeToString()).jsonObject
                if (e["type"]?.jsonPrimitive?.content == "ready") ready = true else onEvent(e)
                send(x, 204, ByteArray(0))
            }
            path.startsWith("media/") -> relay(x, streams[path.removePrefix("media/").toIntOrNull()] ?: return send(x, 404, ByteArray(0)))
            else -> send(x, 404, ByteArray(0))
        }
    }

    /** The stream's bytes as its source gives them, the element's range passed on. */
    private fun relay(x: HttpExchange, stream: AudioStream) {
        val request = Request.Builder().url(stream.url).apply {
            stream.headers.forEach { (k, v) -> header(k, v) }
            x.requestHeaders.getFirst("Range")?.let { header("Range", it) }
        }.build()
        relayHttp.newCall(request).execute().use { r ->
            for (h in listOf("Content-Type", "Content-Range", "Accept-Ranges")) r.header(h)?.let { x.responseHeaders.add(h, it) }
            if (r.header("Content-Type") == null) stream.mimeType?.let { x.responseHeaders.add("Content-Type", it) }
            val length = r.body.contentLength()
            x.sendResponseHeaders(r.code, if (length >= 0) length else 0)
            runCatching { x.responseBody.use { out -> r.body.byteStream().copyTo(out) } }
        }
        x.close()
    }

    private fun send(x: HttpExchange, status: Int, body: ByteArray, type: String? = null) {
        if (type != null) x.responseHeaders.add("content-type", type)
        x.responseHeaders.add("cache-control", "no-store")
        x.sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
        if (body.isNotEmpty()) x.responseBody.use { it.write(body) }
        x.close()
    }

    companion object {
        val relayHttp = OkHttpClient()

        /** The player page: one audio element, its events posted here, its commands read here. */
        const val PAGE = """<!doctype html><meta charset="utf-8"><title>Extensions</title><audio id="a" preload="auto"></audio><script>
const a = document.getElementById('a'), base = location.pathname.replace(/player\.html$/, '');
let id = 0, seekTo = 0;
function ev(o) { o.id = id; o.positionMs = Math.round(a.currentTime * 1000); fetch(base + 'event', { method: 'POST', body: JSON.stringify(o) }).catch(() => {}); }
a.onplaying = () => ev({ type: 'playing' });
a.onpause = () => { if (!a.ended) ev({ type: 'paused' }); };
a.onwaiting = () => ev({ type: 'buffering' });
a.onended = () => ev({ type: 'ended' });
a.onseeked = () => ev({ type: 'seeked' });
a.onerror = () => ev({ type: 'error', message: a.error ? (a.error.message || ('code ' + a.error.code)) : 'unknown' });
a.onloadedmetadata = () => { if (seekTo > 0) { a.currentTime = seekTo / 1000; seekTo = 0; } ev({ type: 'loaded', durationMs: Math.round((a.duration || 0) * 1000) }); };
setInterval(() => { if (!a.paused) ev({ type: 'position' }); }, 5000);
function run(c) {
  switch (c.cmd) {
    case 'load': id = c.id; seekTo = c.positionMs || 0; a.src = base + 'media/' + c.media; a.play().catch(e => ev({ type: 'error', message: String(e) })); break;
    case 'pause': a.pause(); break;
    case 'resume': a.play().catch(() => {}); break;
    case 'seek': a.currentTime = (c.positionMs || 0) / 1000; break;
    case 'stop': a.pause(); a.removeAttribute('src'); a.load(); break;
  }
}
(async function loop() {
  for (;;) {
    try { const r = await fetch(base + 'poll'); if (r.status === 200) run(await r.json()); }
    catch (e) { await new Promise(r => setTimeout(r, 1000)); }
  }
})();
fetch(base + 'event', { method: 'POST', body: JSON.stringify({ type: 'ready' }) });
</script>"""
    }
}
