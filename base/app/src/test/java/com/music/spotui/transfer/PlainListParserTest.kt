/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainListParserTest {

    @Test fun artistDashTitleLinesAreSplit() {
        val rows = PlainListParser.parse("Daft Punk - Get Lucky\nToto - Africa\n").tracks
        assertEquals(listOf("Get Lucky", "Africa"), rows.map { it.title })
        assertEquals(listOf("Daft Punk", "Toto"), rows.map { it.artist })
    }

    @Test fun enAndEmDashesAndTabsAlsoSplit() {
        val rows = PlainListParser.parse("A – B\nC — D\nE\tF\n").tracks
        assertEquals(listOf("B", "D", "F"), rows.map { it.title })
        assertEquals(listOf("A", "C", "E"), rows.map { it.artist })
    }

    @Test fun aLineWithoutASeparatorIsATitleOnly() {
        val row = PlainListParser.parse("Just A Title\n").tracks.single()
        assertEquals("Just A Title", row.title)
        assertEquals("", row.artist)
    }

    @Test fun commentsAndBlankLinesAreIgnored() {
        val rows = PlainListParser.parse("#EXTM3U\n\n// note\nA - B\n").tracks
        assertEquals(1, rows.size)
    }

    @Test fun aByteOrderMarkDoesNotLeakIntoTheFirstTitle() {
        val row = PlainListParser.parse("\uFEFFA - B\n").tracks.single()
        assertEquals("A", row.artist)
        assertEquals("B", row.title)
    }

    @Test fun anArtistNameWithADashSplitsOnTheFirstSeparator() {
        val row = PlainListParser.parse("AC/DC - Back in Black - Live\n").tracks.single()
        assertEquals("AC/DC", row.artist)
        assertEquals("Back in Black - Live", row.title)
    }
}
