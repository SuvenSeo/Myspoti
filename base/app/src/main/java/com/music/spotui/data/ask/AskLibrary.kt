package com.music.spotui.data.ask

import android.content.Context
import com.music.spotui.data.api.ScreenCache
import com.music.spotui.data.entity.SongsModel
import com.music.spotui.data.index.LibraryIndex
import com.music.spotui.data.offline.OfflineLyrics
import com.music.spotui.data.offline.OfflineStore
import com.music.spotui.data.writeTextSafely
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The song index behind "Ask your library": every song the app already keeps on the phone, once,
 * with the words it can be described by — title, artists, album, year, length, plays counted here,
 * the last listen, and the lyrics kept on disk. Nothing here asks the network: a question is
 * answered from what is already on the phone, which is what makes it work offline.
 *
 * The index is built off the main thread when the screen opens (or in the background at startup),
 * reports its progress as [status], and is written to a file so the next launch reads it back
 * before rebuilding. See [AskIndexBuilder] for the folding and [AskRanking] for the search.
 */
object AskLibrary {
    private const val VERSION = 1
    private const val FILE = "ask_library_index.json"
    /** A cache older than this is rebuilt on the next open, even when nothing else changed. */
    private const val STALE_MS = 6 * 3_600_000L
    private const val MAX_LYRICS_FILES = 400

    enum class Phase { IDLE, READING, PLAYLISTS, LYRICS, READY, FAILED }

    data class Status(
        val phase: Phase = Phase.IDLE,
        val done: Int = 0,
        val total: Int = 0,
        val songs: Int = 0,
        val lyrics: Int = 0,
        val fromCache: Boolean = false,
        val error: String? = null,
    ) {
        val running: Boolean get() = phase == Phase.READING || phase == Phase.PLAYLISTS || phase == Phase.LYRICS
        val progress: Float get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var file: File? = null
    private var buildJob: Job? = null
    @Volatile private var lastFingerprint: String? = null
    @Volatile private var builtAt = 0L

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status

    private val _tracks = MutableStateFlow<List<AskTrack>>(emptyList())
    val tracks: StateFlow<List<AskTrack>> = _tracks

    fun init(context: Context) {
        if (file != null) return
        file = File(context.filesDir, FILE)
    }

    /**
     * Reads the index back from disk (instant), then rebuilds it when the caches behind it
     * changed or the copy is old. Safe to call on every screen open: one build runs at a time.
     */
    fun ensureBuilt(context: Context) {
        init(context)
        if (_tracks.value.isNotEmpty() && _status.value.phase == Phase.READY &&
            System.currentTimeMillis() - builtAt < STALE_MS && lastFingerprint == fingerprint()
        ) return
        if (buildJob?.isActive == true) return
        buildJob = scope.launch { runBuild() }
    }

    /** Rebuilds whatever the cache says: the field's refresh action and after a restore. */
    fun rebuild(context: Context) {
        init(context)
        buildJob?.cancel()
        buildJob = scope.launch { runBuild() }
    }

    /** Answers [text] with the songs it names, best first; empty for a blank question. */
    fun search(text: String, limit: Int = AskRanking.DEFAULT_LIMIT): List<AskTrack> =
        AskRanking.answer(_tracks.value, AskParser.parse(text.trim()), limit)

    /** The parsed form of [text], for the line under the field that says what was understood. */
    fun parse(text: String): AskQuery = AskParser.parse(text.trim())

    // ── Build ──

    private suspend fun runBuild() {
        val target = file ?: return
        val started = System.currentTimeMillis()
        try {
            if (_tracks.value.isEmpty()) {
                readCache(target)?.let { cached ->
                    _tracks.value = cached
                    _status.value = Status(Phase.READY, songs = cached.size, fromCache = true)
                }
            }
            val fp = fingerprint()
            if (_tracks.value.isNotEmpty() && fp == lastFingerprint && started - builtAt < STALE_MS && builtAt != 0L) {
                _status.value = _status.value.copy(phase = Phase.READY, fromCache = true)
                return
            }

            _status.value = Status(Phase.READING)
            val songs = ArrayList<SongsModel>(512)
            ScreenCache.liked.read()?.let { songs += it }
            val rows = LibraryIndex.items.value.values

            val pages = ScreenCache.savedPages()
            val seen = HashSet<String>(pages.size)
            _status.value = Status(Phase.PLAYLISTS, done = 0, total = pages.size, songs = songs.size)
            pages.forEachIndexed { i, page ->
                if (!seen.add(page.id)) return@forEachIndexed
                runCatching {
                    val saved = if (page.offline) ScreenCache.offlinePage(page.id).read() else ScreenCache.page(page.id).read()
                    saved?.tracks?.let { songs += it }
                }
                if (i % 4 == 3) _status.value = _status.value.copy(done = i + 1, songs = songs.size)
            }

            val albumYears = HashMap<String, Int>(64)
            ScreenCache.savedAlbumPages().forEach { page ->
                runCatching {
                    val saved = ScreenCache.albumPage(page.id).read() ?: return@runCatching
                    val year = Regex("\\b(?:19|20)\\d{2}\\b").find(saved.metaLine)?.value?.toIntOrNull() ?: return@runCatching
                    val key = AskText.fold(saved.name)
                    if (key.isNotBlank() && year > 0) albumYears[key] = year
                }
            }

            val lyrics = readLyrics()
            _status.value = Status(Phase.LYRICS, done = lyrics.done, total = lyrics.total, songs = songs.size)
            val tracks = AskIndexBuilder.build(songs, rows, lyrics.lines, albumYears)
            _tracks.value = tracks
            lastFingerprint = fp
            builtAt = System.currentTimeMillis()
            _status.value = Status(
                Phase.READY, done = lyrics.total, total = lyrics.total,
                songs = tracks.size, lyrics = tracks.count { it.lyrics.isNotEmpty() },
            )
            writeCache(target, fp)
            android.util.Log.d("AskLibrary", "${tracks.size} songs indexed in ${System.currentTimeMillis() - started} ms")
        } catch (t: Throwable) {
            _status.value = Status(Phase.FAILED, songs = _tracks.value.size, error = t.message ?: t.javaClass.simpleName)
        }
    }

    private class LyricsRead(val lines: Map<String, List<String>>, val done: Int, val total: Int)

    /**
     * The lyrics the app kept: the resolver's disk cache (files/lyrics_cache2, keyed by track id or
     * "title|artist") and the ones kept with downloaded songs.
     */
    private fun readLyrics(): LyricsRead {
        val out = HashMap<String, List<String>>(512)
        val dir = runCatching { File(com.music.spotui.di.Graph.app.filesDir, LYRICS_DIR) }.getOrNull()
        val files = runCatching { dir?.listFiles { f -> f.isFile && f.name.endsWith(".json") } }.getOrNull().orEmpty()
            .sortedByDescending { it.lastModified() }
            .take(MAX_LYRICS_FILES)
        var done = 0
        for (f in files) {
            runCatching {
                val o = JSONObject(f.readText())
                val key = o.optString("key")
                if (key.isBlank()) return@runCatching
                val lines = linesOf(o.optJSONArray("lines"))
                if (lines.isNotEmpty()) out[AskText.fold(key)] = lines
            }
            done++
            if (done % 10 == 0) _status.value = _status.value.copy(phase = Phase.LYRICS, done = done, total = files.size)
        }
        // Lyrics kept with downloaded songs, keyed by track id.
        runCatching {
            OfflineStore.list().forEach { t ->
                if (t.isEpisode || !OfflineLyrics.isKept(t.trackId)) return@forEach
                OfflineLyrics.read(t.trackId)?.let { text ->
                    val lines = linesOf(JSONObject(text).optJSONArray("lines"))
                    if (lines.isNotEmpty()) out[AskText.fold(t.trackId)] = lines
                }
            }
        }
        return LyricsRead(out, done, files.size)
    }

    private fun linesOf(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val line = runCatching { array.getJSONObject(i).optString("x") }.getOrNull()
            if (!line.isNullOrBlank()) out += line
        }
        return out
    }

    private fun fingerprint(): String {
        val app = com.music.spotui.di.Graph.app
        val cacheDir = File(app.filesDir, "screen_cache1")
        val pages = runCatching { cacheDir.listFiles { f -> f.name.endsWith(".json") } }.getOrNull().orEmpty()
        val newest = pages.maxOfOrNull { it.lastModified() } ?: 0L
        val lyrics = runCatching {
            File(app.filesDir, LYRICS_DIR).listFiles { f -> f.name.endsWith(".json") }?.size ?: 0
        }.getOrDefault(0)
        return "${pages.size}:${newest}:${lyrics}:${LibraryIndex.items.value.size}"
    }

    // ── Storage ──

    private fun readCache(target: File): List<AskTrack>? = runCatching {
        if (!target.exists()) return null
        val o = JSONObject(target.readText())
        if (o.optInt("v") != VERSION) return null
        lastFingerprint = o.optString("fp").ifBlank { null }
        builtAt = o.optLong("at")
        val array = o.getJSONArray("tracks")
        List(array.length()) { i ->
            val t = array.getJSONObject(i)
            AskTrack(
                uri = t.getString("uri"), trackId = t.optString("id"), title = t.optString("t"),
                artists = strings(t.optJSONArray("a")), album = t.optString("al"), albumId = t.optString("aid"),
                durationMs = t.optLong("d"), year = t.optInt("y"), addedAt = t.optString("at2"),
                coverUri = t.optString("c"), explicit = t.optBoolean("x"), playable = t.optBoolean("p", true),
                playCount = t.optInt("pc"), lastPlayed = t.optLong("lp"), lyrics = strings(t.optJSONArray("l")),
            )
        }
    }.onFailure { android.util.Log.w("AskLibrary", "unreadable index: ${it.javaClass.simpleName}") }.getOrNull()

    private fun writeCache(target: File, fp: String) {
        runCatching {
            val rows = JSONArray()
            for (t in _tracks.value) {
                rows.put(JSONObject().apply {
                    put("uri", t.uri).put("id", t.trackId).put("t", t.title)
                    put("a", JSONArray(t.artists)).put("al", t.album).put("aid", t.albumId)
                    put("d", t.durationMs).put("y", t.year).put("at2", t.addedAt)
                    put("c", t.coverUri).put("x", t.explicit).put("p", t.playable)
                    put("pc", t.playCount).put("lp", t.lastPlayed)
                    if (t.lyrics.isNotEmpty()) put("l", JSONArray(t.lyrics))
                })
            }
            val root = JSONObject().put("v", VERSION).put("at", builtAt).put("fp", fp).put("tracks", rows)
            writeTextSafely(target, root.toString())
        }.onFailure { android.util.Log.w("AskLibrary", "index not saved: ${it.message}") }
    }

    private fun strings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { runCatching { a.getString(it) }.getOrNull() }

    /** Where [LyricsApi] keeps the lyrics it resolved (see its LyricsDisk). */
    private const val LYRICS_DIR = "lyrics_cache2"
}
