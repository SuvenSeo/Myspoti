package app.myspoti.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.myspoti.api.Library
import app.myspoti.api.LibraryItem
import app.myspoti.api.MediaKind
import app.myspoti.api.MyspotiApi
import app.myspoti.api.NowPlaying
import app.myspoti.api.Repeat
import app.myspoti.api.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import app.myspoti.api.ItemKind
import app.myspoti.api.PlayerState
import app.myspoti.api.Queue

/** [t] as the player shows it. */
fun nowPlayingOf(t: Track) = NowPlaying(
    kind = ItemKind.TRACK, uri = t.uri, uid = t.uid, name = t.name, artists = t.artists, album = t.album,
    imageUrl = t.album?.images?.maxByOrNull { it.width ?: 0 }?.url, durationMs = t.durationMs, explicit = t.explicit,
)

/** A page of the window. */
sealed interface Screen {
    data object Home : Screen
    data object Search : Screen
    data object Library : Screen
    /** A playlist, an album or Liked Songs ([LIKED]). */
    data class Collection(val uri: String, val title: String) : Screen
    data class Artist(val uri: String, val title: String) : Screen
    data object Extensions : Screen

    companion object { const val LIKED = "spotify:collection:tracks" }
}

/** What the side panel shows beside the page. */
enum class Side { NONE, QUEUE, LYRICS }

/**
 * The window's state and what its buttons do. Every command goes to the API off the UI thread;
 * a failure is said in [notice] rather than thrown.
 */
class Model(val api: MyspotiApi, private val scope: CoroutineScope, val session: Session? = null) {
    private val stack = mutableStateListOf<Screen>(Screen.Home)
    /** The pages left by [back], for [forward]; any other way to a page forgets them. */
    private val ahead = mutableStateListOf<Screen>()
    val screen: Screen get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1
    val canGoForward: Boolean get() = ahead.isNotEmpty()
    /** Asks the search field of the bar over the page for the keyboard (the side bar's Search). */
    var searchFocus by mutableStateOf(0)
    var side by mutableStateOf(Side.NONE)
    var notice by mutableStateOf<String?>(null)
    /** What the search page asks, kept while other pages are open. */
    var searchQuery by mutableStateOf("")
    val extensions = DesktopExtensions(api, scope)
    /** The songs the extensions' audio sources play here; while it plays, it is the player the window shows. */
    val local = ExtensionPlayer(extensions, { session?.browserEndpoint }, scope)
    /** What plays: the extensions' songs while [local] plays them, else the account's player. */
    val state: StateFlow<PlayerState?> = combine(api.player.state, local.active, local.state) { s, on, l -> if (on) l else s }
        .stateIn(scope, SharingStarted.Eagerly, api.player.state.value)
    /** "Count extension plays on your account": the account's page plays the extensions' song unheard ([DesktopListenSync]). */
    val mirror: DesktopListenSync? = (api as? app.myspoti.spotify.SpotifyApi)?.let { spotify ->
        DesktopListenSync(spotify, local, scope, leaveEngine = { session?.leaveEngine() }) { item, context ->
            run { local.play(listOf(item), 0, context) }
        }
    }
    init {
        // What the account's page answers and refuses, kept in a file (the window has no console).
        (api as? app.myspoti.spotify.SpotifyApi)?.bridge?.logger = { DesktopLog.line("spotify: $it") }
    }
    val queue: StateFlow<Queue?> = combine(api.player.queue, local.active, local.queue) { q, on, l -> if (on) l else q }
        .stateIn(scope, SharingStarted.Eagerly, api.player.queue.value)

    /**
     * The song that plays and the list it plays from, each alone: a row compares its own song with
     * them and recomposes only when they change, not at every report of the player.
     */
    val playingUri: StateFlow<String?> = state.map { it?.item?.uri }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, state.value?.item?.uri)
    val playingContext: StateFlow<String?> = state.map { it?.contextUri }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, state.value?.contextUri)

    /** The account's library (the side bar and the Library page), read once and again on [reloadLibrary]. */
    var library by mutableStateOf<Result<List<LibraryItem>>?>(null)
        private set
    private val libraryLock = Mutex()
    internal suspend fun libraryItems(folderUri: String? = null, refresh: Boolean = false): List<LibraryItem> {
        if (folderUri != null) return api.library.allItems(folderUri)
        return libraryLock.withLock {
            if (!refresh) library?.getOrNull()?.let { return@withLock it }
            val found = try {
                Result.success(api.library.allItems())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            library = found
            found.getOrThrow()
        }
    }
    fun loadLibrary() = run { libraryItems() }
    fun reloadLibrary() = run { libraryItems(refresh = true) }

    /** The side bar folded to its icons; null until the window's width first chooses. */
    var sidebarCollapsed by mutableStateOf<Boolean?>(null)

    /** A page of the side bar: the stack starts over. */
    fun root(s: Screen) { stack.clear(); stack.add(s); ahead.clear() }
    fun open(s: Screen) { if (stack.last() != s) { stack.add(s); ahead.clear() } }
    fun back() { if (stack.size > 1) ahead.add(stack.removeAt(stack.size - 1)) }
    fun forward() { if (ahead.isNotEmpty()) stack.add(ahead.removeAt(ahead.size - 1)) }

    /** Opens what a card or a row stands for; a song plays. */
    fun open(uri: String, kind: MediaKind, title: String) = when (kind) {
        MediaKind.PLAYLIST, MediaKind.ALBUM -> open(Screen.Collection(uri, title))
        MediaKind.COLLECTION -> open(Screen.Collection(Screen.LIKED, title))
        MediaKind.ARTIST -> open(Screen.Artist(uri, title))
        MediaKind.TRACK, MediaKind.EPISODE -> play(uri)
        else -> { notice = S.notYet }
    }

    private fun run(block: suspend () -> Unit) {
        scope.launch(Dispatchers.IO) {
            runCatching { block() }.onFailure { DesktopLog.line("failed: $it"); notice = it.message ?: S.failed }
        }
    }

    /** [track] within [contextUri] (the list goes on after it); alone when there is none. */
    fun play(trackUri: String, contextUri: String? = null) = run {
        local.stop()
        if (contextUri == null) api.player.play(trackUri) else api.player.play(contextUri, trackUri = trackUri)
    }

    /**
     * [tracks] from [index]: through the extensions' audio sources when one has the song (as on the
     * phone, the account plays a song none has), else on the account within [contextUri].
     */
    fun playList(tracks: List<Track>, index: Int, contextUri: String?) = run {
        val selected = tracks[index]
        val items = tracks.filter { it.playable }.map(::nowPlayingOf)
        val at = tracks.subList(0, index).count { it.playable }
        val stopAccount: suspend () -> Unit = { if (api.player.state.value?.isPaused == false) runCatching { api.player.pause() } }
        if (selected.playable && extensions.hasAudio() && local.play(items, at, contextUri, stopAccount)) return@run
        local.stop()
        if (contextUri == null) api.player.play(selected.uri) else api.player.play(contextUri, trackUri = selected.uri)
    }
    fun playAll(contextUri: String) = run { local.stop(); api.player.play(contextUri) }
    /** The list from a random song on, shuffled (the Immersive pages' Shuffle button). */
    fun playShuffled(contextUri: String) = run { local.stop(); api.player.setShuffle(true); api.player.play(contextUri) }
    fun toggle() = run {
        val paused = api.player.state.value?.isPaused != false
        if (local.active.value) local.toggle()
        else if (remote(if (paused) "resume" else "pause")) Unit
        else if (paused) api.player.resume() else api.player.pause()
    }
    fun pause() = run { if (local.active.value) local.pause() else if (!remote("pause")) api.player.pause() }
    fun resume() = run { if (local.active.value) local.resume() else if (!remote("resume")) api.player.resume() }
    fun next() = run { if (local.active.value) local.next() else if (!remote("skip_next")) api.player.next() }
    fun previous() = run { if (local.active.value) local.previous() else if (!remote("skip_prev")) api.player.previous() }
    fun seek(ms: Long) = run {
        if (local.active.value) local.seek(ms)
        else if (!remote("seek_to", mapOf("value" to kotlinx.serialization.json.JsonPrimitive(ms)))) api.player.seek(ms)
    }

    /**
     * The account's device that plays while this computer's page stands still (the phone), or null:
     * this computer plays (its page, or the extensions here).
     */
    private suspend fun playingElsewhere(): String? {
        if (local.active.value) return null
        if ((api.player as? app.myspoti.spotify.SpotifyPlayer)?.playsElsewhere?.value != true) return null
        val find = { api.devices.devices.value.firstOrNull { it.active && !it.local }?.id }
        return find() ?: runCatching { api.devices.refresh(); find() }.getOrNull()
    }

    /**
     * [endpoint] sent straight to the device that plays elsewhere (the phone follows it, as its own
     * buttons): the page's player sent its skips to itself and took playback here. False when this
     * computer plays, or the command was not taken: the page's player does it then.
     */
    private suspend fun remote(endpoint: String, fields: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()): Boolean {
        val target = playingElsewhere() ?: return false
        val devices = api.devices as? app.myspoti.spotify.SpotifyDevices ?: return false
        val taken = runCatching { devices.command(target, endpoint, fields) }.getOrDefault(false)
        DesktopLog.line("connect: $endpoint to ${target.take(8)}: ${if (taken) "taken" else "not taken"}")
        return taken
    }
    fun shuffle(on: Boolean) = run { api.player.setShuffle(on) }
    fun repeat(mode: Repeat) = run { api.player.setRepeat(mode) }
    fun volume(level: Double) = run { api.player.setVolume(level) }
    fun skipTo(item: NowPlaying) = run { if (local.active.value) local.skipTo(item) else api.player.skipTo(item) }
    /** [track] queued where it plays: the extensions' player here, else the account's player (the phone, another device). */
    fun queue(track: Track, next: Boolean = false) = run {
        // Here, else on the device that plays (the phone queues it in its own queue), else on the page.
        if (!local.addToQueue(nowPlayingOf(track), first = next) && !remote("add_to_queue", app.myspoti.spotify.queuedTrack(track.uri))) {
            if (next) api.player.playNext(listOf(track.uri)) else api.player.addToQueue(listOf(track.uri))
        }
        notice = S.queued
    }
    /**
     * Playback to the account's device [id]. To this computer ([here]): the account's page here takes it.
     * Elsewhere: what the extensions play here stops first, the other device goes on from the account's song.
     */
    fun transfer(id: String, here: Boolean) = run {
        if (here) api.devices.pullHere()
        else { local.stop(); api.devices.transfer(id, play = true) }
    }
    fun removeFromQueue(item: NowPlaying) = run {
        if (local.active.value) local.remove(item) else api.player.removeFromQueue(listOf(item))
    }
    fun like(uri: String, on: Boolean, done: (Boolean) -> Unit) = run {
        setLiked(uri, on)
        done(on)
    }

    internal suspend fun setLiked(uri: String, on: Boolean) {
        if (on) api.library.add(listOf(uri)) else api.library.remove(listOf(uri))
    }
}

internal suspend fun Library.allItems(folderUri: String? = null): List<LibraryItem> = buildList {
    var offset = 0
    while (true) {
        val page = items(folderUri = folderUri, offset = offset, limit = 50)
        addAll(page.items)
        offset = page.nextOffset?.takeIf { it > offset } ?: break
    }
}
