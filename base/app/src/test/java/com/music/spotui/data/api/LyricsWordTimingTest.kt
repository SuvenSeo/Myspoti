package com.music.spotui.data.api

import com.music.spotui.data.entity.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Word timing in the two formats that carry it outside Apple's TTML: Enhanced LRC (A2), which the app
 * used to render as literal `<mm:ss.xx>` text, and NetEase's yrc, which it never asked for.
 *
 * The parsers are private (they are reached through [LyricsApi]'s own providers), so the test goes in
 * the same way [LyricsApiAuditTest] does.
 */
class LyricsWordTimingTest {

    private fun parse(name: String, raw: String): List<LyricLine> {
        val method = LyricsApi::class.java.getDeclaredMethod(name, String::class.java)
        method.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return method.invoke(LyricsApi, raw) as List<LyricLine>
    }

    @Test
    fun `A2 word tags are timing, not text`() {
        val lines = parse("parseLrc", "[00:12.00]<00:12.00>Hello <00:12.40>world\n[00:14.00]<00:14.00>again")
        assertEquals(2, lines.size)
        assertEquals("Hello world", lines[0].text)
        assertFalse("a tag must never reach the text", lines[0].text.contains("<"))
        val words = assertNotNull(lines[0].words).let { lines[0].words!! }
        assertEquals(listOf("Hello", "world"), words.map { it.text })
        assertEquals(12_000L, words[0].startMs)
        assertEquals(12_400L, words[1].startMs)
        // The last word runs to the next line's time rather than to a guess.
        assertEquals(14_000L, words[1].endMs)
    }

    @Test
    fun `a plain LRC line keeps no words`() {
        val lines = parse("parseLrc", "[00:12.00]Hello world")
        assertEquals("Hello world", lines.single().text)
        assertEquals(null, lines.single().words)
    }

    @Test
    fun `yrc lines carry word starts and ends`() {
        val lines = parse("parseYrc", "[12000,2000](12000,400,0)Hello (12400,1600,0)world\n[14000,1000](14000,1000,0)again")
        assertEquals(2, lines.size)
        assertEquals(12_000L, lines[0].timeMs)
        assertEquals("Hello world", lines[0].text)
        val words = lines[0].words!!
        assertEquals(12_000L, words[0].startMs)
        assertEquals(12_400L, words[0].endMs)
        assertEquals(12_400L, words[1].startMs)
        assertEquals(14_000L, words[1].endMs)
    }

    @Test
    fun `a blank or credit line is dropped upstream, and an empty yrc yields nothing`() {
        assertEquals(0, parse("parseYrc", "").size)
        assertEquals(0, parse("parseYrc", "[12000,2000]").size)
    }
}
