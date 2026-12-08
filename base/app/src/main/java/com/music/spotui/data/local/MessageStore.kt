package com.music.spotui.data.local

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import app.myspoti.api.best
import app.myspoti.host.android.MyspotiRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What a message in the inbox is about. */
enum class MessageKind { NEW_RELEASE, NEW_EPISODE, RECAP, APP_UPDATE, EXTENSION_UPDATE }

/** Where a message opens: an album, a show, an episode, the app's own pages, an extension. */
enum class MessageTarget { ALBUM, SHOW, EPISODE, NEW_RELEASES, WHATS_NEW, YEAR_DECK, EXTENSION }

/**
 * One thing that happened for this account, kept until it is read and swiped away. [headline] is
 * what happened ("New release from X"), over the artwork; [detail] is what it is ("Midnights"), under it.
 */
data class InboxMessage(
    val id: String,
    val kind: MessageKind,
    val headline: String,
    val detail: String,
    val cover: String,
    val atMs: Long,
    val target: MessageTarget,
    /** The Spotify id (or extension id) the target opens; empty for the app's own pages. */
    val targetId: String = "",
    val read: Boolean = false,
)

/**
 * The app's inbox: releases of the artists the account follows, episodes of its shows, a yearly
 * recap nudge and the app's own announcements, newest first. Kept on the phone only (Spotify's inbox is not on the
 * Web API this app talks to), in the app's files, and it belongs to the account it was filled
 * under, as the listen history does: on an account switch it is put aside under that account's
 * key (`messages/<key>.json`) and the next account's comes back. One from before any account is
 * the first account's.
 */
object MessageStore {
    private const val VERSION = 1

    /** Messages kept: past this the oldest go, so the file stays small. */
    private const val MAX_MESSAGES = 120

    private const val PREFS = "messages"
    private const val KEY_VERSION = "announced_version"
    private const val KEY_RECAP = "recap_year"
    private const val KEY_BACKFILL = "backfilled"
    private const val KEY_EXTENSIONS = "extension_versions"

    /** Listens this year needed before the recap is worth a message. */
    private const val RECAP_LISTENS = 20

    /** What the first run of the inbox keeps from each feed, so it does not open empty. */
    private const val BACKFILL_MAX = 10

    /** An item backfilled from older than this is kept already read, so the bell's count stays true. */
    private const val RECENT_MS = 30L * 24 * 3_600_000

    private var file: File? = null
    private val lock = Any()

    /** The writes, one at a time and in the order they were asked for (see [update]). */
    private val writes = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "message-store").apply { isDaemon = true }
    }

    /** Every write asked of [writes] so far has been made. */
    private fun drain() { runCatching { writes.submit {}.get() } }

    /** The list the screens read, in memory: a message added or read redraws the inbox and the bell. */
    private val items = mutableStateListOf<InboxMessage>()

    @Volatile private var loaded = false

    /** Called by every entry point (the inbox, the bell, the release notifier); cheap after the first. */
    fun init(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            if (file != null) return
            file = File(ctx.filesDir, "messages.json")
        }
        // Read off the main thread: the screens show the inbox as it lands.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            // This account's file is claimed first, from what is on disk: waiting for the account
            // id before it left the inbox empty - and the bell's badge at zero - for up to eight
            // seconds on a cold start, which the screens drew as "No messages yet".
            runCatching { claimLocked() }
            // The account is read next (a few seconds offline at most), so the inbox on screen is its own.
            runCatching { com.music.spotui.data.api.ProfileCache.awaitId(ctx, 8_000) }
            runCatching { claimLocked() }
            runCatching { backfill(ctx) }
            runCatching { announceVersion(ctx) }
            runCatching { announceExtensions(ctx) }
            runCatching { nudgeRecap(ctx) }
            // Another account takes over (a switch): its inbox is the one shown, this one's is put aside.
            runCatching { MyspotiRuntime.host.accounts.list.collect { runCatching { claimLocked() } } }
        }
    }

    /** Newest first. */
    fun all(): List<InboxMessage> = items.sortedByDescending { it.atMs }

    /** How many are unread, for the bell's badge; 0 hides it. */
    fun unreadCount(): Int = items.count { !it.read }

    /** [list]'s messages, skipping the ones already in the inbox (a release found twice). */
    fun addAll(list: List<InboxMessage>) = update {
        if (list.isEmpty()) return@update
        val known = items.mapTo(HashSet()) { it.id }
        val fresh = list.filter { it.id !in known }
        if (fresh.isEmpty()) return@update
        items.addAll(fresh)
        keepBounded()
    }

    fun markRead(id: String) = update {
        val at = items.indexOfFirst { it.id == id && !it.read }
        if (at >= 0) items[at] = items[at].copy(read = true)
    }

    fun markAllRead() = update {
        for (i in items.indices) if (!items[i].read) items[i] = items[i].copy(read = true)
    }

    fun remove(id: String) = update { items.removeAll { it.id == id } }

    /* ── Storage ── */

    private fun update(change: () -> Unit) {
        synchronized(lock) {
            claimLocked()
            // A write before the first read loads the file first, so it cannot overwrite it.
            if (!loaded) loadLocked()
            change()
            val f = file ?: return@synchronized
            // The whole inbox (up to [MAX_MESSAGES]) is written off the thread that tapped: a message
            // is marked read or swiped away on the main thread, and the list has already changed
            // there, so the tap waits for no file. One write at a time, in the order of the taps.
            val text = write()
            writes.execute {
                runCatching { com.music.spotui.data.writeTextSafely(f, text) }
                    .onFailure { app.myspoti.host.android.Logbook.log("messages not saved: ${it.message}") }
            }
        }
    }

    /** The messages past [MAX_MESSAGES] (the oldest) leave. */
    private fun keepBounded() {
        if (items.size <= MAX_MESSAGES) return
        val kept = items.sortedByDescending { it.atMs }.take(MAX_MESSAGES)
        items.clear()
        items.addAll(kept)
    }

    /*
     * The inbox belongs to the account it was filled under, as the listen history does: on an
     * account switch it is put aside under that account's key and the next account's comes back.
     */
    private fun ownerFile(): File? = file?.let { File(it.parentFile, "messages.owner") }
    private fun parkedFile(key: String): File? = file?.let { File(it.parentFile, "messages/$key.json") }

    private fun ownerKey(): String? = ownerFile()?.takeIf { it.isFile }
        ?.let { runCatching { it.readText().trim() }.getOrNull() }?.ifBlank { null }

    /** The signed-in account's key (OfflineAccounts'), null while it is not known yet. */
    private fun accountKey(): String? =
        com.music.spotui.data.api.ProfileCache.id?.let { com.music.spotui.data.offline.OfflineAccounts.keyOf(it) }

    /** [from] goes after what [to] already holds (a copy left by a move that went wrong), then is removed. */
    private fun moveInto(from: File, to: File) {
        to.parentFile?.mkdirs()
        if (!to.exists() && from.renameTo(to)) return
        to.appendText(from.readText())
        from.delete()
    }

    /** This account's inbox is the one shown, then it is read into [items]. */
    private fun claimLocked() {
        val key = accountKey()
        val f = file
        val owner = ownerKey()
        if (key != null && f != null && key != owner) {
            // A write still on its way is this account's, and is made before its file moves away.
            drain()
            runCatching {
                if (owner != null && f.exists()) moveInto(f, parkedFile(owner)!!)
                parkedFile(key)?.takeIf { it.exists() }?.let { moveInto(it, f) }
                ownerFile()?.writeText(key)
                // The file is another account's now: read it again.
                loaded = false
            }
        }
        if (!loaded) loadLocked()
    }

    private fun loadLocked() {
        val f = file ?: return
        val parsed = if (!f.exists()) emptyList() else runCatching { read(f.readText()) }.getOrDefault(emptyList())
        items.clear()
        items.addAll(parsed.sortedByDescending { it.atMs })
        loaded = true
    }

    /**
     * The first run of the inbox on an install that already has a library: what the app can already
     * see — its What's New feed, and the unplayed episodes of the shows it follows — is kept, so the
     * inbox does not open empty. Nothing is invented: an item without a release date the app can
     * read gets no message, and one older than [RECENT_MS] is kept already read.
     *
     * These are messages this app derives from catalog data it can see, not Spotify's own inbox:
     * Spotify's messages are not on the Web API this app talks to, nothing here is synced to or from
     * it, and what is kept lives on this phone with the rest of the account's local data.
     */
    private suspend fun backfill(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, 0)
        if (prefs.getBoolean(KEY_BACKFILL, false)) return
        if (kotlinx.coroutines.withTimeoutOrNull(20_000) { MyspotiRuntime.api.ready.first { it } } == null) return
        val feed = runCatching { MyspotiRuntime.api.home.whatsNew(0, 30).items }.getOrNull() ?: return
        // The feed answered: this install is covered from now on, whatever it held.
        prefs.edit().putBoolean(KEY_BACKFILL, true).apply()
        val now = System.currentTimeMillis()
        val releases = feed.mapNotNull { album ->
            val at = releaseTime(album.releaseDate) ?: return@mapNotNull null
            InboxMessage(
                id = "release:${album.uri}",
                kind = MessageKind.NEW_RELEASE,
                headline = context.getString(app.myspoti.engine.R.string.messages_release_headline, album.artists.joinToString { it.name }),
                detail = album.name,
                cover = album.images.best(300)?.url.orEmpty(),
                atMs = at,
                target = MessageTarget.ALBUM,
                targetId = album.uri.substringAfterLast(':'),
                read = now - at > RECENT_MS,
            )
        }.take(BACKFILL_MAX)
        val episodes = runCatching {
            com.music.spotui.di.Graph.api.getNewEpisodes().mapNotNull { e ->
                val at = releaseTime(e.releaseDate) ?: return@mapNotNull null
                InboxMessage(
                    id = "episode:${e.url}",
                    kind = MessageKind.NEW_EPISODE,
                    headline = context.getString(app.myspoti.engine.R.string.messages_episode_headline, e.album),
                    detail = e.title,
                    cover = e.coverUri,
                    atMs = at,
                    target = MessageTarget.EPISODE,
                    targetId = e.url.substringAfter("episode:"),
                    read = now - at > RECENT_MS,
                )
            }.take(BACKFILL_MAX)
        }.getOrDefault(emptyList())
        if (releases.isEmpty() && episodes.isEmpty()) return
        addAll(releases + episodes)
        app.myspoti.host.android.Logbook.log("messages: first run kept ${releases.size} releases and ${episodes.size} episodes")
    }

    /**
     * The app's own announcement, once per version: the app has no release feed of its own, so the
     * version it is now running is what there is to say. The first run only remembers it.
     */
    private fun announceVersion(context: Context) {
        val version = app.myspoti.engine.BuildConfig.VERSION_NAME.ifBlank { return }
        val prefs = context.getSharedPreferences(PREFS, 0)
        val seen = prefs.getString(KEY_VERSION, null)
        if (seen == version) return
        prefs.edit().putString(KEY_VERSION, version).apply()
        if (seen == null) return
        addAll(
            listOf(
                InboxMessage(
                    id = "app:$version",
                    kind = MessageKind.APP_UPDATE,
                    headline = context.getString(app.myspoti.engine.R.string.messages_app_updated),
                    detail = context.getString(app.myspoti.engine.R.string.messages_app_version, version),
                    cover = "",
                    atMs = System.currentTimeMillis(),
                    target = MessageTarget.WHATS_NEW,
                ),
            ),
        )
    }

    /**
     * An extension that is on a new version since the last run, as a message. The registry already
     * knows what it is running, so this is worked out on the phone with nothing from the network.
     * The first look only remembers the versions.
     */
    private fun announceExtensions(context: Context) {
        val installed = com.music.spotui.extensions.Extensions.registry.value.extensions
        if (installed.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS, 0)
        val before = prefs.getString(KEY_EXTENSIONS, null)?.let { text ->
            runCatching { JSONObject(text) }.getOrNull()?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } }
        }
        val now = JSONObject().apply { installed.forEach { put(it.id, it.version) } }
        prefs.edit().putString(KEY_EXTENSIONS, now.toString()).apply()
        if (before == null) return
        val updated = installed.filter { before[it.id] != null && before[it.id] != it.version }
        if (updated.isEmpty()) return
        addAll(
            updated.map { e ->
                InboxMessage(
                    id = "extension:${e.id}:${e.version}",
                    kind = MessageKind.EXTENSION_UPDATE,
                    headline = context.getString(app.myspoti.engine.R.string.messages_extension_updated, e.name),
                    detail = context.getString(app.myspoti.engine.R.string.messages_extension_version, e.version),
                    cover = "",
                    atMs = System.currentTimeMillis(),
                    target = MessageTarget.EXTENSION,
                    targetId = e.id,
                )
            },
        )
    }

    /**
     * The year in review, once a year and only when there is something to review: the recap is on
     * this phone already ([ListenHistory]), so the nudge is worked out from it with no network.
     */
    private fun nudgeRecap(context: Context) {
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val prefs = context.getSharedPreferences(PREFS, 0)
        if (prefs.getInt(KEY_RECAP, 0) == year) return
        val listens = com.music.spotui.data.local.ListenHistory.all().count {
            java.util.Calendar.getInstance().apply { timeInMillis = it.atMs }.get(java.util.Calendar.YEAR) == year
        }
        if (listens < RECAP_LISTENS) return
        prefs.edit().putInt(KEY_RECAP, year).apply()
        addAll(
            listOf(
                InboxMessage(
                    id = "recap:$year",
                    kind = MessageKind.RECAP,
                    headline = context.getString(app.myspoti.engine.R.string.messages_recap_headline, year),
                    detail = context.getString(app.myspoti.engine.R.string.messages_recap_detail),
                    cover = "",
                    atMs = System.currentTimeMillis(),
                    target = MessageTarget.YEAR_DECK,
                ),
            ),
        )
    }

    /* ── JSON ── */

    private fun messageJson(m: InboxMessage) = JSONObject()
        .put("id", m.id).put("kind", m.kind.name).put("headline", m.headline).put("detail", m.detail)
        .put("cover", m.cover).put("at", m.atMs).put("target", m.target.name)
        .put("targetId", m.targetId).put("read", m.read)

    private fun messageOf(o: JSONObject) = InboxMessage(
        id = o.getString("id"),
        kind = runCatching { MessageKind.valueOf(o.optString("kind")) }.getOrDefault(MessageKind.NEW_RELEASE),
        headline = o.optString("headline"),
        detail = o.optString("detail"),
        cover = o.optString("cover"),
        atMs = o.optLong("at"),
        target = runCatching { MessageTarget.valueOf(o.optString("target")) }.getOrDefault(MessageTarget.WHATS_NEW),
        targetId = o.optString("targetId"),
        read = o.optBoolean("read"),
    )

    internal fun write(): String {
        val list = JSONArray()
        items.forEach { list.put(messageJson(it)) }
        return JSONObject().put("version", VERSION).put("messages", list).toString()
    }

    internal fun read(text: String): List<InboxMessage> {
        val o = JSONObject(text)
        if (o.optInt("version") != VERSION) return emptyList()
        val list = o.optJSONArray("messages") ?: return emptyList()
        return (0 until list.length()).mapNotNull { runCatching { messageOf(list.getJSONObject(it)) }.getOrNull() }
    }
}

/** A release date as epoch ms, or null when it cannot be read: such an item gets no message, rather than a made-up date. */
internal fun releaseTime(iso: String?): Long? {
    val text = iso?.takeIf { it.isNotBlank() } ?: return null
    return runCatching { java.time.OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { java.time.Instant.parse(text).toEpochMilli() }.getOrNull()
        ?: runCatching {
            java.time.LocalDate.parse(text.take(10)).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()
}
