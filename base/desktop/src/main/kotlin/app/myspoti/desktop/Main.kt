package app.myspoti.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window

import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * `myspoti [--cdp=http://localhost:9222] [--hidden]`
 *
 * `--cdp`: a browser already listening for DevTools is used instead of starting one.
 * `--hidden`: the browser is started with no window (a profile already signed in).
 * `--install=<zip or folder>`: installs that extension (what its manifest asks is granted).
 * `--ext-check=<track uri>`: plays that song, asks the installed extensions for its lyrics and
 * prints how many lines came (never the lines), then pauses: a check without a click.
 */
fun main(args: Array<String>) {
    // Before anything of AWT: the desktop's scale, which Java does not always see.
    DisplayScale.apply()
    val cdp = args.firstOrNull { it.startsWith("--cdp=") }?.substringAfter('=')
    val hidden = "--hidden" in args
    val install = args.firstOrNull { it.startsWith("--install=") }?.substringAfter('=')
    val extCheck = args.firstOrNull { it.startsWith("--ext-check=") }?.substringAfter('=')
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val session = Session(scope).also { it.start(cdp, hidden) }
    Runtime.getRuntime().addShutdownHook(Thread { session.close() })
    if ("--compose" !in args) return webWindow(session, scope, install, extCheck)
    governedApplication {
        Window(
            onCloseRequest = { session.close(); scope.cancel(); exitApplication() },
            title = S.appName,
            // The app's mark in the task bar and the window switcher.
            icon = @Suppress("DEPRECATION") androidx.compose.ui.res.painterResource("myspoti.png"),
            state = rememberWindowState(placement = androidx.compose.ui.window.WindowPlacement.Maximized, size = DpSize(1180.dp, 760.dp)),
        ) {
            DesktopWindow {
                val status by session.status.collectAsState()
                val ui = rememberCoroutineScope()
                Box(Modifier.fillMaxSize()) {
                    when (val s = status) {
                        Session.Status.Ready -> {
                            val model = remember {
                                Model(session.api!!, ui, session).also { m ->
                                    install?.let { path -> runCatching { m.extensions.install(java.io.File(path)) }.fold({ println("installed $path") }, { println("not installed: ${it.message}") }) }
                                    if (extCheck != null) scope.launch { extensionCheck(m, extCheck) }
                                }
                            }
                            // Extensions another device sent (by its QR code), installed once the window has its model.
                            val passed by DesktopPass.received.collectAsState()
                            androidx.compose.runtime.LaunchedEffect(passed) {
                                val p = passed ?: return@LaunchedEffect
                                DesktopPass.received.value = null
                                val failed = DesktopPass.installExtensions(model.extensions, p)
                                if (failed.isNotEmpty()) model.notice = S.passExtFailed(failed.joinToString())
                            }
                            // The desktop's media keys and panel player (MPRIS, Linux).
                            androidx.compose.runtime.DisposableEffect(model) {
                                val mpris = desktopMpris(model, scope)
                                onDispose { mpris?.close() }
                            }
                            App(model)
                        }
                        Session.Status.Welcome -> WelcomeScreen(session, Modifier.align(Alignment.Center))
                        Session.Status.SignIn -> SignInScreen(session, Modifier.align(Alignment.Center))
                        else -> Text(
                            when (s) {
                                Session.Status.NoBrowser -> S.noBrowser
                                is Session.Status.Failed -> S.startFailed(s.reason)
                                else -> S.starting
                            },
                            Modifier.align(Alignment.Center).widthIn(max = 460.dp).padding(24.dp),
                            color = Theme.muted, fontSize = 16.sp, lineHeight = 24.sp, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

private suspend fun extensionCheck(m: Model, uri: String) {
    runCatching {
        m.api.player.play(uri)
        val item = withTimeoutOrNull(30_000) { while (m.api.player.state.value?.let { it.item != null && !it.isPaused } != true) delay(300); m.api.player.state.value?.item }
        if (item == null) { println("ext-check: the song did not start"); return }
        val l = m.extensions.lyrics(item)
        println("ext-check: ${item.uri} lyrics ${l?.lines?.size ?: 0} lines, synced=${l?.synced}, provider=${l?.provider}; errors=${m.extensions.installed.mapNotNull { x -> x.error?.let { x.id + ": " + it } }}")
        delay(4_000)
        m.api.player.pause()
        println("ext-check: done")
    }.onFailure { println("ext-check failed: ${it.message}") }
}

/** The window's player told to the Linux desktop (media keys, panel, lock screen); null elsewhere or without a session bus. */
private fun desktopMpris(model: Model, scope: kotlinx.coroutines.CoroutineScope): Mpris? {
    if (!Platform.isLinux) return null
    // The window's player: the extensions' songs while they play, else the account's.
    fun now() = model.state.value
    // Another device of the account plays (the phone): the computer is no player of the desktop's
    // then. Told as one, it was given the keys meant for the computer — a Bluetooth headset's
    // buttons relayed by mpris-proxy, the media keys, the panel — and sent them to the account:
    // the phone's song paused, then this computer's last list played there (17 Nov. 2026).
    val elsewhere = (model.api.player as? app.myspoti.spotify.SpotifyPlayer)?.playsElsewhere
    fun here() = model.local.active.value || elsewhere?.value != true
    fun ifHere(what: String, act: () -> Unit) {
        if (here()) act() else System.err.println("mpris: $what ignored, another device of the account plays")
    }
    val mpris = Mpris(object : Mpris.Controls {
        override fun playPause() = ifHere("play/pause") { model.toggle() }
        override fun play() = ifHere("play") { model.resume() }
        override fun pause() = ifHere("pause") { model.pause() }
        override fun next() = ifHere("next") { model.next() }
        override fun previous() = ifHere("previous") { model.previous() }
        override fun positionUs(): Long = (now()?.positionAt(System.currentTimeMillis()) ?: 0L) * 1000
        override fun seekBy(deltaUs: Long) = ifHere("seek") { model.seek(((positionUs() + deltaUs) / 1000).coerceAtLeast(0)) }
        override fun seekTo(positionUs: Long) = ifHere("seek") { model.seek((positionUs / 1000).coerceAtLeast(0)) }
    })
    if (!mpris.start()) return null
    scope.launch {
        var before: app.myspoti.api.PlayerState? = null
        val away = elsewhere ?: kotlinx.coroutines.flow.MutableStateFlow(false)
        kotlinx.coroutines.flow.combine(model.state, away, model.local.active) { s, far, local -> if (far && !local) null else s }.collect { s ->
            val i = s?.item
            // Nothing told while another device plays: "Stopped", so the desktop sends its keys elsewhere.
            mpris.update(i?.let(::mprisTrack), playing = s != null && !s.isPaused, buffering = s?.isBuffering == true)
            // A jump within the same song (a seek here, on the phone or by a key) is told as Seeked:
            // the desktop and what reads it (a status in a chat app) count the position on from the
            // last one they had and would drift from the song otherwise.
            val b = before
            if (s != null && b != null && i != null && b.item?.uri == i.uri) {
                val t = System.currentTimeMillis()
                val at = s.positionAt(t)
                if (kotlin.math.abs(at - b.positionAt(t)) > 1_500) mpris.seeked(at * 1000)
            }
            before = s
        }
    }
    return mpris
}

/** The song as MPRIS tells it: its id, names, length in microseconds, cover and, for the account's songs, its web address. */
internal fun mprisTrack(i: app.myspoti.api.NowPlaying) = Mpris.Track(
    i.uri.substringAfterLast(':'), i.name, i.artists.map { it.name }, i.album?.name.orEmpty(), i.durationMs * 1000, i.imageUrl,
    url = i.uri.split(':').takeIf { it.size == 3 && it[0] == "spotify" && it[1] in setOf("track", "episode") }?.let { "https://open.spotify.com/${it[1]}/${it[2]}" },
)

/**
 * The window as a web page in a browser's app window ([WebUi]); the Compose window stays behind
 * `--compose`. The app ends with the window.
 */
private fun webWindow(session: Session, scope: CoroutineScope, install: String?, extCheck: String?) {
    var mpris: Mpris? = null
    val web = WebUi(session, scope) { m ->
        install?.let { path -> runCatching { m.extensions.install(java.io.File(path)) }.fold({ println("installed $path") }, { println("not installed: ${it.message}") }) }
        if (extCheck != null) scope.launch { extensionCheck(m, extCheck) }
        // Extensions another device sent (by its QR code), installed once there is a model.
        scope.launch {
            DesktopPass.received.collect { p ->
                if (p == null) return@collect
                DesktopPass.received.value = null
                val failed = DesktopPass.installExtensions(m.extensions, p)
                if (failed.isNotEmpty()) m.notice = S.passExtFailed(failed.joinToString())
            }
        }
        // The desktop's media keys and panel player (MPRIS, Linux).
        mpris = desktopMpris(m, scope)
    }.start()
    System.err.println("window: ${web.address.substringBefore("?")}")
    val started = System.currentTimeMillis()
    val window = WebUi.openWindow(web.address)
    if (window == null) {
        System.err.println(S.noBrowser)
        session.close(); web.stop(); kotlin.system.exitProcess(1)
    }
    window.waitFor()
    // A browser already running on the window's profile takes the address and its process ends at
    // once: the app's window is that one's then, and this run has none of its own.
    if (System.currentTimeMillis() - started < 3_000) System.err.println("window: handed to a browser already running on the window's profile")
    mpris?.close()
    web.stop()
    session.close()
    scope.cancel()
    kotlin.system.exitProcess(0)
}
