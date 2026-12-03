package com.music.spotui.audio.karaoke

import com.music.spotui.data.entity.LyricLine
import com.music.spotui.data.entity.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcTest {
    @Test
    fun writesLineStamps() {
        val text = Lrc.write(listOf(LyricLine(65_340, "Hello"), LyricLine(125_000, "World")), "Song", "Artist", 180_000)
        assertTrue(text.contains("[ti:Song]"))
        assertTrue(text.contains("[ar:Artist]"))
        assertTrue(text.contains("[length:03:00]"))
        assertTrue(text.contains("[01:05.34]Hello"))
        assertTrue(text.contains("[02:05.00]World"))
    }

    @Test
    fun writesWordStamps() {
        val line = LyricLine(12_000, "Hello world", listOf(LyricWord(12_000, 12_400, "Hello"), LyricWord(12_500, 13_000, "world")))
        val text = Lrc.write(listOf(line))
        assertTrue(text.contains("[00:12.00]<00:12.00>Hello <00:12.50>world"))
    }

    @Test
    fun parsesPlainLines() {
        val lines = Lrc.parse("[00:10.50]First\n[00:20.00]Second")
        assertEquals(2, lines.size)
        assertEquals(10_500L, lines[0].timeMs)
        assertEquals("First", lines[0].text)
        assertNull(lines[0].words)
        assertEquals(20_000L, lines[1].timeMs)
    }

    @Test
    fun parsesWordStamps() {
        val lines = Lrc.parse("[00:12.00]<00:12.00>Hello <00:12.50>world")
        assertEquals(1, lines.size)
        val words = lines[0].words.orEmpty()
        assertEquals(2, words.size)
        assertEquals("Hello", words[0].text)
        assertEquals(12_000L, words[0].startMs)
        assertEquals(12_500L, words[1].startMs)
        assertEquals("Hello world", lines[0].text)
    }

    @Test
    fun parsesThreeDigitFractions() {
        val lines = Lrc.parse("[01:02.345]Line")
        assertEquals(62_345L, lines[0].timeMs)
    }

    @Test
    fun roundTripsTiming() {
        val original = listOf(LyricLine(1_500, "One"), LyricLine(3_250, "Two"), LyricLine(9_990, "Three"))
        val parsed = Lrc.parse(Lrc.write(original))
        assertEquals(original.map { it.timeMs }, parsed.map { it.timeMs })
        assertEquals(original.map { it.text }, parsed.map { it.text })
    }

    @Test
    fun ignoresMetadataAndBlankLines() {
        val lines = Lrc.parse("[ti:Song]\n[ar:Artist]\n[offset:0]\n\n[00:01.00]Only")
        assertEquals(1, lines.size)
        assertEquals("Only", lines[0].text)
    }

    @Test
    fun splitsRepeatedStamps() {
        val lines = Lrc.parse("[00:01.00][00:05.00]Chorus")
        assertEquals(2, lines.size)
        assertEquals(1_000L, lines[0].timeMs)
        assertEquals(5_000L, lines[1].timeMs)
        assertEquals("Chorus", lines[1].text)
    }
}
