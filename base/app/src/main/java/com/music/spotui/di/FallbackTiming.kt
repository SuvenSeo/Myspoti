package com.music.spotui.di

/** The player can wait for readiness before sending anything. Only a dispatch starts this timer. */
internal class FallbackTiming {
    private var dispatchedAt: Long? = null
    val dispatched: Boolean get() = dispatchedAt != null
    fun onDispatch(nowMs: Long) { if (!dispatched) dispatchedAt = nowMs }
    fun expired(nowMs: Long, budgetMs: Long): Boolean =
        dispatchedAt?.let { nowMs - it >= budgetMs } ?: false
}
