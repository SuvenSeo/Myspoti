package app.myspoti.engine.desktop

import app.myspoti.engine.DrmPlayer
import app.myspoti.engine.Http
import app.myspoti.engine.HttpRequest
import app.myspoti.engine.LicenceChannel
import app.myspoti.engine.PlayableMedia
import app.myspoti.engine.PlayerEvent
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The desktop [DrmPlayer]: a page in the user's own Chrome or Chromium ([pageUrl], opened by the
 * caller in a tab), whose `<audio>` element plays the file through Media Source Extensions and
 * whose own Widevine module decrypts it through Encrypted Media Extensions. The page is served
 * from here (`127.0.0.1`, a secure context) under a folder name made for this run, and asks here
 * for everything: the commands (a long poll), the file's chunks (read from the CDN by [http], cut
 * as the Web Player cut them: the header, then one seektable segment a request), the service
 * certificate and the licences ([LicenceChannel]). Every event the engine gets is what the audio
 * element reported.
 */
class EmePlayer(private val http: Http, private val log: (String) -> Unit = {}) : DrmPlayer {
    private class Item(val id: Int, val media: PlayableMedia, val licence: LicenceChannel)

    private val key = DesktopEnvironment.randomHex(24)
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val commands = LinkedBlockingQueue<JsonObject>()
    private val items = ConcurrentHashMap<Int, Item>()
    private val byFile = ConcurrentHashMap<String, Item>()
    private val ids = AtomicInteger()
    @Volatile private var listener: (PlayerEvent) -> Unit = {}
    @Volatile var pageReady = false
        private set

    /** The page to open in the browser. */
    val pageUrl: String get() = "http://127.0.0.1:${server.address.port}/$key/player.html"

    init {
        server.executor = Executors.newCachedThreadPool { r -> Thread(r, "eme-player").apply { isDaemon = true } }
        server.createContext("/$key/") { x -> runCatching { serve(x) }.onFailure { log("page request failed: ${it.message}"); runCatching { x.sendResponseHeaders(500, -1) }; x.close() } }
        server.start()
    }

    fun close() { commands.clear(); server.stop(0) }

    override fun setListener(listener: (PlayerEvent) -> Unit) { this.listener = listener }

    private fun item(media: PlayableMedia, licence: LicenceChannel): Item =
        byFile.getOrPut(media.fileId) { Item(ids.incrementAndGet(), media, licence).also { items[it.id] = it } }

    private fun describe(cmd: String, i: Item, positionMs: Long = 0, play: Boolean = false) = buildJsonObject {
        put("cmd", cmd); put("id", i.id)
        put("mime", "audio/mp4; codecs=\"${i.media.codec}\"")
        put("durationMs", i.media.durationMs); put("positionMs", positionMs); put("play", play)
        putJsonArray("segments") {
            val scale = i.media.timescale.toDouble()
            i.media.segments.forEach { s -> add(buildJsonObject { put("start", s.startTime / scale); put("duration", s.duration / scale) }) }
        }
    }

    override fun load(media: PlayableMedia, positionMs: Long, playWhenReady: Boolean, licence: LicenceChannel) {
        val i = item(media, licence)
        // The page keeps the loaded item only.
        byFile.values.removeIf { it !== i }; items.values.removeIf { it !== i }
        commands.put(describe("load", i, positionMs, playWhenReady))
    }

    override fun preload(media: PlayableMedia, licence: LicenceChannel) { commands.put(describe("preload", item(media, licence))) }
    override fun pause() { commands.put(buildJsonObject { put("cmd", "pause") }) }
    override fun resume() { commands.put(buildJsonObject { put("cmd", "resume") }) }
    override fun seekTo(positionMs: Long) { commands.put(buildJsonObject { put("cmd", "seek"); put("positionMs", positionMs) }) }
    override fun stop() { byFile.clear(); items.clear(); commands.put(buildJsonObject { put("cmd", "stop") }) }
    override fun setVolume(volume: Int) { commands.put(buildJsonObject { put("cmd", "volume"); put("level", volume.coerceIn(0, 65535) / 65535.0) }) }

    private fun serve(x: HttpExchange) {
        val path = x.requestURI.path.removePrefix("/$key/")
        val parts = path.split('/')
        when {
            path == "player.html" -> send(x, 200, javaClass.getResourceAsStream("player.html")!!.readBytes(), "text/html; charset=utf-8")
            path == "poll" -> {
                val c = commands.poll(25, TimeUnit.SECONDS)
                if (c == null) send(x, 204, ByteArray(0)) else send(x, 200, c.toString().encodeToByteArray(), "application/json")
            }
            path == "event" -> { event(Json.parseToJsonElement(x.requestBody.readBytes().decodeToString()).jsonObject); send(x, 204, ByteArray(0)) }
            parts[0] == "media" -> {
                val i = items[parts[1].toInt()] ?: return send(x, 404, ByteArray(0))
                val range = if (parts[2] == "init") 0L..(i.media.firstSegmentOffset - 1) else i.media.segments[parts[3].toInt()].byteRange
                send(x, 200, bytes(i.media, range), "application/octet-stream")
            }
            parts[0] == "cert" -> {
                val i = items[parts[1].toInt()] ?: return send(x, 404, ByteArray(0))
                send(x, 200, runBlocking { i.licence.serviceCertificate() }, "application/octet-stream")
            }
            parts[0] == "licence" -> {
                val i = items[parts[1].toInt()] ?: return send(x, 404, ByteArray(0))
                val challenge = x.requestBody.readBytes()
                val t0 = System.currentTimeMillis()
                val licence = runBlocking { i.licence.licence(challenge) }
                log("licence: challenge ${challenge.size} B -> licence ${licence.size} B in ${System.currentTimeMillis() - t0} ms")
                send(x, 200, licence, "application/octet-stream")
            }
            else -> send(x, 404, ByteArray(0))
        }
    }

    /** [range] of the file, from the first CDN address that gives it. */
    private fun bytes(media: PlayableMedia, range: LongRange): ByteArray {
        var last: String? = null
        for (url in media.cdnUrls) {
            val r = runCatching {
                runBlocking { http.request(HttpRequest("GET", url, media.cdnHeaders + ("range" to "bytes=${range.first}-${range.last}"))) }
            }.getOrElse { last = it.message; null } ?: continue
            if (r.status == 206 || r.status == 200) return r.body
            last = "HTTP ${r.status}"
        }
        throw java.io.IOException("cdn bytes=${range.first}-${range.last}: $last")
    }

    private fun event(e: JsonObject) {
        val position = e["positionMs"]?.jsonPrimitive?.long ?: 0L
        when (e["type"]?.jsonPrimitive?.content) {
            "ready" -> { pageReady = true; log("player page ready") }
            "loaded" -> listener(PlayerEvent.Loaded(e["durationMs"]?.jsonPrimitive?.long ?: 0L))
            "playing" -> listener(PlayerEvent.Playing(position))
            "paused" -> listener(PlayerEvent.Paused(position))
            "position" -> listener(PlayerEvent.Position(position))
            "seeked" -> listener(PlayerEvent.Seeked(position))
            "buffering" -> listener(PlayerEvent.Buffering(position))
            "ended" -> listener(PlayerEvent.Ended(position))
            "error" -> { val m = e["message"]?.jsonPrimitive?.content.orEmpty(); log("player error: $m"); listener(PlayerEvent.Error(m, position)) }
        }
    }

    private fun send(x: HttpExchange, status: Int, body: ByteArray, type: String? = null) {
        if (type != null) x.responseHeaders.add("content-type", type)
        x.responseHeaders.add("cache-control", "no-store")
        x.sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
        if (body.isNotEmpty()) x.responseBody.use { it.write(body) }
        x.close()
    }
}
