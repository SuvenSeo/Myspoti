package app.myspoti.engine.desktop

import app.myspoti.engine.AccessToken
import app.myspoti.engine.ClientToken
import app.myspoti.engine.EngineConfig
import app.myspoti.engine.Environment
import app.myspoti.engine.Http
import app.myspoti.engine.HttpRequest
import app.myspoti.engine.HttpResponse
import app.myspoti.engine.TokenSource
import app.myspoti.engine.WebSocketConnection
import app.myspoti.engine.WebSockets
import app.myspoti.spotify.gql.SpotifyHttp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/** The engine's HTTP on OkHttp. The transport adds its own accept-encoding and decodes (gzip). */
class OkHttpEngineHttp(client: OkHttpClient = OkHttpClient()) : Http {
    private val client = client.newBuilder().callTimeout(60, TimeUnit.SECONDS).build()

    override suspend fun request(request: HttpRequest): HttpResponse = withContext(Dispatchers.IO) {
        val type = request.headers.entries.firstOrNull { it.key.equals("content-type", true) }?.value
        val body = request.body?.toRequestBody(type?.toMediaTypeOrNull())
            ?: if (request.method == "POST" || request.method == "PUT") ByteArray(0).toRequestBody(null) else null
        val b = Request.Builder().url(request.url).method(request.method, body)
        request.headers.forEach { (k, v) -> if (!k.equals("content-type", true) && !k.equals("accept-encoding", true)) b.header(k, v) }
        client.newCall(b.build()).execute().use { r ->
            HttpResponse(r.code, r.headers.toMultimap().mapValues { it.value.joinToString(", ") }, r.body.bytes())
        }
    }
}

/** The dealer socket on OkHttp: text frames, no protocol pings (the core sends the dealer's own). */
class OkHttpEngineSockets(client: OkHttpClient = OkHttpClient()) : WebSockets {
    private val client = client.newBuilder().pingInterval(0, TimeUnit.MILLISECONDS).readTimeout(0, TimeUnit.MILLISECONDS).build()

    override suspend fun connect(url: String, headers: Map<String, String>): WebSocketConnection {
        val b = Request.Builder().url(url)
        headers.forEach { (k, v) -> b.header(k, v) }
        val opened = CompletableDeferred<Unit>()
        val frames = Channel<String>(Channel.UNLIMITED)
        val ws = client.newWebSocket(b.build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) { opened.complete(Unit) }
            override fun onMessage(webSocket: WebSocket, text: String) { frames.trySend(text) }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); frames.close() }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { frames.close() }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val e = IOException("dealer: ${response?.code?.let { "HTTP $it " } ?: ""}${t.message ?: t.javaClass.simpleName}", t)
                if (!opened.isCompleted) opened.completeExceptionally(e)
                frames.close(e)
            }
        })
        try { opened.await() } catch (t: Throwable) { ws.cancel(); throw t }
        return object : WebSocketConnection {
            override suspend fun receive(): String? = frames.receiveCatching().getOrNull()
            override suspend fun send(text: String) { if (!ws.send(text)) throw IOException("dealer closed") }
            override fun close() { ws.close(1000, null); frames.close() }
        }
    }
}

object DesktopEnvironment : Environment {
    private val random = SecureRandom()
    override fun nowMs(): Long = System.currentTimeMillis()
    override fun randomHex(chars: Int): String {
        val bytes = ByteArray((chars + 1) / 2).also(random::nextBytes)
        return bytes.joinToString("") { "%02x".format(it) }.take(chars)
    }
}

/**
 * The engine's tokens on a desktop: the ones the app's direct calls already use
 * ([SpotifyHttp.credentials]), the web token the Web Player page in the user's browser holds and
 * the client token kept for this install. Nothing is computed here.
 */
class DesktopTokens(private val http: SpotifyHttp) : TokenSource {
    override suspend fun accessToken(forceRefresh: Boolean): AccessToken =
        http.credentials(forceRefresh).let { AccessToken(it.accessToken, it.accessExpiresAtMs, it.clientId) }

    override suspend fun clientToken(): ClientToken = http.credentials().let { ClientToken(it.clientToken, it.clientDeviceId) }

    companion object {
        /**
         * The engine's identity: the browser the page runs in, as that browser names itself
         * ([userAgent], from DevTools' `/json/version`), and the page's own `clientVersion`.
         */
        suspend fun config(http: SpotifyHttp, userAgent: String): EngineConfig {
            val major = Regex("Chrome/(\\d+)").find(userAgent)?.groupValues?.get(1) ?: "0"
            val windows = "Windows" in userAgent
            return EngineConfig(
                appVersion = http.credentials().appVersion,
                browserName = "Chrome",
                browserVersion = "$major.0.0.0",
                os = if (windows) "windows" else "linux",
                userAgent = userAgent,
                clientHints = linkedMapOf(
                    "sec-ch-ua" to "\"Chromium\";v=\"$major\", \"Google Chrome\";v=\"$major\", \"Not_A Brand\";v=\"99\"",
                    "sec-ch-ua-mobile" to "?0",
                    "sec-ch-ua-platform" to if (windows) "\"Windows\"" else "\"Linux\"",
                ),
            )
        }
    }
}
