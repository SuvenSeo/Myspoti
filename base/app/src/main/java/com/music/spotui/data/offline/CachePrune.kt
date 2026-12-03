package com.music.spotui.data.offline

/** One item in a cache: its key, what it takes, and when it was last read. */
data class CachedItem(val key: String, val bytes: Long, val lastUsed: Long)

/** What a sweep of a cache does: the keys it drops, the bytes that frees, and what it leaves. */
data class PrunePlan(val evict: List<String>, val freed: Long, val keptBytes: Long)

/**
 * Which cached items to drop to stay within a budget: the least recently used first, and never one
 * in [protected]. Nothing is dropped while the cache is within its budget, so a budget of no limit
 * and a cache under it both sweep nothing.
 */
object CachePrune {
    /**
     * The keys to drop so [items] fit [budgetBytes] (0: no budget, nothing dropped), oldest use
     * first. A protected item is never dropped, even when it alone is over the budget: the sweep
     * then drops every unprotected one and reports how far over the cache still is ([PrunePlan.keptBytes]).
     */
    fun plan(items: Collection<CachedItem>, budgetBytes: Long, protected: Set<String>): PrunePlan {
        val total = items.sumOf { it.bytes }
        if (budgetBytes <= 0 || total <= budgetBytes) return PrunePlan(emptyList(), 0, total)
        // Two items read in the same millisecond go by key, so a sweep is the same every run.
        val candidates = items.filter { it.key !in protected }
            .sortedWith(compareBy<CachedItem> { it.lastUsed }.thenBy { it.key })
        val evict = mutableListOf<String>()
        var kept = total
        for (item in candidates) {
            if (kept <= budgetBytes) break
            evict += item.key
            kept -= item.bytes
        }
        return PrunePlan(evict, total - kept, kept)
    }

    /**
     * The [count] items read most recently, as the ones a sweep must spare: the song playing and the
     * one queued next are always among them, since both were just read.
     */
    fun newest(items: Collection<CachedItem>, count: Int): Set<String> =
        items.sortedWith(compareByDescending<CachedItem> { it.lastUsed }.thenBy { it.key })
            .take(count.coerceAtLeast(0)).mapTo(HashSet()) { it.key }
}
