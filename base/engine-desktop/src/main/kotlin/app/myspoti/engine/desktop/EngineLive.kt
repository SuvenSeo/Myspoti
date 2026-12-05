package app.myspoti.engine.desktop

import app.myspoti.engine.EngineEvent
import app.myspoti.engine.NativeEngine
import app.myspoti.host.cdp.CdpHost
import app.myspoti.spotify.SpotifyApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import kotlin.system.exitProcess

/**
 * A live run of the engine on a desktop, for trying it by hand: `live <cdp> <uri> <seconds> [script]`.
 * The Chrome at <cdp> is already signed in on open.spotify.com (its page gives the tokens); the
 * player page is opened in a tab of it. Without a script, <uri> plays for <seconds>. A script is
 * steps separated by commas: `play:<uri>`, `wait:<s>`, `pause`, `resume`, `next`, `prev`,
 * `seek:<ms>`. Prints one line per step, event and refused request: no token, no query string.
 */
fun main(args: Array<String>) {
    val cdp = args.getOrElse(0) { "http://127.0.0.1:9222" }
    val uri = args.getOrElse(1) { "" }
    val seconds = args.getOrElse(2) { "20" }.toLongOrNull() ?: 20
    val script = args.getOrElse(3) { "" }.ifBlank { "play:$uri,wait:$seconds" }
    val t0 = System.currentTimeMillis()
    fun log(line: String) = println("%6d %s".format(System.currentTimeMillis() - t0, line))
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val ok = OkHttpClient()
    val code = runBlocking {
        runCatching {
            val version = ok.newCall(Request.Builder().url("$cdp/json/version").build()).execute().use { it.body.string() }
            val userAgent = Regex("\"User-Agent\"\\s*:\\s*\"([^\"]*)\"").find(version)?.groupValues?.get(1).orEmpty()
            val host = CdpHost.connect(cdp)
            val api = SpotifyApi(host, scope, userAgent = userAgent)
            api.onPageLoaded()
            withTimeout(30_000) { api.awaitReady() }
            val http = object : app.myspoti.engine.Http {
                private val inner = OkHttpEngineHttp(ok)
                override suspend fun request(request: app.myspoti.engine.HttpRequest): app.myspoti.engine.HttpResponse {
                    val at = System.currentTimeMillis()
                    val r = inner.request(request)
                    val where = request.url.substringBefore('?').substringAfter("://")
                    if ("spotifycdn" !in where && "scdn" !in where) log("${request.method} ${where.take(110)} -> ${r.status} in ${System.currentTimeMillis() - at} ms")
                    if (r.status in 400..499 && r.status != 401) log("refused ${r.status}: ${r.text().take(300)}")
                    return r
                }
            }
            val player = EmePlayer(http) { log(it) }
            ok.newCall(Request.Builder().url("$cdp/json/new?${player.pageUrl}").put(RequestBody.EMPTY).build()).execute().close()
            withTimeout(15_000) { while (!player.pageReady) delay(100) }
            val engine = NativeEngine(http, DesktopTokens(api.http), OkHttpEngineSockets(ok), player, DesktopEnvironment, DesktopTokens.config(api.http, userAgent), scope)
            scope.launch { engine.events.collect { log("event ${it.toString().take(160)}") } }
            scope.launch { api.player.state.collect { s -> log("page state: ${s?.item?.kind} ${s?.item?.uri} paused=${s?.isPaused} pos=${s?.positionMs} shuffle=${s?.shuffle} repeat=${s?.repeat}") } }
            engine.start()
            log("registered ${engine.deviceId.take(8)}…")
            for (step in script.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                log("step $step")
                val arg = step.substringAfter(':', "")
                when (step.substringBefore(':')) {
                    "play" -> engine.play(arg)
                    // `order:<context>|<uri>|<uri>…`: the context played in that order, from its first song.
                    "order" -> arg.split('|').let { p -> engine.play(p[0], trackUri = p[1], order = p.drop(1)) }
                    "wait" -> delay(arg.toLong() * 1000)
                    "pause" -> engine.pause()
                    "resume" -> engine.resume()
                    "next" -> engine.skipNext()
                    "prev" -> engine.previous()
                    "seek" -> engine.seekTo(arg.toLong())
                    // Through the page, as the app's own options and queue edits go: does the engine's device follow?
                    "shuffle" -> runCatching { api.player.setShuffle(arg == "on") }.onFailure { log("shuffle failed: ${it.message}") }
                    "repeat" -> runCatching { api.player.setRepeat(app.myspoti.api.Repeat.valueOf(arg.uppercase())) }.onFailure { log("repeat failed: ${it.message}") }
                    "queue" -> runCatching { api.player.addToQueue(listOf(arg)) }.onFailure { log("queue failed: ${it.message}") }
                    // How long the account's own search takes (the app's search, without the audio).
                    "search" -> runCatching { val at = System.currentTimeMillis(); val r = api.search.all(arg, limit = 10); log("search: ${r.tracks.items.size} songs, ${r.artists.items.size} artists, ${r.albums.items.size} albums, ${r.playlists.items.size} playlists in ${System.currentTimeMillis() - at} ms") }.onFailure { log("search failed: ${it.message}") }
                    "devices" -> runCatching { api.devices.refresh(); api.devices.devices.value.forEach { d -> log("device ${d.id.take(8)}… ${d.name} active=${d.active} local=${d.local}") } }.onFailure { log("devices failed: ${it.message}") }
                    "pagequeue" -> runCatching { api.player.refresh(); api.player.queue.value.let { q -> log("page queue: current=${q?.current?.uri} queued=${q?.queued?.map { it.uri.takeLast(6) }} next=${q?.nextUp?.take(4)?.map { it.uri.takeLast(6) }}") } }.onFailure { log("pagequeue failed: ${it.message}") }
                    else -> log("unknown step $step")
                }
            }
            log("closing")
            runCatching { engine.pause() }
            delay(1500)
            runCatching { engine.close() }
            player.close()
            host.close()
            0
        }.getOrElse { log("failed: ${it.javaClass.simpleName}: ${it.message}"); 1 }
    }
    scope.cancel()
    exitProcess(code)
}
