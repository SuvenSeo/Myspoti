package com.music.spotui.data.scrobble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The durable scrobble queue: order, dedupe, and when a sent listen leaves it. */
class ScrobbleQueueTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun queue(file: File = File(tmp.root, "queue.jsonl")) = ScrobbleQueue(file)

    private fun entry(id: String, at: Long, sent: Set<ScrobbleService> = emptySet()) =
        ScrobbleEntry(id, "Artist", "Title", "Album", 240, at, "SPOTIFY", sent)

    @Test fun listensLeaveInTheOrderTheyPlayed() {
        val q = queue()
        q.add(entry("c", 300L))
        q.add(entry("a", 100L))
        q.add(entry("b", 200L))
        assertEquals(listOf("a", "b", "c"), q.all().map { it.id })
    }

    @Test fun theSameListenIsNeverQueuedTwice() {
        val q = queue()
        assertTrue(q.add(entry("a", 100L)))
        assertFalse(q.add(entry("a", 100L)))
        assertEquals(1, q.all().size)
    }

    @Test fun theQueueSurvivesARestart() {
        val file = File(tmp.root, "queue.jsonl")
        queue(file).add(entry("a", 100L))
        val reopened = queue(file)
        assertEquals(listOf("a"), reopened.all().map { it.id })
        assertEquals(1, reopened.count(ScrobbleService.LASTFM))
    }

    @Test fun aListenLeavesOnceEveryEnabledServiceTookIt() {
        val q = queue()
        q.add(entry("a", 100L))
        val both = setOf(ScrobbleService.LASTFM, ScrobbleService.LISTENBRAINZ)
        q.markSent(listOf("a"), ScrobbleService.LASTFM, both)
        assertEquals(0, q.count(ScrobbleService.LASTFM))
        assertEquals(1, q.count(ScrobbleService.LISTENBRAINZ))
        assertEquals(1, q.all().size)
        q.markSent(listOf("a"), ScrobbleService.LISTENBRAINZ, both)
        assertTrue(q.all().isEmpty())
    }

    @Test fun aDisabledServiceKeepsTheListenForLater() {
        val q = queue()
        q.add(entry("a", 100L))
        q.markSent(listOf("a"), ScrobbleService.LASTFM, setOf(ScrobbleService.LASTFM))
        assertTrue(q.all().isEmpty())
        // Nothing is dropped by a prune while no service is on.
        q.add(entry("b", 200L))
        q.prune(emptySet())
        assertEquals(1, q.all().size)
    }

    @Test fun onlyTheNamedListensAreMarked() {
        val q = queue()
        q.add(entry("a", 100L))
        q.add(entry("b", 200L))
        q.markSent(listOf("a"), ScrobbleService.LASTFM, setOf(ScrobbleService.LASTFM))
        assertEquals(listOf("b"), q.pending(ScrobbleService.LASTFM).map { it.id })
    }

    @Test fun aDamagedLineDoesNotLoseTheRest() {
        val file = File(tmp.root, "queue.jsonl")
        file.writeText("not json\n" + """{"id":"ok","artist":"A","title":"T","album":"","dur":200,"at":50,"src":"SPOTIFY","sent":[]}""" + "\n")
        assertEquals(listOf("ok"), queue(file).all().map { it.id })
    }
}
