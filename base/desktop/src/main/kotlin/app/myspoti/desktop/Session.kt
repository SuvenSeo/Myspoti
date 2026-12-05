package app.myspoti.desktop

import app.myspoti.api.MyspotiApi
import app.myspoti.host.cdp.CdpBrowser
import app.myspoti.host.cdp.CdpHost
import app.myspoti.spotify.SpotifyApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The account's session: the browser, the page in it and the API on that page. One per run of
 * the app; [status] tells the window what to show until [api] is there.
 *
 * The first run (no profile signed in yet) waits on the welcome screen: the user picks how to
 * sign in. A sign-in opens the browser's own window, as large as the screen, on the account's
 * sign-in page; once the browser holds the account's session the window closes and the browser
 * goes on with no window, on the same profile, for every later run.
 */
class Session(private val scope: CoroutineScope) {
    sealed interface Status {
        data object Starting : Status
        /** No Chrome or Chromium found on this computer. */
        data object NoBrowser : Status
        /** Nobody signed in on this computer yet: the welcome screen, where the user picks how. */
        data object Welcome : Status
        /** The browser's window is open on the sign-in page. */
        data object SignIn : Status
        data object Ready : Status
        data class Failed(val reason: String) : Status
    }

    private val _status = MutableStateFlow<Status>(Status.Starting)
    val status: StateFlow<Status> = _status

    @Volatile var api: MyspotiApi? = null
        private set
    private var browser: Browser.Running? = null

    /** The listen mirror starts: the native engine stops and leaves the account's devices, the page plays (the next play of the account's songs starts it again). */
    fun leaveEngine() { audio?.let { a -> scope.launch { runCatching { a.close() } } } }

    /** The DevTools address of the browser the app runs (the extensions' player opens a page there); null without one. */
    val browserEndpoint: String? get() = browser?.endpoint
    private var host: CdpHost? = null
    private var audio: DesktopAudio? = null
    private var signIn: Job? = null
    /** Left once this computer's browser profile has signed in: the browser then starts with no window. */
    private val signedInMark = java.io.File(Browser.dataDir, "signed-in")

    /** [cdp]: a browser already listening (`--cdp=http://localhost:9222`, for tests); else the app starts one. */
    fun start(cdp: String?, hidden: Boolean) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                when {
                    cdp != null || hidden || signedInMark.exists() -> open(cdp, hidden)
                    Browser.find() == null -> _status.value = Status.NoBrowser
                    else -> _status.value = Status.Welcome
                }
            }.onFailure { fail(it) }
        }
    }

    private fun fail(t: Throwable) { _status.value = Status.Failed(t.message ?: t.javaClass.simpleName) }

    /**
     * The sign-in, from the welcome screen: the browser's window on the account's sign-in page.
     * Signed in when the browser holds the account's session cookie, whichever page or popup the
     * sign-in went through; closing the window without signing in goes back to the welcome screen.
     */
    fun signIn() {
        if (signIn?.isActive == true) return
        signIn = scope.launch(Dispatchers.IO) {
            runCatching {
                val binary = Browser.find() ?: run { _status.value = Status.NoBrowser; return@launch }
                val running = Browser.start(binary, hidden = false) ?: run { _status.value = Status.Failed("the browser did not start"); return@launch }
                browser = running
                _status.value = Status.SignIn
                while (true) {
                    if (!running.alive) { browser = null; _status.value = Status.Welcome; return@launch }
                    if (runCatching { SESSION_COOKIE in CdpBrowser.cookieNames(running.endpoint, DOMAIN) }.getOrDefault(false)) {
                        // The time for the sign-in page to finish its own redirects (and write the rest).
                        delay(SETTLE_MS)
                        runCatching { signedInMark.writeText("") }
                        running.stop(); browser = null
                        delay(RESTART_MS)
                        _status.value = Status.Starting
                        open(null, hidden = true)
                        return@launch
                    }
                    delay(SIGN_IN_POLL_MS)
                }
            }.onFailure { if (it !is kotlinx.coroutines.CancellationException) fail(it) }
        }
    }

    /** Back to the welcome screen from a sign-in left halfway: its window is closed. */
    fun cancelSignIn() {
        signIn?.cancel(); signIn = null
        browser?.stop(); browser = null
        _status.value = Status.Welcome
    }

    private suspend fun open(cdp: String?, hidden: Boolean) {
        val binary = if (cdp != null) null else Browser.find() ?: run { _status.value = Status.NoBrowser; return }
        val running = if (binary == null) Browser.Running(cdp!!, Browser.userAgentAt(cdp).ifBlank { null }, null)
            // Signed in: the browser plays as well with no window.
            else Browser.start(binary, hidden = true) ?: run { _status.value = Status.Failed("the browser did not start"); return }
        browser = running
        val host = CdpHost.connect(running.endpoint).also { host = it }
        val api = SpotifyApi(host, scope, language = Language.current, userAgent = running.userAgent)
        // Every load of the page (a sign-in, a reload of its own) needs the bridge again.
        scope.launch { while (true) { host.awaitLoad(); runCatching { api.onPageLoaded() } } }
        runCatching { api.onPageLoaded() }
        if (withTimeoutOrNull(READY_MS) { api.awaitReady() } == null || !signedIn(api)) {
            if (binary != null) {
                // Signed out since (the session ended, or another device signed it out): the welcome screen again.
                signedInMark.delete()
                runCatching { host.close() }; this.host = null
                running.stop(); browser = null
                _status.value = Status.Welcome
                return
            }
            // A browser of the tests' own (`--cdp`): signed in there, by hand.
            _status.value = Status.SignIn
            while (true) {
                delay(SIGN_IN_POLL_MS)
                withTimeoutOrNull(READY_MS) { api.awaitReady() }
                if (signedIn(api)) break
            }
        }
        if (binary != null) runCatching { signedInMark.writeText("") }
        // The account's audio: the native engine, through a player page in the same browser.
        val audio = DesktopAudio(api, running.endpoint, running.userAgent.orEmpty(), scope).also { audio = it }
        api.player.audio = audio
        api.devices.ownDeviceId = { audio.deviceId }
        this.api = api
        _status.value = Status.Ready
    }

    /**
     * Puts another device's web session (its cookies on spotify.com) in this browser and loads the
     * page again: a sign-in waiting goes on by itself. From the welcome screen (no browser yet), the
     * cookies go into the profile through a browser with no window, which then opens the account.
     * False when they could not be put anywhere.
     */
    suspend fun applyCookies(cookies: List<Pair<String, String>>): Boolean {
        host?.let { h ->
            h.setCookies(cookies, ".$DOMAIN")
            signedInMark.delete()
            h.reload()
            return true
        }
        signIn?.cancel(); signIn = null
        browser?.let { it.stop(); browser = null; delay(RESTART_MS) }
        val binary = Browser.find() ?: return false
        // The screen stays as it is meanwhile: its code answers the phone, then shows what came.
        val running = Browser.start(binary, hidden = true) ?: run { _status.value = Status.Welcome; return false }
        val ok = runCatching {
            val h = CdpHost.connect(running.endpoint)
            try { h.setCookies(cookies, ".$DOMAIN") } finally { runCatching { h.close() } }
        }.isSuccess
        running.stop()
        if (!ok) { _status.value = Status.Welcome; return false }
        runCatching { signedInMark.writeText("") }
        scope.launch(Dispatchers.IO) {
            delay(SHOW_RECEIVED_MS)
            _status.value = Status.Starting
            runCatching { open(null, hidden = true) }.onFailure { fail(it) }
        }
        return true
    }

    private suspend fun signedIn(api: MyspotiApi): Boolean = withContext(Dispatchers.IO) { runCatching { api.users.me() }.isSuccess }

    fun close() {
        signIn?.cancel()
        runCatching { kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeoutOrNull(3_000) { audio?.close() } } }
        runCatching { host?.close() }
        runCatching { browser?.stop() }
    }

    private companion object {
        const val READY_MS = 25_000L
        const val SIGN_IN_POLL_MS = 1_500L
        /** After the cookie comes, the time for the sign-in page to finish its own redirects. */
        const val SETTLE_MS = 2_500L
        const val SESSION_COOKIE = "sp_dc"
        const val DOMAIN = "spotify.com"
        const val RESTART_MS = 800L
        /** How long "Received from …" stays before the app goes on. */
        const val SHOW_RECEIVED_MS = 1_500L
    }
}
