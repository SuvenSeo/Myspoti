package com.music.spotui.di

/**
 * What the local player does when a song an extension streams fails: asked once more (the answer
 * kept may be stale), then moved past, but never through more than [MAX_SKIPS] songs in a row: a
 * source that is down would otherwise chain through the whole queue, silently.
 */
class StreamErrors(private val maxSkips: Int = MAX_SKIPS) {
    enum class Step { RETRY, SKIP, STOP }

    private val retried = HashSet<String>()
    private var skips = 0
    var generation = 0L
        private set

    /** Any transport action supersedes an in-flight retry without regranting its budget. */
    fun invalidate() { generation++ }
    fun accepts(retryGeneration: Long): Boolean = generation == retryGeneration

    /** A distinct queue entry has a fresh retry, but failed entries still count toward the skip cap. */
    fun newItem() { invalidate(); retried.clear() }

    /** A new source or a fresh playback session has its own retry and consecutive-failure budgets. */
    fun reset() { newItem(); skips = 0 }

    /** False on the first failure of [uri]; true when its retry budget is already spent. */
    fun alreadyRetried(uri: String): Boolean = !retried.add(uri)

    /** A song failed: [uri] is its address, [hasNext] whether the queue goes on after it. */
    fun failed(uri: String, hasNext: Boolean): Step = when {
        retried.add(uri) -> Step.RETRY
        hasNext && skips < maxSkips -> { skips++; Step.SKIP }
        else -> Step.STOP
    }

    /** Sustained playback breaks the skip streak, but cannot regrant this item’s retry. */
    fun played() { skips = 0 }

    companion object { const val MAX_SKIPS = 2 }
}
