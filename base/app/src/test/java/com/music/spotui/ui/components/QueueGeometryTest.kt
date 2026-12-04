package com.music.spotui.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

/**
 * The queue sheet's positions, against the running sum they replaced: the binary search must give
 * the same entry for every y the walk gave, including before the first row and past the last.
 */
class QueueGeometryTest {

    private fun walk(isHeader: List<Boolean>, rowPx: Float, headerPx: Float, y: Float): Int {
        var acc = 0f
        isHeader.forEachIndexed { i, header ->
            acc += if (header) headerPx else rowPx
            if (y < acc) return i
        }
        return isHeader.lastIndex
    }

    @Test
    fun `tops are the running sum, and one past the end`() {
        val tops = QueueGeometry.tops(listOf(true, false, false, true, false), rowPx = 60f, headerPx = 44f)
        assertEquals(listOf(0f, 44f, 104f, 164f, 208f, 268f), tops.toList())
        assertEquals(268f, QueueGeometry.top(tops, 5))
        assertEquals(268f, QueueGeometry.top(tops, 99))
        assertEquals(0f, QueueGeometry.top(tops, -1))
    }

    @Test
    fun `entryAt agrees with the walk everywhere, including the edges`() {
        val random = Random(7)
        repeat(50) {
            val size = 1 + random.nextInt(300)
            val header = List(size) { random.nextInt(8) == 0 }
            val rowPx = 40f + random.nextInt(40)
            val headerPx = 32f + random.nextInt(24)
            val tops = QueueGeometry.tops(header, rowPx, headerPx)
            val total = tops.last()
            val probes = (0..200).map { total * it / 200f } + listOf(-10f, 0f, total / 2, total, total + 500f)
            for (y in probes) {
                assertEquals("y=$y size=$size", walk(header, rowPx, headerPx, y), QueueGeometry.entryAt(tops, y))
            }
        }
    }
}
