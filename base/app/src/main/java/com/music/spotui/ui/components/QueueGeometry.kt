package com.music.spotui.ui.components

/**
 * The queue sheet's row positions: where each entry starts, summed once.
 *
 * The sheet lays its rows out at fixed heights ([QueueRowHeight], [QueueHeaderHeight]), so where an
 * entry begins is arithmetic, not a measurement — and it was done as one: [tops] was a running sum
 * over every entry before the one asked for, called for the row under the finger and again in the
 * draw phase, so dragging a long queue added every height hundreds of times a frame.
 */
internal object QueueGeometry {

    /** Where each entry starts, and the total at [size]: `out[i]` is the top of entry i, `out[i + 1]` its end. */
    fun tops(isHeader: List<Boolean>, rowPx: Float, headerPx: Float): FloatArray {
        val out = FloatArray(isHeader.size + 1)
        var y = 0f
        isHeader.forEachIndexed { i, header ->
            out[i] = y
            y += if (header) headerPx else rowPx
        }
        out[isHeader.size] = y
        return out
    }

    /** The top of entry [index], or the end of the list for one past it. */
    fun top(tops: FloatArray, index: Int): Float = when {
        tops.isEmpty() -> 0f
        index <= 0 -> 0f
        index >= tops.size -> tops.last()
        else -> tops[index]
    }

    /**
     * The entry a y position (in the list's own coordinates) falls in: the last one starting at or
     * above it, and 0 for a y before the first — the same answer the running sum gave, found by
     * binary search rather than a walk.
     */
    fun entryAt(tops: FloatArray, y: Float): Int {
        if (tops.size <= 1) return 0
        var lo = 0
        var hi = tops.size - 2
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (tops[mid] <= y) lo = mid else hi = mid - 1
        }
        return lo
    }
}
