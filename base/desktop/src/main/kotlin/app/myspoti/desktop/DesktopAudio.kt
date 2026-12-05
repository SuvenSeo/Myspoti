package app.myspoti.desktop

import app.myspoti.engine.EngineEvent
import app.myspoti.engine.NativeEngine
import app.myspoti.engine.desktop.DesktopEnvironment
import app.myspoti.engine.desktop.DesktopTokens
import app.myspoti.engine.desktop.EmePlayer
import app.myspoti.engine.desktop.OkHttpEngineHttp
import app.myspoti.engine.desktop.OkHttpEngineSockets
import app.myspoti.spotify.AccountAudio
import app.myspoti.spotify.SpotifyApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody

/**
 * The native engine as the account's audio on a desktop: the app's playback commands go to it,
 * and it plays through a small player page in the same browser ([EmePlayer]: the browser's own
 * Widevine module decrypts), while the Web Player page stays as the account's remote (the state,
 * the queue, the tokens). Started at the first play. When it cannot start or play, it is left
 * aside for [ASIDE_MS] and the Web Player page plays, as before it existed.
 */
class DesktopAudio(
    private val api: SpotifyApi, private val cdp: String, private val userAgent: String, private val scope: CoroutineScope,
) : AccountAudio {
    private val http = OkHttpClient()
    private val lock = Mutex()
    private var engine: NativeEngine? = null
    private var player: EmePlayer? = null
    @Volatile private var asideUntil = 0L

    override val on: Boolean get() = System.currentTimeMillis() >= asideUntil
    override val deviceId: String? get() = engine?.deviceId
    override val holdsPlayback: Boolean get() = engine?.now?.value != null

    private fun setAside(why: String) {
        asideUntil = System.currentTimeMillis() + ASIDE_MS
        System.err.println("engine left aside, the page plays: $why")
        scope.launch { runCatching { close() } }
    }

    private suspend fun ready(): NativeEngine = lock.withLock {
        engine?.let { return it }
        val engineHttp = OkHttpEngineHttp(http)
        val p = EmePlayer(engineHttp).also { player = it }
        // The player page, in a tab of the browser the Web Player page runs in.
        withContext(Dispatchers.IO) { http.newCall(Request.Builder().url("$cdp/json/new?${p.pageUrl}").put(RequestBody.EMPTY).build()).execute().close() }
        withTimeout(PAGE_MS) { while (!p.pageReady) delay(50) }
        val e = NativeEngine(engineHttp, DesktopTokens(api.http), OkHttpEngineSockets(http), p, DesktopEnvironment, DesktopTokens.config(api.http, userAgent), scope)
        scope.launch {
            e.events.collect { ev ->
                when (ev) {
                    is EngineEvent.TrackLoading, is EngineEvent.Queued, is EngineEvent.Failure, is EngineEvent.AdBreak -> DesktopLog.line("engine: $ev")
                    else -> {}
                }
                if (ev is EngineEvent.Failure && ev.message.startsWith("player:")) setAside(ev.message)
            }
        }
        e.start()
        engine = e
        e
    }

    suspend fun close() = lock.withLock {
        engine?.let { runCatching { it.close() } }
        player?.close()
        engine = null; player = null
    }

    override suspend fun play(contextUri: String, trackUri: String?, index: Int?, positionMs: Long?, order: List<String>?, shuffle: Boolean?) {
        val e = runCatching { ready() }.getOrElse { setAside("it did not start (${it.message})"); throw it }
        if (trackUri != null && trackUri != contextUri) e.play(contextUri, trackUri, index, order = order?.takeIf { it.isNotEmpty() }, shuffle = shuffle) else e.play(contextUri, shuffle = shuffle)
        if (positionMs != null && positionMs > 0) e.seekTo(positionMs)
    }
    override suspend fun pause() { engine?.pause() }
    override suspend fun resume() { ready().resume() }
    override suspend fun seek(positionMs: Long) { engine?.seekTo(positionMs) }
    override suspend fun next() { ready().skipNext() }
    override suspend fun previous() { ready().previous() }

    private companion object {
        const val ASIDE_MS = 15 * 60_000L
        const val PAGE_MS = 15_000L
    }
}
