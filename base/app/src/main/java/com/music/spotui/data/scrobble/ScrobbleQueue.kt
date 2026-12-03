package com.music.spotui.data.scrobble

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The listens still to be reported, kept as JSON lines on disk so they survive a restart and a
 * network that is gone for a while. One entry per listen, keyed by song and start time: adding
 * the same listen twice is a no-op, so replaying a queue after a crash reports nothing twice.
 * Reads and writes are serialised and ordered by [startedAtSec], the order services expect.
 */
class ScrobbleQueue(private val file: File) {

    private val lock = Any()
    private var loaded: MutableList<ScrobbleEntry>? = null

    /** The queued listens, oldest first. */
    fun all(): List<ScrobbleEntry> = synchronized(lock) {
        load().sortedWith(compareBy({ it.startedAtSec }, { it.id }))
    }

    /** The listens [service] has not taken yet, in play order. */
    fun pending(service: ScrobbleService): List<ScrobbleEntry> = all().filter { service !in it.sent }

    /** Queues [entry] unless it is already there. True when it was added. */
    fun add(entry: ScrobbleEntry): Boolean = synchronized(lock) {
        val list = load()
        if (list.any { it.id == entry.id }) return false
        list += entry
        save()
        true
    }

    /** Marks [ids] as taken by [service]; entries all services took are dropped (see [prune]). */
    fun markSent(ids: Collection<String>, service: ScrobbleService, enabled: Set<ScrobbleService>) = synchronized(lock) {
        val wanted = ids.toSet()
        if (wanted.isEmpty()) return@synchronized
        val list = load()
        list.replaceAll { if (it.id in wanted && service !in it.sent) it.copy(sent = it.sent + service) else it }
        if (enabled.isNotEmpty()) list.removeAll { e -> enabled.all { it in e.sent } }
        save()
    }

    /** Drops the entries every [enabled] service has taken. Nothing is dropped while none is on. */
    fun prune(enabled: Set<ScrobbleService>) = synchronized(lock) {
        if (enabled.isEmpty()) return@synchronized
        val list = load()
        if (list.removeAll { e -> enabled.all { it in e.sent } }) save()
    }

    /** How many listens [service] still has to take. */
    fun count(service: ScrobbleService): Int = pending(service).size

    private fun load(): MutableList<ScrobbleEntry> {
        loaded?.let { return it }
        val list = ArrayList<ScrobbleEntry>()
        if (file.exists()) file.readLines().forEach { line ->
            if (line.isBlank()) return@forEach
            runCatching { parse(JSONObject(line)) }.getOrNull()?.let(list::add)
        }
        // A queue left bloated by a service that was off for a long time keeps the newest listens.
        if (list.size > MAX_ENTRIES) list.subList(0, list.size - MAX_ENTRIES).clear()
        loaded = list
        return list
    }

    private fun save() {
        val list = loaded ?: return
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        runCatching {
            tmp.bufferedWriter().use { w -> list.forEach { w.write(toJson(it).toString()); w.newLine() } }
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }.onFailure { tmp.delete() }
    }

    private fun toJson(e: ScrobbleEntry): JSONObject = JSONObject()
        .put("id", e.id).put("artist", e.artist).put("title", e.title).put("album", e.album)
        .put("dur", e.durationSec).put("at", e.startedAtSec).put("src", e.source)
        .put("sent", JSONArray(e.sent.map { it.key }))

    private fun parse(o: JSONObject): ScrobbleEntry {
        val sent = o.optJSONArray("sent")?.let { a ->
            (0 until a.length()).mapNotNull { ScrobbleService.of(a.optString(it)) }.toSet()
        }.orEmpty()
        return ScrobbleEntry(
            id = o.getString("id"),
            artist = o.optString("artist"),
            title = o.optString("title"),
            album = o.optString("album"),
            durationSec = o.optInt("dur"),
            startedAtSec = o.optLong("at"),
            source = o.optString("src", "SPOTIFY"),
            sent = sent,
        )
    }

    companion object {
        /** Well past any backlog a phone makes: past this, the oldest listens go rather than the file grow. */
        const val MAX_ENTRIES = 2_000
    }
}
