package com.music.spotui.data.api

import android.os.SystemClock
import androidx.compose.runtime.snapshotFlow
import com.music.spotui.data.AppVisible
import com.music.spotui.data.DataSaver
import com.music.spotui.data.entity.LibraryEntry
import com.music.spotui.di.Graph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The playlists at the top of the library, fetched ahead on Wi-Fi while the app sits idle and
 * kept on storage (not in memory): opening one shows it whole at once, after a restart too, and
 * the network only refreshes it behind. A few pages, refreshed at most every half hour, the
 * oldest deleted; nothing on mobile data or under the data saver.
 */
object PagePrefetch {
    private const val COUNT = 2
    /** Pages kept on storage: the prefetched ones plus a few the user opened since. */
    const val KEEP = 8
    private const val IDLE_MS = 20_000L
    private const val FRESH_MS = 30 * 60_000L
    private const val MIN_GAP_MS = 10 * 60_000L
    /** A bigger playlist is left to the network: its file would be large for one open. */
    private const val MAX_TRACKS = 1_000
    private const val MAX_RUN_MS = 35_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var scheduled: Job? = null
    private var lastRun: Long? = null

    /**
     * At startup, once the player is ready: the library as last saved, so the prefetch does not
     * wait for the Library tab to be opened.
     */
    fun start() {
        scope.launch {
            if (kotlinx.coroutines.withTimeoutOrNull(60_000) { app.myspoti.host.android.MyspotiRuntime.api.ready.first { it } } == null) return@launch
            val root = Api.HomeCache.libraryRoot ?: ScreenCache.libraryRoot.read() ?: return@launch
            schedule(root)
        }
    }

    /** Background warmup keeps only complete, first-page-size playlists. Never page through
     * a large collection just to throw it away; the user's own open still fetches the full list. */
    @Synchronized
    fun schedule(entries: List<LibraryEntry>) {
        val now = SystemClock.elapsedRealtime()
        if (scheduled?.isActive == true || lastRun?.let { now - it < MIN_GAP_MS } == true) return
        if (DataSaver.metered || DataSaver.active) return
        val ids = entries.asSequence()
            .filter { it.isPlaylist && it.uri.startsWith("spotify:playlist:") }
            .map { it.uri.substringAfterLast(':') }
            .filter { it.isNotBlank() }
            .distinct()
            .take(COUNT).toList()
        if (ids.isEmpty()) return
        scheduled = scope.launch {
            delay(IDLE_MS)
            if (!canPrefetch()) return@launch
            synchronized(this@PagePrefetch) { lastRun = SystemClock.elapsedRealtime() }
            withTimeoutOrNull(MAX_RUN_MS) {
                coroutineScope {
                    val work = async(start = CoroutineStart.LAZY) {
                        for (id in ids) {
                            if (!canPrefetch()) break
                            val saved = ScreenCache.pageSavedAt(id)
                            if (saved != null && System.currentTimeMillis() - saved < FRESH_MS) continue
                            val page = try {
                                Graph.api.getPlaylistPage(id).firstPrefetchPage()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                            if (canPrefetch() && page != null && page.complete && page.tracks.isNotEmpty()) {
                                ScreenCache.page(id).write(page)
                            }
                            delay(1_500)
                        }
                    }
                    val guard = launch(start = CoroutineStart.UNDISPATCHED) {
                        snapshotFlow { canPrefetch() }.first { !it }
                        work.cancel()
                    }
                    try { work.await() } finally { guard.cancel() }
                }
            }
            ScreenCache.prunePages(KEEP)
        }
    }

    private fun canPrefetch(): Boolean = AppVisible.value && !DataSaver.metered && !DataSaver.active

    /** A page just read whole from the network: its copy on storage, when it has one, follows. */
    fun refreshed(id: String, page: com.music.spotui.data.entity.ContextPageModel) {
        if (!page.complete || page.tracks.size > MAX_TRACKS || ScreenCache.pageSavedAt(id) == null) return
        ScreenCache.page(id).write(page)
    }
}

/** Stop the flow before its later pages can fan out to the network. */
internal suspend fun <T> Flow<Response<T>>.firstPrefetchPage(): T? =
    (first { it !is Response.Loading } as? Response.Success)?.data
