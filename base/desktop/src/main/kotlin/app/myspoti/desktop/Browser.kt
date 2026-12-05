package app.myspoti.desktop

import java.io.File
import java.net.HttpURLConnection
import java.net.URI

/**
 * The user's own Chrome or Chromium, started with a profile of the app's and DevTools on a port
 * the browser picks itself: the account's Web Player runs in it (it has the DRM module the audio
 * needs), driven as the integration tests drive it (`:host-cdp`). The browser is the user's
 * installed one, so nothing identifies the app to the service: what it sees is that browser.
 */
object Browser {
    val isWindows: Boolean get() = Platform.isWindows

    /** Where the app keeps its files: `$XDG_DATA_HOME/myspoti`, `%LOCALAPPDATA%\Myspoti`. */
    val dataDir: File by lazy {
        val home = System.getProperty("user.home")
        val current = File(Platform.dataDirPath(Platform.os, System::getenv, home))
        val previous = Platform.previousDataDirPaths(Platform.os, System::getenv, home)
            .map(::File).firstOrNull { it.isDirectory }
        (previous?.let { Platform.takeOver(current, it) } ?: current).apply { mkdirs() }
    }

    /** The browser to use: `MYSPOTI_BROWSER` (or the older `NEWSPRINT_BROWSER`) when set, else the first known one installed. */
    fun find(env: (String) -> String? = System::getenv): File? {
        for (v in listOf("MYSPOTI_BROWSER", "NEWSPRINT_BROWSER")) env(v)?.let(::File)?.takeIf { it.canExecute() }?.let { return it }
        if (isWindows) return Platform.findWindowsBrowser(env)?.let(::File)
        return Platform.findUnixBrowser(env)
    }

    /** A browser reachable over DevTools at [endpoint]; [process] is null when the app did not start it. */
    class Running(val endpoint: String, val userAgent: String?, private val process: Process?) {
        /** False once the browser the app started has gone (its window closed by the user). */
        val alive: Boolean get() = process?.isAlive ?: (versionAt(endpoint) != null)
        fun stop() {
            process?.let { p ->
                // Windows ends a process on the spot, with no time to write the profile (the cookies
                // of a sign-in just made): the browser is asked to close first, as SIGTERM does on Linux.
                if (isWindows && p.isAlive) { askToClose(endpoint); runCatching { p.waitFor(4, java.util.concurrent.TimeUnit.SECONDS) } }
                p.descendants().forEach { it.destroy() }; p.destroy()
            }
        }
    }

    /** DevTools' `Browser.close` on the browser at [endpoint]: it closes by itself, its profile written. */
    private fun askToClose(endpoint: String) = runCatching {
        val c = URI("$endpoint/json/version").toURL().openConnection() as HttpURLConnection
        c.connectTimeout = 800; c.readTimeout = 1500
        val ws = Regex("\"webSocketDebuggerUrl\"\\s*:\\s*\"([^\"]*)\"").find(c.inputStream.bufferedReader().use { it.readText() })?.groupValues?.get(1) ?: return@runCatching
        val done = java.util.concurrent.CountDownLatch(1)
        val client = okhttp3.OkHttpClient()
        client.newWebSocket(okhttp3.Request.Builder().url(ws).build(), object : okhttp3.WebSocketListener() {
            override fun onOpen(webSocket: okhttp3.WebSocket, response: okhttp3.Response) { webSocket.send("""{"id":1,"method":"Browser.close"}""") }
            override fun onMessage(webSocket: okhttp3.WebSocket, text: String) { done.countDown() }
            override fun onClosed(webSocket: okhttp3.WebSocket, code: Int, reason: String) { done.countDown() }
            override fun onFailure(webSocket: okhttp3.WebSocket, t: Throwable, response: okhttp3.Response?) { done.countDown() }
        })
        done.await(2, java.util.concurrent.TimeUnit.SECONDS)
        client.dispatcher.executorService.shutdown()
    }

    private fun versionAt(endpoint: String): String? = endpoint.substringAfterLast(':').toIntOrNull()?.let(::versionOf)

    /**
     * Starts [binary] on the app's profile, or joins the one already running on it (a second
     * window of the app). [hidden]: no window at all (a signed-in profile only: a sign-in needs one).
     * Null when DevTools did not come up within [waitMs].
     */
    fun start(binary: File, hidden: Boolean, waitMs: Long = 20_000): Running? {
        val profile = File(dataDir, "browser").apply { mkdirs() }
        val portFile = File(profile, "DevToolsActivePort")
        portOf(portFile)?.let { p -> versionOf(p)?.let { return Running("http://127.0.0.1:$p", it, null) } }
        portFile.delete()
        val args = buildList {
            add(binary.path)
            add("--user-data-dir=${profile.path}")
            add("--remote-debugging-port=0")
            add("--no-first-run"); add("--no-default-browser-check")
            // The page plays without a tap of the user in it.
            add("--autoplay-policy=no-user-gesture-required")
            // Less memory for a page nobody looks at: no extensions, no background pages of them, one renderer.
            add("--disable-extensions"); add("--disable-background-networking"); add("--renderer-process-limit=1")
            add("--disable-features=Translate,MediaRouter")
            // The page in the window's language (the account's own texts, what the page answers in).
            add("--lang=${Language.current}")
            // A sign-in: the account's sign-in page at once, in a window as large as the screen.
            if (hidden) add("--headless=new") else { add("--start-maximized"); add("--app=$SIGN_IN") }
            if (hidden) add(WEB_PLAYER)
        }
        val process = ProcessBuilder(args).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        val until = System.currentTimeMillis() + waitMs
        while (System.currentTimeMillis() < until) {
            val port = portOf(portFile)
            val ua = port?.let(::versionOf)
            if (port != null && ua != null) return Running("http://127.0.0.1:$port", ua, process)
            if (!process.isAlive && port == null) break
            Thread.sleep(150)
        }
        process.destroy()
        return null
    }

    /** The User-Agent of the browser listening at [endpoint] (`http://host:port`), "" when it does not answer. */
    fun userAgentAt(endpoint: String): String = runCatching {
        val c = URI("$endpoint/json/version").toURL().openConnection() as HttpURLConnection
        c.connectTimeout = 800; c.readTimeout = 1500
        c.inputStream.bufferedReader().use { it.readText() }.let(::userAgentIn)
    }.getOrDefault("")

    private fun portOf(file: File): Int? = runCatching { file.readLines().firstOrNull()?.trim()?.toInt() }.getOrNull()

    /** The browser's own User-Agent when DevTools answers on [port], else null. */
    private fun versionOf(port: Int): String? = runCatching {
        val c = URI("http://127.0.0.1:$port/json/version").toURL().openConnection() as HttpURLConnection
        c.connectTimeout = 400; c.readTimeout = 800
        c.inputStream.bufferedReader().use { it.readText() }.let(::userAgentIn)
    }.getOrNull()

    /** The "User-Agent" of DevTools' `/json/version` answer, without "Headless" in it (a hidden browser names itself so). */
    internal fun userAgentIn(versionJson: String): String =
        Regex("\"User-Agent\"\\s*:\\s*\"([^\"]*)\"").find(versionJson)?.groupValues?.get(1).orEmpty().replace("HeadlessChrome", "Chrome")

    const val WEB_PLAYER = "https://open.spotify.com/"
    /** The account's sign-in page, back to the Web Player once signed in. */
    const val SIGN_IN = "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F"
}
