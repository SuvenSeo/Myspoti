package com.music.spotui.widget

import com.music.spotui.widget.QueueWidgetContent.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The card the widget keeps on disk: the launcher asks it to draw again after a reboot or with the
 * app gone, and it has to say the same thing then.
 */
class WidgetSnapshotTest {

    @Test fun aCardSurvivesTheRoundTrip() {
        val card = QueueWidgetContent.of("Nightcall", "Kavinsky", "spotify:image:abc", playing = true,
            queue = listOf(Song("One", "A", "spotify:image:1"), Song("Two", "B", null), Song("Three", "C", null)))
        val saved = WidgetSnapshot().withContent(card).encode()
        val back = WidgetSnapshot.decode(saved)?.content()
        assertEquals(card, back)
    }

    @Test fun thePeekIsCappedWhenSaved() {
        // A card handed more rows than it draws keeps the two that play next.
        val card = QueueWidgetContent("Now", "Artist", null, true,
            listOf(Song("A", "a", null), Song("B", "b", null), Song("C", "c", null)))
        val saved = WidgetSnapshot.decode(WidgetSnapshot().withContent(card).encode())
        assertEquals(listOf("A", "B"), saved?.upNext?.map { it.title })
    }

    @Test fun nothingSavedIsNoCard() {
        assertNull(WidgetSnapshot.decode(null))
        assertNull(WidgetSnapshot.decode(""))
        assertNull(WidgetSnapshot.decode("   "))
    }

    @Test fun aBadWriteIsNoCard() {
        assertNull(WidgetSnapshot.decode("{\"title\": 12}"))
        assertNull(WidgetSnapshot.decode("not json at all"))
    }

    @Test fun anOlderCardMissingFieldsStillReads() {
        // A version that saved only the song, without the peek or the play state.
        val back = WidgetSnapshot.decode("{\"title\":\"Nightcall\",\"artist\":\"Kavinsky\"}")
        assertEquals("Nightcall", back?.title)
        assertTrue(back!!.upNext.isEmpty())
        assertFalse(back.playing)
        assertFalse(back.content().idle)
    }
}
