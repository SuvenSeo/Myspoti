package app.myspoti.desktop

import app.myspoti.api.Album
import app.myspoti.api.Artist
import app.myspoti.api.ArtistRef
import app.myspoti.api.Image
import app.myspoti.api.LibraryItem
import app.myspoti.api.MediaCard
import app.myspoti.api.MediaKind
import app.myspoti.api.NowPlaying
import app.myspoti.api.Playlist
import app.myspoti.api.PlayerState
import app.myspoti.api.Queue
import app.myspoti.api.Repeat
import app.myspoti.api.Track
import app.myspoti.api.best
import app.myspoti.pass.PassServer
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * The window as a web page: the app's model served on 127.0.0.1 to a browser window (`--app`).
 * The Compose window drew every frame on the AWT thread and fell to 5–20 frames a second while
 * scrolling a maximized window on Linux (a 3K screen at 200 %, an Intel UHD 620; Compose's own
 * issues #302, #1345, #1955); a browser scrolls on its compositor thread, on the GPU, whatever the
 * page's thread does, and speaks Wayland and fractional scales natively.
 *
 * Every request carries the session's secret (a cookie set by the first address, which has it in
 * its query) and must be addressed to 127.0.0.1 itself: no other page or program of the computer
 * drives the account through it.
 */
class WebUi(private val session: Session, private val scope: CoroutineScope, private val onModel: (Model) -> Unit) {
    private val token = ByteArray(24).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    private val server: HttpServer = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 64)
    private val port get() = server.address.port
    @Volatile var model: Model? = null
        private set

    /** The songs of a list shown in the page, as they were read: a row played is played within them. */
    private val lists = ConcurrentHashMap<String, MutableList<Track>>()

    // The phone's setup by its QR code, offered while nobody is signed in (as the welcome screen did).
    @Volatile private var pass: PassServer? = null
    @Volatile private var passInvite: String? = null
    @Volatile private var passDone: String? = null
    @Volatile private var passFailed = false
    @Volatile private var passLost = false
    @Volatile private var devicesReadAt = 0L

    val address: String get() = "http://127.0.0.1:$port/?t=$token"

    fun start(): WebUi {
        server.executor = Executors.newCachedThreadPool { r -> Thread(r, "webui").apply { isDaemon = true } }
        server.createContext("/") { ex -> runCatching { handle(ex) }.onFailure { runCatching { send(ex, 500, "text/plain", (it.message ?: "error").toByteArray()) } } }
        server.start()
        scope.launch {
            session.status.collect { s ->
                if (s == Session.Status.Ready && model == null) model = Model(session.api!!, scope, session).also(onModel)
                if (s == Session.Status.Welcome || s == Session.Status.SignIn) startPass() else stopPass()
            }
        }
        return this
    }

    fun stop() { stopPass(); server.stop(0) }

    /**
     * A QR code that answers: a server that ended (its 10 minutes passed, or the network was not
     * there yet) is replaced by a new one, with a new code, as long as the welcome screen shows.
     */
    @Synchronized
    private fun startPass() {
        if (pass != null) return
        val name = runCatching { InetAddress.getLocalHost().hostName }.getOrNull().orEmpty().ifBlank { S.appName }
        var self: PassServer? = null
        val server = runCatching {
            PassServer(name, onPayload = { p ->
                DesktopLog.line("pass: received from ${p.from.take(30)}: ${p.cookies.size} cookies, ${p.extensions.size} extensions")
                DesktopPass.take(session, p).also { DesktopLog.line("pass: ${if (it) "applied" else "not applied"}") }
            }, onDone = { p ->
                if (p != null) passDone = p.from.ifBlank { "?" }
                else renewPass(self)
            }).also { self = it }.start()
        }.onFailure { DesktopLog.line("pass: no server: ${it.message ?: it.javaClass.simpleName}") }.getOrNull()
        pass = server
        passFailed = server == null
        passInvite = server?.invite?.toText()
        if (server != null) {
            DesktopLog.line("pass: waiting on ${server.invite.host}:${server.invite.port}")
            // A session received that did not sign in (the welcome screen again): said above the new code.
            if (passDone != null) { passLost = true; DesktopLog.line("pass: the session received did not sign in") }
            passDone = null
        } else scope.launch { delay(PASS_RETRY_MS); renewPass(null) }
    }

    /** [ended] ended by itself (or none could start): another one, if the welcome screen still shows. */
    @Synchronized
    private fun renewPass(ended: PassServer?) {
        if (ended != null && pass !== ended) return
        pass = null; passInvite = null
        val s = session.status.value
        if (s == Session.Status.Welcome || s == Session.Status.SignIn) startPass()
    }

    @Synchronized
    private fun stopPass() { val p = pass; pass = null; passInvite = null; p?.let { runCatching { it.stop() } } }

    // --- Requests -------------------------------------------------------------------------------

    private fun handle(ex: HttpExchange) {
        // Only 127.0.0.1 itself: a page of another site that resolves its name here is refused.
        val host = ex.requestHeaders.getFirst("Host").orEmpty()
        if (host != "127.0.0.1:$port" && host != "localhost:$port") return send(ex, 403, "text/plain", "no".toByteArray())
        val path = ex.requestURI.path
        val query = query(ex.requestURI.rawQuery)
        if (query["t"] == token) {
            ex.responseHeaders.add("Set-Cookie", "myspoti=$token; Path=/; HttpOnly; SameSite=Strict")
            ex.responseHeaders.add("Location", "/")
            return send(ex, 302, "text/plain", ByteArray(0))
        }
        val cookie = ex.requestHeaders["Cookie"].orEmpty().flatMap { it.split(';') }.map { it.trim() }.firstOrNull { it.startsWith("myspoti=") }?.substringAfter('=')
        if (cookie != token) return send(ex, 403, "text/plain", "no".toByteArray())
        when {
            path == "/" -> asset(ex, "index.html")
            path == "/myspoti.png" -> resource(ex, "myspoti.png", "image/png")
            path == "/fonts/inter.ttf" -> resource(ex, "fonts/inter.ttf", "font/ttf", cache = true)
            !path.startsWith("/api/") -> asset(ex, path.removePrefix("/"))
            path == "/api/events" -> events(ex)
            path == "/api/cmd" && ex.requestMethod == "POST" -> command(ex)
            else -> json(ex, data(path.removePrefix("/api/"), query))
        }
    }

    private fun query(raw: String?): Map<String, String> = raw.orEmpty().split('&').filter { it.isNotEmpty() }.associate {
        URLDecoder.decode(it.substringBefore('='), Charsets.UTF_8) to URLDecoder.decode(it.substringAfter('=', ""), Charsets.UTF_8)
    }

    private fun send(ex: HttpExchange, code: Int, type: String, body: ByteArray, cache: Boolean = false) {
        ex.responseHeaders.set("Content-Type", type)
        ex.responseHeaders.set("Cache-Control", if (cache) "private, max-age=86400" else "no-store")
        ex.responseHeaders.set("X-Content-Type-Options", "nosniff")
        ex.sendResponseHeaders(code, if (body.isEmpty()) -1 else body.size.toLong())
        if (body.isNotEmpty()) ex.responseBody.use { it.write(body) } else ex.close()
    }

    private fun json(ex: HttpExchange, value: JsonElement) = send(ex, 200, "application/json; charset=utf-8", value.toString().toByteArray())

    private fun asset(ex: HttpExchange, name: String) {
        if (!Regex("[a-z0-9_-]+\\.(html|js|css|svg)").matches(name)) return send(ex, 404, "text/plain", ByteArray(0))
        val type = when (name.substringAfterLast('.')) {
            "html" -> "text/html; charset=utf-8"; "js" -> "text/javascript; charset=utf-8"; "css" -> "text/css; charset=utf-8"; else -> "image/svg+xml"
        }
        resource(ex, "webui/$name", type)
    }

    private fun resource(ex: HttpExchange, name: String, type: String, cache: Boolean = false) {
        // Working on the window: its files read from [DEV_DIR] at every request (never set otherwise).
        DEV_DIR?.let { dir -> File(dir, name.removePrefix("webui/")).takeIf { it.isFile && name.startsWith("webui/") }?.let { return send(ex, 200, type, it.readBytes()) } }
        val bytes = WebUi::class.java.classLoader.getResourceAsStream(name)?.use { it.readBytes() } ?: return send(ex, 404, "text/plain", ByteArray(0))
        send(ex, 200, type, bytes, cache)
    }

    /** A read of the account (a page's data), answered as JSON; an error says so instead of failing the request. */
    private fun data(name: String, q: Map<String, String>): JsonElement {
        if (name == "strings") return strings()
        val m = model ?: return buildJsonObject { put("error", S.starting) }
        return runCatching { runBlocking(Dispatchers.IO) { withTimeout(45_000) { read(m, name, q) } } }
            .getOrElse { buildJsonObject { put("error", it.message ?: S.failed) } }
    }

    private suspend fun read(m: Model, name: String, q: Map<String, String>): JsonElement = when (name) {
        "home" -> m.api.home.feed().let { f ->
            buildJsonObject {
                put("greeting", f.greeting)
                put("shelves", JsonArray(f.shelves.filter { it.items.isNotEmpty() }.map { s ->
                    buildJsonObject { put("title", s.title); put("items", JsonArray(s.items.map(::card))) }
                }))
            }
        }
        "search" -> {
            val text = q["q"].orEmpty().trim()
            val r = m.api.search.all(text, limit = 10)
            lists["search:$text"] = r.tracks.items.toMutableList()
            buildJsonObject {
                put("list", "search:$text")
                put("tracks", JsonArray(r.tracks.items.map(::track)))
                put("artists", JsonArray(r.artists.items.map(::artist)))
                put("albums", JsonArray(r.albums.items.map(::album)))
                put("playlists", JsonArray(r.playlists.items.map(::playlist)))
            }
        }
        "library" -> buildJsonObject {
            put("items", JsonArray(m.libraryItems(q["folder"], refresh = q["reload"] == "1").map(::libraryItem)))
        }
        "collection" -> collection(m, q["uri"].orEmpty(), q["offset"]?.toIntOrNull() ?: 0)
        "artist" -> {
            val uri = q["uri"].orEmpty()
            val p = m.api.catalog.artistPage(uri)
            lists["artist:$uri"] = p.topTracks.map { it.track }.toMutableList()
            buildJsonObject {
                put("artist", artist(p.artist))
                put("header", img(p.headerImages.ifEmpty { p.artist.images }, 1400))
                put("list", "artist:$uri")
                put("top", JsonArray(p.topTracks.map { t -> JsonObject(track(t.track) + ("plays" to JsonPrimitive(t.playcount))) }))
                put("releases", JsonArray(p.popularReleases.map(::album)))
                put("appearsOn", JsonArray(p.appearsOn.map(::album)))
                put("related", JsonArray(p.related.map(::artist)))
            }
        }
        "queue" -> queue(m.queue.value)
        "lyrics" -> lyrics(m, q["uri"].orEmpty())
        "saved" -> buildJsonObject {
            val many = q["uris"]?.split(',')?.filter { it.startsWith("spotify:track:") }?.take(500)
            if (many != null) {
                // A list's songs, fifty at a time (the library's own page size): which are liked.
                val answers = many.chunked(50).flatMap { part -> m.api.library.contains(part).let { a -> part.indices.map { a.getOrNull(it) == true } } }
                put("uris", JsonArray(many.map(::JsonPrimitive)))
                put("saved", JsonArray(answers.map(::JsonPrimitive)))
            } else put("saved", m.api.library.contains(listOf(q["uri"].orEmpty())).firstOrNull() == true)
        }
        "volume" -> buildJsonObject { put("volume", m.api.player.volume()) }
        // Spotify Connect's devices of the account: where playback can go.
        "devices" -> {
            runCatching { m.api.devices.refresh() }
            buildJsonObject {
                put("devices", JsonArray(m.api.devices.devices.value.map { d ->
                    buildJsonObject { put("id", d.id); put("name", d.name); put("type", d.type); put("active", d.active); put("local", d.local) }
                }))
                put("here", m.local.active.value)
            }
        }
        // The playlists a song can be added to (the account's own and the collaborative ones).
        "editable" -> buildJsonObject {
            put("playlists", JsonArray(m.api.playlists.editable().map { pl ->
                buildJsonObject { put("uri", pl.uri); put("title", pl.name); put("image", img(pl.images, 96)) }
            }))
        }
        "extensions" -> extensions(m)
        "store" -> { if (m.extensions.store == null || q["reload"] == "1") m.extensions.loadStore(); extensions(m) }
        else -> buildJsonObject { put("error", "unknown: $name") }
    }

    private suspend fun collection(m: Model, uri: String, offset: Int): JsonElement {
        val album = uri.startsWith("spotify:album:")
        val liked = uri == Screen.LIKED
        val (items, next) = when {
            liked -> m.api.library.likedTracks(offset, 50).let { p -> p.items.map { it.track } to p.nextOffset }
            album -> m.api.catalog.albumTracks(uri, offset, 50).let { it.items to it.nextOffset }
            else -> m.api.playlists.tracks(uri, offset, 100).let { it.items to it.nextOffset }
        }
        // The list as the page has it: page after page, from the start.
        val known = if (offset == 0) mutableListOf<Track>().also { lists[uri] = it } else lists.getOrPut(uri) { mutableListOf() }
        synchronized(known) { known.addAll(items) }
        return buildJsonObject {
            if (offset == 0) put("head", when {
                liked -> buildJsonObject { put("kind", "liked"); put("title", S.liked) }
                album -> m.api.catalog.album(uri).let { a ->
                    buildJsonObject {
                        put("kind", "album"); put("title", a.name); put("subtitle", a.artists.joinToString { it.name })
                        put("artists", refs(a.artists)); put("image", img(a.images, 600)); put("total", a.trackCount); put("year", a.releaseDate?.take(4))
                    }
                }
                else -> m.api.playlists.playlist(uri).let { p ->
                    buildJsonObject {
                        put("kind", "playlist"); put("title", p.name); put("subtitle", p.owner); put("description", p.description)
                        put("ownerUri", p.ownerUri)
                        put("image", img(p.images, 600)); put("total", p.trackCount)
                    }
                }
            })
            put("list", uri)
            put("tracks", JsonArray(items.map(::track)))
            put("next", next?.takeIf { it > offset })
        }
    }

    private suspend fun lyrics(m: Model, uri: String): JsonElement {
        val item = m.state.value?.item?.takeIf { it.uri == uri } ?: return buildJsonObject { put("lines", JsonArray(emptyList())) }
        if (!uri.startsWith("spotify:track:")) return buildJsonObject { put("lines", JsonArray(emptyList())) }
        // As the Compose panel chose: word by word first (the account's, else the open sources'),
        // then the account's line-timed ones, the extensions', the open sources' line-timed or plain.
        val l = coroutineScope {
            val open = async { runCatching { DesktopLyrics.open.find(uri.substringAfterLast(':'), item.name, item.artists.firstOrNull()?.name.orEmpty(), item.album?.name, item.durationMs) }.getOrNull() }
            val account = runCatching { m.api.extras.lyrics(uri) }.getOrNull()?.takeIf { it.lines.isNotEmpty() }
            if (account != null && account.lines.any { !it.words.isNullOrEmpty() }) {
                open.cancel()
                return@coroutineScope account
            }
            val o = open.await()
            when {
                o != null && o.wordSynced -> DesktopLyrics.toLyrics(o)
                account != null -> account
                else -> m.extensions.lyrics(item) ?: o?.let(DesktopLyrics::toLyrics)
            }
        }
        return buildJsonObject {
            put("uri", uri)
            put("synced", l?.synced == true)
            put("provider", l?.provider)
            put("lines", JsonArray(l?.lines.orEmpty().map { line ->
                buildJsonObject {
                    put("t", line.startMs)
                    put("text", line.text)
                    line.words?.takeIf { it.isNotEmpty() }?.let { words ->
                        put("words", JsonArray(words.map { word ->
                            buildJsonObject { put("t", word.startMs); put("text", word.text) }
                        }))
                    }
                }
            }))
        }
    }

    private fun extensions(m: Model): JsonElement {
        val ext = m.extensions
        return buildJsonObject {
            put("installed", JsonArray(ext.installed.toList().map { x ->
                buildJsonObject {
                    put("id", x.id); put("name", x.pkg.manifest.name); put("version", x.pkg.manifest.version)
                    put("enabled", x.enabled); put("error", x.error)
                    put("settings", JsonArray(x.pkg.manifest.localized(Language.current).settings.map { s ->
                        buildJsonObject {
                            put("key", s.key); put("type", s.type); put("label", s.label); put("description", s.description)
                            if (s.type != "button" && s.type != "secret") put("value", ext.settingText(x.id, s.key))
                            if (s.type == "choice") put("options", JsonArray(s.options.map { value ->
                                buildJsonObject { put("value", value); put("label", s.optionLabel(value)) }
                            }))
                        }
                    }))
                }
            }))
            put("store", ext.store?.let { list ->
                JsonArray(list.map { e ->
                    val have = ext.installed.firstOrNull { it.id == e.entry.id }
                    buildJsonObject {
                        put("id", e.entry.id); put("name", e.entry.name); put("author", e.entry.author); put("version", e.entry.version)
                        put("description", e.entry.description)
                        put("state", when { have == null -> "new"; e.entry.versionCode > have.pkg.manifest.versionCode -> "update"; else -> "installed" })
                    }
                })
            } ?: JsonNull)
            put("storeError", ext.storeError)
        }
    }

    // --- What changes on its own: the player, the queue, the notices ---------------------------

    /**
     * Server-sent events: the window's live state, sent when it changes (looked at five times a
     * second, which is the page's only cost while nothing changes), and a beat every 15 s.
     */
    private fun events(ex: HttpExchange) {
        ex.responseHeaders.set("Content-Type", "text/event-stream; charset=utf-8")
        ex.responseHeaders.set("Cache-Control", "no-store")
        ex.sendResponseHeaders(200, 0)
        val out = ex.responseBody
        var last = ""
        var beat = System.currentTimeMillis()
        try {
            while (true) {
                val now = live().toString()
                if (now != last) {
                    out.write("data: $now\n\n".toByteArray()); out.flush(); last = now; beat = System.currentTimeMillis()
                } else if (System.currentTimeMillis() - beat > 15_000) {
                    out.write(": beat\n\n".toByteArray()); out.flush(); beat = System.currentTimeMillis()
                }
                Thread.sleep(200)
            }
        } catch (_: Exception) {
            runCatching { ex.close() }
        }
    }

    private fun live(): JsonObject = buildJsonObject {
        val s = session.status.value
        put("status", when (s) {
            Session.Status.Starting -> "starting"; Session.Status.NoBrowser -> "noBrowser"; Session.Status.Welcome -> "welcome"
            Session.Status.SignIn -> "signIn"; Session.Status.Ready -> if (model != null) "ready" else "starting"; is Session.Status.Failed -> "failed"
        })
        (s as? Session.Status.Failed)?.let { put("failure", it.reason) }
        if (s == Session.Status.Welcome || s == Session.Status.SignIn) put("pass", buildJsonObject {
            put("qr", passInvite?.let(::qrSvg)); put("done", passDone); put("failed", passFailed); put("lost", passLost)
        })
        val m = model ?: return@buildJsonObject
        put("state", m.state.value?.let(::state) ?: JsonNull)
        put("queue", queue(m.queue.value))
        put("local", m.local.active.value)
        put("notice", m.notice)
        put("question", m.extensions.question?.let { q -> buildJsonObject { put("extension", q.extension); put("text", q.text) } } ?: JsonNull)
        put("libraryVersion", m.library?.hashCode() ?: 0)
        // Another device plays (the phone): this window's page stands still, its time frozen; the
        // window says where it plays instead of showing a paused song.
        if ((m.api.player as? app.myspoti.spotify.SpotifyPlayer)?.playsElsewhere?.value == true && !m.local.active.value) {
            put("elsewhere", m.api.devices.devices.value.firstOrNull { it.active && !it.local }?.name ?: "")
            if (System.currentTimeMillis() - devicesReadAt > 15_000) {
                devicesReadAt = System.currentTimeMillis()
                scope.launch(Dispatchers.IO) { runCatching { m.api.devices.refresh() } }
            }
        }
    }

    // --- Commands -------------------------------------------------------------------------------

    private fun command(ex: HttpExchange) {
        val body = ex.requestBody.use { it.readBytes().toString(Charsets.UTF_8) }
        val c = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return send(ex, 400, "text/plain", ByteArray(0))
        fun str(k: String) = (c[k] as? JsonPrimitive)?.contentOrNull
        val op = str("op").orEmpty()
        // The account's session first: these work without a model.
        when (op) {
            "signIn" -> { session.signIn(); return json(ex, ok()) }
            "cancelSignIn" -> { session.cancelSignIn(); return json(ex, ok()) }
        }
        val m = model ?: return json(ex, buildJsonObject { put("error", S.starting) })
        val q = m.queue.value
        fun item(removing: Boolean): NowPlaying? {
            val uri = str("uri")
            val uid = str("uid")?.takeIf { it.isNotEmpty() }
            val all = q?.queued.orEmpty() + if (removing) emptyList() else q?.nextUp.orEmpty()
            return all.firstOrNull { it.uri == uri && (uid == null || it.uid == uid) }
        }
        when (op) {
            "play" -> m.play(str("uri").orEmpty(), str("context"))
            "playList" -> {
                val key = str("list").orEmpty()
                val tracks = lists[key]?.let { synchronized(it) { it.toList() } }.orEmpty()
                val uri = str("uri").orEmpty()
                val uid = str("uid")?.takeIf { it.isNotEmpty() }
                val index = tracks.indexOfFirst { it.uri == uri && (uid == null || it.uid == uid) }
                val context = key.takeIf { it.startsWith("spotify:") } ?: key.removePrefix("artist:").takeIf { key.startsWith("artist:") }
                if (index >= 0) m.playList(tracks, index, context) else m.play(uri, context)
            }
            "playAll" -> m.playAll(str("uri").orEmpty())
            "playShuffled" -> m.playShuffled(str("uri").orEmpty())
            "toggle" -> m.toggle()
            "next" -> m.next()
            "previous" -> m.previous()
            "seek" -> m.seek((c["ms"] as? JsonPrimitive)?.longOrNull ?: 0)
            "shuffle" -> m.shuffle((c["on"] as? JsonPrimitive)?.booleanOrNull == true)
            "repeat" -> m.repeat(runCatching { Repeat.valueOf(str("mode").orEmpty()) }.getOrDefault(Repeat.OFF))
            "volume" -> m.volume(((c["level"] as? JsonPrimitive)?.doubleOrNull ?: 1.0).coerceIn(0.0, 1.0))
            "skipTo", "removeFromQueue" -> {
                val selected = item(removing = op == "removeFromQueue") ?: return json(ex, buildJsonObject { put("error", S.failed) })
                if (op == "skipTo") m.skipTo(selected) else m.removeFromQueue(selected)
            }
            "queue", "playNext" -> {
                val uri = str("uri").orEmpty()
                if (!uri.startsWith("spotify:track:") && !uri.startsWith("spotify:episode:")) return json(ex, buildJsonObject { put("error", S.failed) })
                val track = findTrack(uri) ?: runCatching { runBlocking(Dispatchers.IO) { m.api.catalog.track(uri) } }.getOrNull()
                    ?: return json(ex, buildJsonObject { put("error", S.failed) })
                m.queue(track, next = op == "playNext")
            }
            "transfer" -> {
                val id = str("id").orEmpty()
                val target = m.api.devices.devices.value.firstOrNull { it.id == id }
                m.transfer(id, target?.local == true)
            }
            "addToPlaylist" -> {
                val playlist = str("playlist").orEmpty()
                val uris = (c["uris"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }?.filter { it.startsWith("spotify:track:") || it.startsWith("spotify:episode:") }.orEmpty()
                if (!playlist.startsWith("spotify:playlist:") || uris.isEmpty()) return json(ex, buildJsonObject { put("error", S.failed) })
                runCatching { runBlocking(Dispatchers.IO) { m.api.playlists.addTracks(playlist, uris) } }
                    .getOrElse { return json(ex, buildJsonObject { put("error", it.message ?: S.failed) }) }
            }
            "createPlaylist" -> {
                val name = str("name").orEmpty().trim().ifEmpty { return json(ex, buildJsonObject { put("error", S.failed) }) }
                val uris = (c["uris"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }?.filter { it.startsWith("spotify:track:") }.orEmpty()
                val made = runCatching { runBlocking(Dispatchers.IO) { m.api.playlists.create(name).also { if (uris.isNotEmpty()) m.api.playlists.addTracks(it, uris) } } }
                    .getOrElse { return json(ex, buildJsonObject { put("error", it.message ?: S.failed) }) }
                m.reloadLibrary()
                return json(ex, buildJsonObject { put("ok", true); put("uri", made) })
            }
            "removeFromPlaylist" -> {
                val playlist = str("playlist").orEmpty()
                val uri = str("uri").orEmpty()
                // The row's own place in the list (a song can be there twice): the one the page showed.
                val uid = str("uid") ?: lists[playlist]?.let { l -> synchronized(l) { l.firstOrNull { it.uri == uri }?.uid } }
                    ?: return json(ex, buildJsonObject { put("error", S.failed) })
                runCatching { runBlocking(Dispatchers.IO) { m.api.playlists.removeTracks(playlist, listOf(uid)) } }
                    .getOrElse { return json(ex, buildJsonObject { put("error", it.message ?: S.failed) }) }
                lists[playlist]?.let { l -> synchronized(l) { l.removeAll { it.uid == uid } } }
            }
            "library" -> {
                // An album, an artist or a playlist kept in (or taken out of) the library.
                val uri = str("uri").orEmpty()
                val on = (c["on"] as? JsonPrimitive)?.booleanOrNull == true
                runCatching {
                    runBlocking(Dispatchers.IO) {
                        when {
                            uri.startsWith("spotify:playlist:") -> if (on) m.api.playlists.follow(uri) else m.api.playlists.unfollow(uri)
                            uri.startsWith("spotify:album:") || uri.startsWith("spotify:artist:") -> if (on) m.api.library.add(listOf(uri)) else m.api.library.remove(listOf(uri))
                            else -> error(S.failed)
                        }
                    }
                }.getOrElse { return json(ex, buildJsonObject { put("error", it.message ?: S.failed) }) }
                m.reloadLibrary()
            }
            "radio" -> {
                val radio = runCatching { runBlocking(Dispatchers.IO) { m.api.extras.radio(str("uri").orEmpty()) } }.getOrNull()
                    ?: return json(ex, buildJsonObject { put("error", S.failed) })
                return json(ex, buildJsonObject { put("ok", true); put("uri", radio) })
            }
            "like" -> {
                val on = (c["on"] as? JsonPrimitive)?.booleanOrNull == true
                val uri = str("uri").orEmpty()
                if (!uri.startsWith("spotify:track:")) return json(ex, buildJsonObject { put("error", S.failed) })
                runCatching { runBlocking(Dispatchers.IO) { withTimeout(15_000) { m.setLiked(uri, on) } } }
                    .getOrElse { return json(ex, buildJsonObject { put("error", it.message ?: S.failed) }) }
            }
            // Working on the window only (its debug port set): a Connect command from the page's device to [to].
            "connectTest" -> {
                if (System.getenv("MYSPOTI_WINDOW_DEBUG_PORT") == null) return json(ex, buildJsonObject { put("error", "unknown: $op") })
                val fields = buildMap<String, JsonElement> {
                    (c["value"] as? JsonPrimitive)?.longOrNull?.let { put("value", JsonPrimitive(it)) }
                    str("track")?.let { putAll(app.myspoti.spotify.queuedTrack(it)) }
                }
                val taken = runBlocking(Dispatchers.IO) { (m.api.devices as app.myspoti.spotify.SpotifyDevices).command(str("to").orEmpty(), str("endpoint").orEmpty(), fields) }
                return json(ex, buildJsonObject { put("taken", taken) })
            }
            "dismissNotice" -> m.notice = null
            "answer" -> m.extensions.question?.answer?.complete((c["yes"] as? JsonPrimitive)?.booleanOrNull == true)
            "ext.enable" -> m.extensions.installed.firstOrNull { it.id == str("id") }?.let { m.extensions.setEnabled(it, (c["on"] as? JsonPrimitive)?.booleanOrNull == true) }
            "ext.remove" -> str("id")?.let(m.extensions::remove)
            "ext.setting", "ext.press" -> {
                val x = m.extensions.installed.firstOrNull { it.id == str("id") }
                    ?: return json(ex, buildJsonObject { put("error", S.failed) })
                val key = str("key").orEmpty()
                val accepted = if (op == "ext.press") m.extensions.pressSetting(x, key)
                    else m.extensions.setSetting(x, key, str("value").orEmpty())
                if (!accepted) return json(ex, buildJsonObject { put("error", S.failed) })
            }
            "ext.install" -> {
                // From the store: what it asks is shown first ([asks]); "confirm" installs it.
                val e = m.extensions.store?.firstOrNull { it.entry.id == str("id") } ?: return json(ex, buildJsonObject { put("error", S.failed) })
                val result = runCatching { runBlocking(Dispatchers.IO) { m.extensions.download(e) } }
                    .getOrElse { return json(ex, buildJsonObject { put("error", it.message ?: S.failed) }) }
                if ((c["confirm"] as? JsonPrimitive)?.booleanOrNull != true) return json(ex, buildJsonObject {
                    put("name", "${result.second.manifest.name} ${result.second.manifest.version}")
                    put("asks", JsonArray(m.extensions.asks(result.second).map { a ->
                        JsonPrimitive("${if (a.critical) "⚠" else "•"} ${a.action?.label ?: a.key}" + (if (a.hosts.isNotEmpty()) " (${a.hosts.joinToString()})" else "") + (if (a.why.isNotBlank()) " — ${a.why}" else ""))
                    }))
                })
                runCatching { m.extensions.install(result.first) }.onFailure { return json(ex, buildJsonObject { put("error", it.message ?: S.failed) }) }
            }
            else -> return json(ex, buildJsonObject { put("error", "unknown: $op") })
        }
        json(ex, ok())
    }

    private fun ok() = buildJsonObject { put("ok", true) }

    private fun findTrack(uri: String): Track? = lists.values.firstNotNullOfOrNull { l -> synchronized(l) { l.firstOrNull { it.uri == uri } } }

    // --- JSON of the account's things -----------------------------------------------------------

    private fun img(images: List<Image>, px: Int): JsonElement = (images.best(px) ?: images.maxByOrNull { it.width ?: 0 })?.url?.let(::JsonPrimitive) ?: JsonNull

    private fun refs(a: List<ArtistRef>) = JsonArray(a.map { r -> buildJsonObject { put("uri", r.uri); put("name", r.name) } })

    private fun track(t: Track): JsonObject = buildJsonObject {
        put("uri", t.uri); put("name", t.name); put("ms", t.durationMs); put("artists", refs(t.artists))
        t.uid?.let { put("uid", it) }
        put("album", t.album?.let { a -> buildJsonObject { put("uri", a.uri); put("name", a.name) } } ?: JsonNull)
        put("image", img(t.album?.images.orEmpty(), 96)); put("explicit", t.explicit); put("playable", t.playable)
    }

    private fun album(a: Album) = buildJsonObject {
        put("uri", a.uri); put("kind", "album"); put("title", a.name); put("subtitle", a.releaseDate?.take(4)?.let { y -> "$y · ${a.artists.joinToString { it.name }}" } ?: a.artists.joinToString { it.name })
        put("image", img(a.images, 400))
    }

    private fun artist(a: Artist) = buildJsonObject {
        put("uri", a.uri); put("kind", "artist"); put("title", a.name); put("subtitle", S.kindArtist); put("image", img(a.images, 400))
        put("listeners", a.monthlyListeners)
    }

    private fun playlist(p: Playlist) = buildJsonObject {
        put("uri", p.uri); put("kind", "playlist"); put("title", p.name); put("subtitle", p.owner); put("image", img(p.images, 400))
    }

    private fun card(c: MediaCard) = buildJsonObject {
        put("uri", c.uri); put("kind", kind(c.kind)); put("title", c.title); put("subtitle", c.subtitle); put("image", img(c.images, 400))
    }

    private fun libraryItem(i: LibraryItem) = buildJsonObject {
        put("uri", if (i.kind == MediaKind.COLLECTION) Screen.LIKED else i.uri); put("kind", kind(i.kind)); put("title", if (i.kind == MediaKind.COLLECTION) S.liked else i.name)
        put("subtitle", i.subtitle); put("image", img(i.images, 128)); put("pinned", i.pinned)
    }

    private fun kind(k: MediaKind) = k.name.lowercase()

    private fun nowPlaying(n: NowPlaying) = buildJsonObject {
        put("uri", n.uri); put("uid", n.uid); put("name", n.name); put("artists", refs(n.artists))
        put("album", n.album?.let { a -> buildJsonObject { put("uri", a.uri); put("name", a.name) } } ?: JsonNull)
        put("image", n.imageUrl); put("ms", n.durationMs); put("explicit", n.explicit)
    }

    private fun state(s: PlayerState) = buildJsonObject {
        put("item", s.item?.let(::nowPlaying) ?: JsonNull)
        put("context", s.contextUri); put("contextName", s.contextName)
        put("paused", s.isPaused); put("buffering", s.isBuffering)
        // The position as of now on the server's clock: the page counts on from it with its own.
        put("position", s.positionAt(System.currentTimeMillis())); put("speed", s.speed)
        put("shuffle", s.shuffle); put("repeat", s.repeat.name)
        put("canSeek", s.restrictions.canSeek)
    }

    private fun queue(q: Queue?) = buildJsonObject {
        put("current", q?.current?.let(::nowPlaying) ?: JsonNull)
        put("queued", JsonArray(q?.queued.orEmpty().take(100).map(::nowPlaying)))
        put("next", JsonArray(q?.nextUp.orEmpty().take(100).map(::nowPlaying)))
    }

    /** The window's texts ([S]) by name, in the system's language. */
    private fun strings(): JsonObject = buildJsonObject {
        for (f in S::class.java.declaredFields) {
            if (f.type != String::class.java || java.lang.reflect.Modifier.isStatic(f.modifiers) && f.name == "INSTANCE") continue
            runCatching { f.isAccessible = true; (f.get(S) as? String)?.let { put(f.name, it) } }
        }
        put("templates", buildJsonObject {
            for (k in listOf("playingOn", "songCountOne", "songCountMany", "hours", "minutes", "monthlyListeners", "passReceived", "extFailed", "extStoreFailed", "startFailed"))
                put(k, S.template(k))
        })
        put("language", S.language)
    }

    private fun qrSvg(text: String): String {
        val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0, mapOf(com.google.zxing.EncodeHintType.MARGIN to 0))
        val d = StringBuilder()
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) if (matrix[x, y]) d.append("M$x ${y}h1v1h-1z")
        return """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${matrix.width} ${matrix.height}" shape-rendering="crispEdges"><path d="$d" fill="#000"/></svg>"""
    }

    companion object {
        /** With no local network for the QR code, how long before looking again. */
        private const val PASS_RETRY_MS = 15_000L

        /**
         * The window's profile never offers to translate the page (the switch alone is not enough
         * in recent browsers: the profile's own setting is turned off too, before it starts).
         */
        private fun noTranslation(profile: File) = runCatching {
            val file = File(profile, "Default/Preferences").apply { parentFile.mkdirs() }
            val prefs = file.takeIf { it.isFile }?.readText()?.let { Json.parseToJsonElement(it).jsonObject } ?: JsonObject(emptyMap())
            val translate = (prefs["translate"] as? JsonObject).orEmpty() + ("enabled" to JsonPrimitive(false))
            val blocked = (prefs["translate_site_blocklist_with_time"] as? JsonObject).orEmpty()
            file.writeText(JsonObject(prefs + ("translate" to JsonObject(translate)) + ("translate_site_blocklist_with_time" to JsonObject(blocked))).toString())
        }

        private val DEV_DIR: String? = System.getenv("MYSPOTI_WEBUI_DIR")?.takeIf { it.isNotBlank() }

        /**
         * The window: a browser's app window on [address], on its own profile (not the account's,
         * which plays hidden), as a Wayland window where the desktop is Wayland. Its process ends
         * when the window is closed.
         */
        fun openWindow(address: String): Process? {
            val binary = Browser.find() ?: return null
            val profile = File(Browser.dataDir, "window").apply { mkdirs() }
            noTranslation(profile)
            val args = buildList {
                add(binary.path)
                add("--user-data-dir=${profile.path}")
                add("--app=$address")
                add("--class=Myspoti"); add("--name=Myspoti")
                add("--no-first-run"); add("--no-default-browser-check")
                add("--disable-extensions"); add("--disable-sync"); add("--disable-background-networking")
                add("--disable-features=Translate,TranslateUI,MediaRouter,PasswordManagerOnboarding")
                // The wheel's steps animated (a notch glides instead of jumping a hundred pixels).
                add("--enable-smooth-scrolling")
                add("--lang=${Language.current}")
                // Native Wayland where the session is Wayland (fractional scales, the GPU's own scrolling).
                if (Platform.isLinux) add("--ozone-platform-hint=auto")
                add("--start-maximized")
                // For a test that drives the window over DevTools (never set otherwise).
                System.getenv("MYSPOTI_WINDOW_DEBUG_PORT")?.toIntOrNull()?.let { add("--remote-debugging-port=$it") }
            }
            return runCatching { ProcessBuilder(args).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start() }.getOrNull()
        }
    }
}
