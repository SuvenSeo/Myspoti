package app.myspoti.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.myspoti.api.NowPlaying
import app.myspoti.api.sync.ListenSyncHost
import app.myspoti.api.sync.LocalNow
import app.myspoti.api.sync.SyncTrack
import app.myspoti.spotify.SpotifyApi
import app.myspoti.spotify.sync.SpotifyApiPage
import app.myspoti.spotify.sync.SpotifyListenSync
import app.myspoti.spotify.sync.SpotifySyncRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.io.File

/**
 * "Count extension plays on your account" on a desktop, as on the phone ([SpotifyListenSync]): while
 * the extensions' player ([ExtensionPlayer]) plays a song, the Web Player page of the app's browser
 * plays it too, unheard, so the listen counts on the account and the account's other devices see it
 * (and steer it: their commands come back to the extensions' player). Off unless the user turns it on.
 */
class DesktopListenSync(
    private val api: SpotifyApi,
    private val local: ExtensionPlayer,
    private val scope: CoroutineScope,
    /** The native engine leaves the account's devices: the page's play must be the page's own. */
    private val leaveEngine: () -> Unit,
    /** A song another device picked, or the account's song back here: played through the extensions. */
    private val playThroughExtensions: (NowPlaying, String?) -> Unit,
) {
    private val flag = File(Browser.dataDir, "listen-mirror")

    /** The user's setting. */
    var enabled by mutableStateOf(flag.isFile)
        private set

    fun turn(on: Boolean) {
        enabled = on
        runCatching { if (on) flag.writeText("") else flag.delete() }
        sync.refresh()
    }

    private val host = object : ListenSyncHost {
        override fun local(): LocalNow? = local.state.value?.takeIf { local.active.value }?.let { s ->
            val item = s.item ?: return null
            LocalNow(
                track = trackOf(item), live = true, playing = !s.isPaused,
                positionMs = s.positionAt(System.currentTimeMillis()), durationMs = item.durationMs,
                buffering = s.isBuffering, audible = !s.isPaused && !s.isBuffering,
                previous = s.previous?.let(::trackOf), next = s.next?.let(::trackOf), contextUri = s.contextUri.orEmpty(),
            )
        }
        override fun queued(): List<SyncTrack> = local.queue.value?.nextUp.orEmpty().map(::trackOf)
        override val localActive: Boolean get() = local.active.value
        override val routing: Boolean get() = false
        override val enabled: Boolean get() = this@DesktopListenSync.enabled
        override val dataSaver: Boolean get() = false
        override val engineIntended: Boolean get() = false
        override fun pause() = local.pause()
        override fun resume() = local.resume()
        override fun seekTo(ms: Long) = local.seek(ms)
        override fun next() { local.next() }
        override fun previous() { local.previous() }
        override fun stop() = local.stop()
        override fun playRemotePick(item: NowPlaying, contextUri: String?, positionMs: Long) = playThroughExtensions(item, contextUri)
        override fun playHereAgain() { api.player.state.value?.item?.let { playThroughExtensions(it, api.player.state.value?.contextUri) } }
        override fun syncRunning(on: Boolean) { if (on) leaveEngine() }
        override fun log(line: String) = System.err.println("listen sync: $line")
    }

    val sync = SpotifyListenSync(
        page = SpotifyApiPage(api = { api }),
        host = host, scope = scope, clock = { System.nanoTime() / 1_000_000 },
    )

    init {
        sync.attach()
        // The extensions' player: every change of song, play, pause, position and its queue.
        scope.launch {
            combine(local.active, local.state) { on, s -> if (on) s else null }.collect { s ->
                host.local()?.let(sync::onLocal) ?: if (s == null && sync.running) sync.stop("the extensions' player stopped") else Unit
            }
        }
        scope.launch { local.queue.collect { if (local.active.value) sync.localQueueChanged(host.queued()) } }
        // The page's states while the sync holds it: another device's commands, or the sync's own echo.
        scope.launch { api.player.state.collect { s -> if (s != null && sync.running) sync.onProviderState(s) } }
    }

    private fun trackOf(i: NowPlaying) = SyncTrack(
        ids = i.uri.takeIf { it.startsWith("spotify:track:") }?.let { mapOf(SpotifySyncRules.PROVIDER to it.substringAfterLast(':')) }.orEmpty(),
        title = i.name, artists = i.artists.map { it.name }, durationMs = i.durationMs,
    )
}
