package app.myspoti.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.myspoti.api.Lyrics
import app.myspoti.api.LyricsLine
import app.myspoti.api.LyricsWord
import app.myspoti.api.MyspotiApi
import app.myspoti.api.NowPlaying
import app.myspoti.extensions.Ask
import app.myspoti.extensions.AudioQuery
import app.myspoti.extensions.AudioStream
import app.myspoti.extensions.ExtensionPackage
import app.myspoti.extensions.ExtensionRuntime
import app.myspoti.extensions.Hook
import app.myspoti.extensions.HookBudgets
import app.myspoti.extensions.Host
import app.myspoti.extensions.LyricsResult
import app.myspoti.extensions.PlaybackEvent
import app.myspoti.extensions.SpotifyCall
import app.myspoti.extensions.SpotifyDispatcher
import app.myspoti.extensions.Storage
import app.myspoti.extensions.TrackInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Extensions on a desktop: the same packages and the same sandbox as on the phone (`:extensions`),
 * kept under the app's folder (`extensions/<id>.zip`, and `<id>.json` for what the user granted,
 * the settings and the extension's own store). Here an extension gives lyrics, hears what plays
 * (`track`, and `playback` start), reads its settings and calls `myspoti.spotify` on the account
 * signed in; what the desktop window has no place for yet (blocks, audio and download sources,
 * sign-in pages) is simply never asked.
 */
class DesktopExtensions(private val api: MyspotiApi, private val scope: CoroutineScope) : Host {
    class Installed(val pkg: ExtensionPackage, enabled: Boolean) {
        val id: String get() = pkg.manifest.id
        var enabled by mutableStateOf(enabled)
        var error by mutableStateOf<String?>(null)
    }

    /** A yes or no an extension waits for ([Host.confirm]). */
    class Question(val extension: String, val text: String, val answer: CompletableDeferred<Boolean>)

    private val dir = File(Browser.dataDir, "extensions").apply { mkdirs() }
    private val dispatcher = SpotifyDispatcher(api)
    private val runtimes = ConcurrentHashMap<String, ExtensionRuntime>()
    private val states = ConcurrentHashMap<String, State>()
    val installed = mutableStateListOf<Installed>()
    var question by mutableStateOf<Question?>(null)

    /** What is kept of one extension beside its package. */
    private inner class State(private val file: File) : Storage {
        @Volatile private var root: JsonObject = runCatching { Json.parseToJsonElement(file.readText()).jsonObject }.getOrDefault(JsonObject(emptyMap()))
        private fun section(name: String) = (root[name] as? JsonObject).orEmpty()
        @Synchronized private fun put(name: String, value: kotlinx.serialization.json.JsonElement) {
            root = JsonObject(root + (name to value))
            runCatching { file.writeText(root.toString()) }
        }
        var enabled: Boolean
            get() = root["enabled"]?.jsonPrimitive?.content != "false"
            set(v) = put("enabled", JsonPrimitive(v))
        var granted: Set<String>
            get() = (root["granted"] as? JsonArray)?.map { it.jsonPrimitive.content }?.toSet().orEmpty()
            set(v) = put("granted", JsonArray(v.map(::JsonPrimitive)))
        fun setting(key: String): String? = section("settings")[key]?.jsonPrimitive?.content
        @Synchronized fun setSetting(key: String, json: String?) =
            put("settings", JsonObject(if (json == null) section("settings") - key else section("settings") + (key to JsonPrimitive(json))))
        override fun get(key: String): String? = section("store")[key]?.jsonPrimitive?.content
        @Synchronized override fun set(key: String, json: String) = put("store", JsonObject(section("store") + (key to JsonPrimitive(json))))
        @Synchronized override fun remove(key: String) = put("store", JsonObject(section("store") - key))
        override fun size(): Int = section("store").entries.sumOf { it.key.length + it.value.jsonPrimitive.content.length }
        /** Replaces the whole store or settings (key → JSON text), as another device had them. */
        fun replace(name: String, values: Map<String, String>) = put(name, JsonObject(values.mapValues { JsonPrimitive(it.value) }))
    }

    private fun state(id: String) = states.getOrPut(id) { State(File(dir, "$id.json")) }

    init {
        dir.listFiles { f -> f.extension == "zip" }?.sortedBy { it.name }?.forEach { f ->
            runCatching { ExtensionPackage.read(f.readBytes()) }
                .onSuccess { installed.add(Installed(it, state(it.manifest.id).enabled)) }
                .onFailure { System.err.println("extension ${f.name} left out: ${it.message}") }
        }
        // What plays, told to the extensions that listen.
        scope.launch(Dispatchers.IO) {
            api.player.state.map { it?.item?.takeIf { i -> i.uri.startsWith("spotify:track:") } }.distinctUntilChanged { a, b -> a?.uri == b?.uri }.collect { item ->
                val track = item?.let(::trackOf) ?: return@collect
                val state = api.player.state.value
                for (x in installed.toList().filter { it.enabled }) runCatching {
                    val rt = runtime(x) ?: return@runCatching
                    if (rt.listens(ExtensionRuntime.EVENT_TRACK)) rt.emit(ExtensionRuntime.EVENT_TRACK, PlaybackEvent.trackEventJson(track, PlaybackEvent.ORIGIN_SPOTIFY, null), HookBudgets.TRACK)
                    if (rt.listens(ExtensionRuntime.EVENT_PLAYBACK)) rt.emit(
                        ExtensionRuntime.EVENT_PLAYBACK,
                        PlaybackEvent("start", track, 0, track.durationMs, System.currentTimeMillis(), PlaybackEvent.SPOTIFY, state?.contextUri.orEmpty(), state?.shuffle == true, "play").toJson(),
                        HookBudgets.TRACK,
                    )
                }.onFailure { x.error = it.message }
            }
        }
    }

    /** The package in [file] (a zip, or an extension's folder), checked; throws with the reason it is refused. */
    fun read(file: File): ExtensionPackage = ExtensionPackage.read(if (file.isDirectory) ExtensionPackage.pack(file) else file.readBytes())

    /** What the user is asked before [pkg] is installed. */
    fun asks(pkg: ExtensionPackage): List<Ask> = pkg.manifest.asksShown()

    /** [file]'s package bytes (a zip, or an extension's folder packed). */
    fun bytesOf(file: File): ByteArray = if (file.isDirectory) ExtensionPackage.pack(file) else file.readBytes()

    /** An extension of the store, its package's address resolved. */
    class StoreEntry(val entry: app.myspoti.extensions.Catalog.Entry, val packageUrl: String)

    /** The store's extensions this app can run (null until read); [storeError] when it could not be read. */
    var store by mutableStateOf<List<StoreEntry>?>(null)
    var storeError by mutableStateOf<String?>(null)

    /**
     * Reads the store as the phone does: the community's extensions found
     * by their topic on GitHub, GitLab and Codeberg (each read from its manifest); one source that
     * fails leaves the others'.
     */
    suspend fun loadStore() = withContext(Dispatchers.IO) {
        val failed = mutableListOf<String>()
        val found = app.myspoti.extensions.CodeHost.entries.flatMap { h ->
            runCatching { app.myspoti.extensions.Discovery.parse(h, get(app.myspoti.extensions.Discovery.searchUrl(h), STORE_INDEX_MAX).decodeToString()) }
                .getOrElse { failed += "${h.label}: ${it.message}"; emptyList() }
        }
        val language = java.util.Locale.getDefault().language.ifBlank { "en" }
        val gate = kotlinx.coroutines.sync.Semaphore(8)
        val community = kotlinx.coroutines.coroutineScope {
            found.map { f ->
                async {
                    gate.withPermit {
                        runCatching {
                            val manifest = app.myspoti.extensions.Manifest.parse(get(f.manifestUrl() ?: return@runCatching null, STORE_INDEX_MAX).decodeToString())
                            manifest.takeIf { it.problems().isEmpty() }?.let { app.myspoti.extensions.Discovery.entry(f, it.localized(language)) }
                        }.getOrNull()
                    }
                }
            }.awaitAll().filterNotNull().map { StoreEntry(it, it.url) }
        }
        val all = community.distinctBy { it.entry.id }.filter { it.entry.compatible(APP_VERSION) }
        if (all.isEmpty() && failed.isNotEmpty()) storeError = failed.joinToString("; ")
        else { store = all; storeError = null }
    }

    /** [e]'s package, its sha256 checked against the store's before anything of it is read. */
    suspend fun download(e: StoreEntry): Pair<ByteArray, ExtensionPackage> = withContext(Dispatchers.IO) {
        // A community extension comes as its repository's archive: its package is made from it, as on the phone.
        val raw = get(e.packageUrl, PACKAGE_MAX)
        val bytes = app.myspoti.extensions.Archive.toPackage(raw)
        val expected = e.entry.sha256.lowercase()
        if (expected.isNotBlank()) require(ExtensionPackage.sha256(raw) == expected || ExtensionPackage.sha256(bytes) == expected) {
            "the package is not the one the store lists (sha256)"
        }
        val pkg = ExtensionPackage.read(bytes)
        require(pkg.manifest.id == e.entry.id) { "the package is another extension (${pkg.manifest.id})" }
        bytes to pkg
    }

    private fun get(url: String, max: Long): ByteArray = storeHttp.newCall(okhttp3.Request.Builder().url(url).build()).execute().use { r ->
        if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
        val body = r.body
        if (body.contentLength() > max) throw java.io.IOException("too large")
        body.byteStream().readNBytes(max.toInt() + 1).also { if (it.size > max) throw java.io.IOException("too large") }
    }

    /** Installs [file] with everything its manifest asks granted (the user saw [asks] and said yes). */
    fun install(file: File) = install(bytesOf(file))

    /** Installs the package [bytes] with everything its manifest asks granted (the user saw [asks] and said yes). */
    fun install(bytes: ByteArray) {
        val pkg = ExtensionPackage.read(bytes)
        val id = pkg.manifest.id
        remove(id, keepState = true)
        File(dir, "$id.zip").writeBytes(bytes)
        state(id).apply { granted = pkg.manifest.asks().map { it.key }.toSet(); enabled = true }
        installed.add(Installed(pkg, true))
    }

    /**
     * An extension as another device of the user's had it (passed by its QR code): its package,
     * what was granted there (only what this package asks), on or off, its store and settings.
     */
    fun installPassed(zip: ByteArray, granted: Collection<String>, enabled: Boolean, store: Map<String, String>, settings: Map<String, String>) {
        val pkg = ExtensionPackage.read(zip)
        val id = pkg.manifest.id
        remove(id)
        File(dir, "$id.zip").writeBytes(zip)
        state(id).apply {
            this.granted = pkg.manifest.asks().map { it.key }.toSet().intersect(granted.toSet())
            this.enabled = enabled
            replace("store", store); replace("settings", settings)
        }
        installed.add(Installed(pkg, enabled))
    }

    fun setEnabled(x: Installed, on: Boolean) {
        x.enabled = on; x.error = null
        state(x.id).enabled = on
        if (!on) runtimes.remove(x.id)?.close()
    }

    fun remove(id: String, keepState: Boolean = false) {
        runtimes.remove(id)?.close()
        installed.removeAll { it.id == id }
        File(dir, "$id.zip").delete()
        if (!keepState) { states.remove(id); File(dir, "$id.json").delete() }
    }

    /** The user's value of a setting as shown in a field (a JSON string unquoted). */
    fun settingText(id: String, key: String): String =
        setting(id, key)?.let { runCatching { Json.parseToJsonElement(it).jsonPrimitive.content }.getOrDefault(it) }.orEmpty()

    /** Saves a declared setting, using its manifest type, and tells the enabled extension. */
    fun setSetting(x: Installed, key: String, text: String): Boolean {
        val setting = x.pkg.manifest.settings.firstOrNull { it.key == key && it.type != "button" } ?: return false
        val json = when {
            setting.type == "toggle" -> text.toBooleanStrictOrNull()?.toString() ?: return false
            text.isEmpty() -> null
            setting.type == "number" -> text.toDoubleOrNull()?.takeIf { it.isFinite() }?.toString() ?: return false
            setting.type == "choice" && text !in setting.options -> return false
            else -> JsonPrimitive(text).toString()
        }
        state(x.id).setSetting(key, json)
        notifySetting(x, key, pressed = false)
        return true
    }

    fun pressSetting(x: Installed, key: String): Boolean {
        if (!x.enabled || x.pkg.manifest.settings.none { it.key == key && it.type == "button" }) return false
        notifySetting(x, key, pressed = true)
        return true
    }

    private fun notifySetting(x: Installed, key: String, pressed: Boolean) {
        scope.launch(Dispatchers.IO) {
            if (!x.enabled || x !in installed) return@launch
            val rt = runtime(x)?.takeIf { it.listens(ExtensionRuntime.EVENT_SETTING) } ?: return@launch
            val payload = buildJsonObject {
                put("key", key)
                if (pressed) put("pressed", true)
            }
            runCatching { rt.emit(ExtensionRuntime.EVENT_SETTING, payload.toString(), HookBudgets.SETTING) }
                .onFailure { x.error = it.message ?: S.failed }
        }
    }

    /** The running script of [x], started at its first use; null when it does not load (its [Installed.error] says why). */
    private fun runtime(x: Installed): ExtensionRuntime? {
        runtimes[x.id]?.takeIf { !it.closed }?.let { return it }
        return synchronized(x) {
            runtimes[x.id]?.takeIf { !it.closed } ?: runCatching {
                ExtensionRuntime(x.pkg.manifest, x.pkg.script, this, state(x.id).granted).also { it.start(); runtimes[x.id] = it; x.error = null }
            }.getOrElse { x.error = it.message ?: "it did not load"; null }
        }
    }

    /** Lyrics for [item] from the first extension that has some, in the order installed; null when none has. */
    suspend fun lyrics(item: NowPlaying): Lyrics? = withContext(Dispatchers.IO) {
        val input = trackOf(item).toJson()
        for (x in installed.toList().filter { it.enabled }) {
            val rt = runtime(x)?.takeIf { it.provides(Hook.LYRICS) } ?: continue
            val found = runCatching { rt.call(Hook.LYRICS, input, HookBudgets.of(Hook.LYRICS))?.let { LyricsResult.parse(it, x.pkg.manifest.name) } }
                .onFailure { x.error = it.message }.getOrNull() ?: continue
            return@withContext Lyrics(
                found.lines.map { l -> LyricsLine(l.startMs, l.endMs, l.text, l.words?.map { LyricsWord(it.startMs, it.text) }) },
                found.synced, null, found.provider, null, null, null,
            )
        }
        null
    }

    /** Whether an extension that is on can give a song's audio. */
    fun hasAudio(): Boolean = installed.toList().filter { it.enabled }.any { x -> runCatching { runtime(x)?.provides(Hook.AUDIO_SOURCE) == true }.getOrDefault(false) }

    /**
     * The audio of [item] from the first extension that has it, in the order installed; null when
     * none has. A stream the app would have to decrypt itself, or a DASH manifest, is not taken.
     */
    suspend fun audio(item: NowPlaying, ahead: Boolean = false): AudioStream? = withContext(Dispatchers.IO) {
        val input = AudioQuery.toJson(trackOf(item), ahead)
        for (x in installed.toList().filter { it.enabled }) {
            val rt = runtime(x)?.takeIf { it.provides(Hook.AUDIO_SOURCE) } ?: continue
            val stream = runCatching { rt.call(Hook.AUDIO_SOURCE, input, HookBudgets.of(Hook.AUDIO_SOURCE))?.let(AudioStream::parse) }
                .onFailure { x.error = it.message }.getOrNull() ?: continue
            if (stream.transform != null || stream.url.isBlank()) continue
            return@withContext stream.copy(providerId = x.id)
        }
        null
    }

    fun close() { runtimes.values.forEach { runCatching { it.close() } }; runtimes.clear() }

    private companion object {
        /** At most this much of a store answer is read. */
        const val STORE_INDEX_MAX = 2L * 1024 * 1024
        const val PACKAGE_MAX = 8L * 1024 * 1024
        /** The app's version as packaged (jpackage sets it), for the store's minimum versions. */
        val APP_VERSION: String = System.getProperty("jpackage.app-version") ?: "2.4.0"
        val storeHttp = okhttp3.OkHttpClient()
    }

    private fun trackOf(i: NowPlaying) = TrackInfo(
        id = i.uri.substringAfterLast(':'), uri = i.uri, title = i.name, artist = i.artists.firstOrNull()?.name.orEmpty(),
        artists = i.artists.map { it.name }, album = i.album?.name.orEmpty(), durationMs = i.durationMs, cover = i.imageUrl,
    )

    // --- Host ---------------------------------------------------------------------------------

    override fun log(extensionId: String, message: String) = System.err.println("[$extensionId] $message")
    override fun storage(extensionId: String): Storage = state(extensionId)
    override fun setting(extensionId: String, key: String): String? {
        val s = installed.firstOrNull { it.id == extensionId }?.pkg?.manifest?.settings?.firstOrNull { it.key == key } ?: return null
        return s.value({ state(extensionId).setting(it) }, false)
    }
    override fun nowPlaying(): String? = api.player.state.value?.item?.let { trackOf(it).toJson() }
    override fun control(extensionId: String, action: String, argument: Long?): Boolean {
        scope.launch(Dispatchers.IO) {
            runCatching {
                when (action) {
                    "play" -> api.player.resume()
                    "pause" -> api.player.pause()
                    "next" -> api.player.next()
                    "previous" -> api.player.previous()
                    "seek" -> api.player.seek(argument ?: 0)
                }
            }
        }
        return action in setOf("play", "pause", "next", "previous", "seek")
    }
    override suspend fun spotify(extensionId: String, call: SpotifyCall): String = dispatcher.execute(call)
    override suspend fun confirm(extensionId: String, text: String): Boolean {
        val q = Question(installed.firstOrNull { it.id == extensionId }?.pkg?.manifest?.name ?: extensionId, text, CompletableDeferred())
        question = q
        return try { withTimeoutOrNull(120_000) { q.answer.await() } ?: false } finally { if (question === q) question = null }
    }
    override fun notify(extensionId: String, text: String) { log(extensionId, "notify: $text") }
}
