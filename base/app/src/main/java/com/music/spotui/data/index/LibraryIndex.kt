package com.music.spotui.data.index

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.music.spotui.data.local.ListenHistory
import com.music.spotui.data.offline.OfflineStore
import com.music.spotui.data.writeTextSafely
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The phone's own index of the library, keyed by Spotify uri: every track, album, artist, playlist
 * and show the library calls have seen, with what Spotify does not send per row — plays counted
 * here, the download mark, the user's tags and their "not AI" corrections — kept in the app's files.
 *
 * It is never on the way of a screen: [items] is a Flow a list reads as it is, empty until the file
 * has been read, and [loaded] says when that has happened (as [com.music.spotui.data.local
 * .LocalPlaylists] does). A rebuild ([reconcile]) folds fresh library rows into the file without
 * dropping the user's own additions (see [IndexRules.merge]).
 */
object LibraryIndex {
    private const val VERSION = 1
    private const val FILE = "library_index.json"
    /** A burst of writes (a rebuild of thousands of rows) reaches the file once. */
    private const val SAVE_DELAY_MS = 800L

    private val lock = Any()
    private var file: File? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var saveJob: Job? = null

    private val _items = MutableStateFlow<Map<String, IndexedItem>>(emptyMap())
    /** The index, by uri. Read it as it is; it fills in when the file has been read. */
    val items: StateFlow<Map<String, IndexedItem>> = _items

    /** The file has been read (or found absent): what is in [items] is the whole of what is known. */
    var loaded by mutableStateOf(false)
        private set

    fun init(context: Context) {
        if (file != null) return
        file = File(context.filesDir, FILE)
        // Read off the main thread; a screen shows its own rows until this lands.
        scope.launch {
            ensureLoaded()
            // The stores this reads may still be starting (this runs before they are given the app).
            runCatching { refreshPlays() }
            runCatching { refreshDownloaded() }
        }
    }

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            val f = file
            if (f != null) runCatching { if (f.exists()) read(f.readText()) }
            loaded = true
        }
    }

    fun item(uri: String): IndexedItem? = _items.value[uri]

    fun track(trackId: String): IndexedItem? = if (trackId.isBlank()) null else _items.value["spotify:track:$trackId"]

    /**
     * Folds the rows [source] read again into the index, and forgets the rows that source no longer
     * has. Rows another source added, and what the user tagged or corrected, are never lost.
     */
    fun reconcile(source: String, items: List<IndexedItem>) {
        ensureLoaded()
        // A source read again unchanged (every open of Liked Songs, the library list) leaves the
        // index as it was: nothing new is emitted to the screens or written to the file for it.
        val merged = IndexRules.merge(_items.value, items, source)
        if (merged == _items.value) return
        _items.value = merged
        scheduleSave()
    }

    /** Adds [tag] to [uri], indexing a track or album the rebuilds have not seen yet when [name] is given. */
    /**
     * Folds [items] in without dropping anything: what a row opened later adds to the index (an
     * album's year and track list) must not remove the rows the library list does not carry.
     */
    fun upsert(items: List<IndexedItem>) {
        ensureLoaded()
        val merged = IndexRules.merge(_items.value, items)
        if (merged == _items.value) return
        _items.value = merged
        scheduleSave()
    }

    fun addTag(uri: String, tag: String, name: String = "") {
        ensureLoaded()
        val current = _items.value[uri]
        if (current != null) {
            update(uri) { it.copy(tags = IndexRules.cleanTags(it.tags + tag)) }
            return
        }
        val kind = when {
            uri.startsWith("spotify:track:") -> IndexKind.TRACK
            uri.startsWith("spotify:album:") -> IndexKind.ALBUM
            uri.startsWith("spotify:artist:") -> IndexKind.ARTIST
            uri.startsWith("spotify:show:") -> IndexKind.SHOW
            uri.startsWith("spotify:playlist:") -> IndexKind.PLAYLIST
            else -> return
        }
        _items.value = _items.value + (uri to IndexedItem(uri = uri, kind = kind, name = name, tags = IndexRules.cleanTags(listOf(tag))))
        scheduleSave()
    }

    fun removeTag(uri: String, tag: String) =
        update(uri) { it.copy(tags = it.tags.filterNot { t -> IndexRules.tagMatches(t, tag) }) }

    fun setTags(uri: String, tags: List<String>) = update(uri) { it.copy(tags = IndexRules.cleanTags(tags)) }

    /** "This is not AI": the guess never shows for this row again. */
    fun clearAiGuess(uri: String) = update(uri) { it.copy(aiCleared = true) }

    fun restoreAiGuess(uri: String) = update(uri) { it.copy(aiCleared = false) }

    /** A listen finished on this phone (30 s or more, [ListenHistory]'s own rule). */
    fun recordPlay(uri: String, atMs: Long) = update(uri) {
        it.copy(playCount = it.playCount + 1, lastPlayed = maxOf(it.lastPlayed, atMs))
    }

    /** "Clear listening history": every play counted here goes, with the lists' "Plays" order. */
    fun clearPlays() {
        ensureLoaded()
        val cleared = _items.value.mapValues { (_, item) ->
            if (item.playCount == 0 && item.lastPlayed == 0L) item else item.copy(playCount = 0, lastPlayed = 0L)
        }
        if (cleared != _items.value) {
            _items.value = cleared
            scheduleSave()
        }
    }

    private fun update(uri: String, change: (IndexedItem) -> IndexedItem) {
        if (uri.isBlank()) return
        ensureLoaded()
        val current = _items.value[uri] ?: return
        val changed = change(current)
        if (changed == current) return
        _items.value = _items.value + (uri to changed)
        scheduleSave()
    }

    /** Play counts and last plays of every indexed track, from the listens this phone wrote. */
    fun refreshPlays() {
        ensureLoaded()
        val stats = HashMap<String, Pair<Int, Long>>()
        for (listen in ListenHistory.all()) {
            if (listen.episode == true || !listen.key.startsWith("spotify:track:")) continue
            val (count, last) = stats[listen.key] ?: (0 to 0L)
            stats[listen.key] = (count + 1) to maxOf(last, listen.atMs)
        }
        if (stats.isEmpty()) return
        // One copy of the index for the whole refresh: `map + (k to v)` copies every entry, so a
        // thousand played tracks over ten thousand rows was a gigabyte of map churn on the first
        // launch after a week of listening. The list is copied once, only if something changed.
        val current = _items.value
        var changed: MutableMap<String, IndexedItem>? = null
        for ((uri, s) in stats) {
            val item = current[uri] ?: continue
            if (item.playCount == s.first && item.lastPlayed == s.second) continue
            val copy = changed ?: LinkedHashMap(current).also { changed = it }
            copy[uri] = item.copy(playCount = s.first, lastPlayed = s.second)
        }
        changed?.let {
            _items.value = it
            scheduleSave()
        }
    }

    /** The download marks, from the files on the phone (a rebuild may not know about them). */
    fun refreshDownloaded() {
        ensureLoaded()
        val current = _items.value
        var changed: MutableMap<String, IndexedItem>? = null
        for ((uri, item) in current) {
            if (item.kind != IndexKind.TRACK) continue
            val id = IndexedItem.trackId(uri)
            val onPhone = id.isNotBlank() && OfflineStore.isDownloaded(id)
            if (onPhone != item.downloaded) {
                val copy = changed ?: LinkedHashMap(current).also { changed = it }
                copy[uri] = item.copy(downloaded = onPhone)
            }
        }
        changed?.let {
            _items.value = it
            scheduleSave()
        }
    }

    // ── Storage ──

    private fun scheduleSave() {
        val f = file ?: return
        synchronized(lock) {
            saveJob?.cancel()
            saveJob = scope.launch {
                delay(SAVE_DELAY_MS)
                runCatching { writeTextSafely(f, write()) }
                    .onFailure { app.myspoti.host.android.Logbook.log("library index not saved: ${it.message}") }
            }
        }
    }

    internal fun write(): String {
        val rows = JSONArray()
        _items.value.values.sortedBy { it.uri }.forEach { rows.put(JSONObject().apply {
            put("uri", it.uri).put("kind", it.kind.name).put("name", it.name)
            put("artists", JSONArray(it.artists)).put("album", it.album).put("duration", it.durationMs)
            put("explicit", it.explicit).put("addedAt", it.addedAt).put("lastPlayed", it.lastPlayed)
            put("playCount", it.playCount).put("downloaded", it.downloaded)
            put("genres", JSONArray(it.genres)).put("year", it.year).put("tags", JSONArray(it.tags))
            put("aiSuspect", it.aiSuspect).put("aiCleared", it.aiCleared).put("src", JSONArray(it.sources))
        }) }
        return JSONObject().put("version", VERSION).put("items", rows).toString()
    }

    internal fun read(text: String) {
        val root = JSONObject(text)
        if (root.optInt("version") != VERSION) return
        val rows = root.optJSONArray("items") ?: return
        val map = LinkedHashMap<String, IndexedItem>(_items.value)
        for (i in 0 until rows.length()) {
            val o = rows.optJSONObject(i) ?: continue
            val uri = o.optString("uri")
            val kind = IndexKind.entries.firstOrNull { it.name == o.optString("kind") } ?: continue
            if (uri.isBlank()) continue
            map[uri] = IndexedItem(
                uri = uri, kind = kind, name = o.optString("name"),
                artists = strings(o.optJSONArray("artists")), album = o.optString("album"),
                durationMs = o.optLong("duration"), explicit = o.optBoolean("explicit"),
                addedAt = o.optString("addedAt"), lastPlayed = o.optLong("lastPlayed"),
                playCount = o.optInt("playCount"), downloaded = o.optBoolean("downloaded"),
                genres = strings(o.optJSONArray("genres")), year = o.optInt("year"),
                tags = IndexRules.cleanTags(strings(o.optJSONArray("tags"))),
                aiSuspect = o.optBoolean("aiSuspect"), aiCleared = o.optBoolean("aiCleared"),
                sources = strings(o.optJSONArray("src")),
            )
        }
        _items.value = map
    }

    private fun strings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { runCatching { a.getString(it) }.getOrNull() }
}
