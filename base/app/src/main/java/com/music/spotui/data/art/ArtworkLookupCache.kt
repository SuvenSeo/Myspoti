package com.music.spotui.data.art

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** The UI reads through a short in-memory lock; disk I/O and JSON are never under that lock. */
internal class ArtworkLookupCache(
    private val limit: Int,
    private val io: CoroutineScope,
    private val read: () -> Map<String, String>,
    private val write: (Map<String, String>) -> Unit,
) {
    private val entries = LinkedHashMap<String, String>(limit, 0.75f, true)
    private val preload by lazy {
        io.async(start = CoroutineStart.LAZY) {
            val disk = read()
            synchronized(entries) {
                disk.forEach { (key, value) -> if (!entries.containsKey(key)) entries[key] = value }
                trim()
            }
        }
    }

    // One pending save covers all updates made while the worker is busy. The worker always
    // takes a fresh snapshot, so an older write cannot overwrite a newer on-disk answer.
    private val saves = Channel<Unit>(Channel.CONFLATED)
    private val writer by lazy {
        io.launch(start = CoroutineStart.LAZY) {
            for (ignored in saves) {
                val snapshot = synchronized(entries) { LinkedHashMap(entries) }
                write(snapshot)
            }
        }
    }

    fun warm() { preload.start() }
    suspend fun awaitLoaded() { preload.await() }

    /** null is unknown; an empty value is a cached miss. Does not start disk I/O. */
    fun get(key: String): String? = synchronized(entries) { entries[key] }

    fun remember(key: String, value: String) {
        synchronized(entries) {
            entries[key] = value
            trim()
        }
        writer.start()
        saves.trySend(Unit)
    }

    private fun trim() {
        while (entries.size > limit) entries.remove(entries.keys.first())
    }
}
