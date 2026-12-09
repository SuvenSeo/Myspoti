package com.music.spotui.ui.immersive.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueSetlistTest {
    @Test fun anUnknownTrackAfterAutoplayIsNotCalledARecommendation() {
        val order = listOf("manual", "next", "context", "auto1", "unknown", "auto2")
        val runs = QueueSetlist.runs(order, "next") { it.startsWith("auto") }

        assertEquals(listOf(false, true, false, true), runs.map { it.autoplay })
        assertEquals(listOf("context", "auto1", "unknown", "auto2"), runs.flatMap { order.subList(it.start, it.end) })
    }

    @Test fun duplicateTrackOccurrencesAndManualOrderSurviveGrouping() {
        val order = listOf("same", "next", "same~2", "ordinary", "same~3")
        val runs = QueueSetlist.runs(order, "next") { it.startsWith("same") }

        assertEquals(listOf(true, false, true), runs.map { it.autoplay })
        assertEquals(order.drop(2), runs.flatMap { order.subList(it.start, it.end) })
        assertNotEquals(runs.first().headingKey(order), runs.last().headingKey(order))
    }

    @Test fun noRemainingTracksMeansNoExtraSections() {
        assertTrue(QueueSetlist.runs(listOf("manual"), "next") { true }.isEmpty())
        assertTrue(QueueSetlist.runs(listOf("manual", "next"), "next") { true }.isEmpty())
    }
}
