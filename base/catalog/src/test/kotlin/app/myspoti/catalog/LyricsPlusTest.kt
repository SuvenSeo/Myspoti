/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti.catalog

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsPlusTest {
    private fun notFound(vararg statuses: Pair<String, String>, message: String = "Lyrics not found in sources: a, b") =
        """{"error":{"message":"$message","status":404,"details":{"searchedSources":[]}},"processingTime":{"sourcesStatus":{${
            statuses.joinToString(",") { (k, v) -> "\"$k\":{\"status\":\"$v\",\"elapsedMs\":10}" }
        }}}}"""

    @Test fun `the query sends the title, the artist and the whole seconds only`() {
        val p = LyricsPlus.path("Made Up Tune", "Nobody Band", "First Record", 201_500)
        // A source, an album or decimals each made the server miss what it has (17 Nov. 2026).
        assertEquals("/v2/lyrics/get?title=Made+Up+Tune&artist=Nobody+Band&duration=201", p)
        val bare = LyricsPlus.path("A", "B", " ", 0)
        assertFalse(bare.contains("album=")); assertFalse(bare.contains("duration="))
        // Values the server would refuse for their length are cut.
        assertTrue(LyricsPlus.path("x".repeat(900), "B", null, 0).length < 400)
    }

    @Test fun `a not found is only one when the providers answered`() {
        assertEquals(LyricsPlus.Answer.Missing, LyricsPlus.classify(404, notFound("apple" to "BAD", "qq" to "BAD")))
        // A provider skipped beside one that answered (not configured, its circuit open): still an answer.
        assertEquals(LyricsPlus.Answer.Missing, LyricsPlus.classify(404, notFound("apple" to "SKIP", "lyricsplus" to "BAD")))
        assertEquals(LyricsPlus.Answer.Unsure(true), LyricsPlus.classify(404, notFound("apple" to "RTO", "qq" to "BAD")))
        assertEquals(LyricsPlus.Answer.Unsure(true), LyricsPlus.classify(404, notFound(message = "Lyrics not found: request timed out or was canceled")))
        // Every provider skipped: the server answered from its cache only, or all its circuits are open.
        assertEquals(LyricsPlus.Answer.Unsure(false), LyricsPlus.classify(404, notFound("apple" to "SKIP", "qq" to "SKIP")))
        assertEquals(LyricsPlus.Answer.Missing, LyricsPlus.classify(404, """{"error":"Lyrics not found"}"""))
        assertEquals(LyricsPlus.Answer.Missing, LyricsPlus.classify(404, "not json"))
    }

    @Test fun `limits, busy servers and refusals are told apart`() {
        assertEquals(LyricsPlus.Answer.Found, LyricsPlus.classify(200, "{}"))
        assertEquals(LyricsPlus.Answer.RateLimited(4_000), LyricsPlus.classify(429, """{"error":"Too Many Requests"}""", 4_000))
        assertEquals(LyricsPlus.Answer.Busy(1_000), LyricsPlus.classify(503, """{"error":"Server Busy"}""", 1_000))
        assertEquals(LyricsPlus.Answer.Refused("Access restricted"), LyricsPlus.classify(403, """{"error":"Forbidden","message":"Access restricted"}"""))
        assertEquals(LyricsPlus.Answer.Failed, LyricsPlus.classify(500, """{"error":"Internal Server Error"}"""))
        assertEquals(LyricsPlus.Answer.Missing, LyricsPlus.classify(400, """{"error":"Missing required parameters"}"""))
        assertFalse(LyricsPlus.timed("None")); assertTrue(LyricsPlus.timed("Word")); assertTrue(LyricsPlus.timed(null))
    }

    @Test fun `a busy host lets the next one answer`() = runBlocking {
        val asked = mutableListOf<String>()
        val fetch = Fetch { url ->
            asked += url.substringBefore("/v2")
            if (url.startsWith(LyricsPlus.HOSTS[0])) Response(503, """{"error":"Server Busy"}""", 1_000)
            else Response(200, """{"type":"Word","metadata":{"source":"Apple","title":"Made Up Tune","artist":"Nobody Band"},
                "lyrics":[{"time":1000,"duration":800,"text":"la la","syllabus":[{"time":1000,"duration":400,"text":"la "},{"time":1400,"duration":400,"text":"la"}]}]}""")
        }
        val l = OpenLyrics(fetch).lyricsPlus("Made Up Tune", "Nobody Band", 180_000, "First Record")!!
        assertEquals(LyricsPlus.HOSTS, asked)
        assertTrue(l.wordSynced)
        assertEquals("Apple Music · LyricsPlus", l.provider)
    }

    @Test fun `only the mirror is asked explicitly for Apple lyrics`() = runBlocking {
        val asked = mutableListOf<String>()
        val fetch = Fetch { url ->
            asked += url
            val source = if (url.endsWith("&source=apple")) "Apple" else "QQ Music"
            Response(200, """{"type":"Line","metadata":{"source":"$source","title":"Made Up Tune","artist":"Nobody Band"},
                "lyrics":[{"time":1000,"text":"sample"}]}""")
        }
        val lyrics = OpenLyrics(fetch).lyricsPlus("Made Up Tune", "Nobody Band", 0)
        assertEquals(LyricsPlus.APPLE_PROVIDER, lyrics?.provider)
        assertEquals(LyricsPlus.HOSTS, asked.map { it.substringBefore("/v2") })
        assertFalse(asked.first().contains("source="))
        assertTrue(asked.last().endsWith("&source=apple"))
    }

    @Test fun `plain lyrics are not passed off as timed`() = runBlocking {
        val fetch = Fetch { Response(200, """{"type":"None","lyrics":[{"time":0,"duration":0,"text":"first words"},{"time":0,"duration":0,"text":"more words"}]}""") }
        val l = OpenLyrics(fetch).lyricsPlus("Made Up Tune", "Nobody Band", 0)!!
        assertFalse(l.synced)
        assertFalse(l.wordSynced)
        assertEquals(2, l.lines.size)
    }

    @Test fun `a different song is rejected at every endpoint`() = runBlocking {
        var calls = 0
        val fetch = Fetch { calls++; Response(200, """{"type":"Line","metadata":{"title":"Other Tune","artist":"Other Band"},"lyrics":[{"time":0,"text":"x"}]}""") }
        assertNull(OpenLyrics(fetch).lyricsPlus("Made Up Tune", "Nobody Band", 0))
        assertEquals(3, calls)
    }
}
