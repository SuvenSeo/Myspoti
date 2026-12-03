package com.music.spotui.di

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which colour a screen paints when the server's answer and the local read race. */
class TintResolverTest {
    private val server = Color(0xFF123456)
    private val local = Color(0xFF654321)

    @Test fun theLocalColourPaintsAtOnceAndTheServersReplacesIt() {
        val r = TintResolver()
        assertEquals(local, r.onLocal(local))
        assertFalse(r.isSettled)
        assertEquals(server, r.onServer(server))
        assertTrue(r.isSettled)
    }

    @Test fun aLocalReadThatLandsAfterTheServerIsDropped() {
        val r = TintResolver()
        assertEquals(server, r.onServer(server))
        assertNull(r.onLocal(local))
    }

    @Test fun aFailedCallSettlesOnTheLocalColour() {
        val r = TintResolver()
        assertEquals(local, r.onLocal(local))
        assertNull(r.onServer(null))
        assertTrue(r.isSettled)
        // A colour that still arrives later is the better answer and replaces it.
        assertEquals(server, r.onServer(server))
    }

    @Test fun aServerColourWithNoLocalReadStillPaints() {
        val r = TintResolver()
        assertEquals(server, r.onServer(server))
        assertNull(r.onLocal(null))
    }

    @Test fun noColourAtAllIsNoColour() {
        val r = TintResolver()
        assertNull(r.onLocal(null))
        assertNull(r.onServer(null))
        assertTrue(r.isSettled)
    }

    @Test fun aServerAnswerThatIsNoColourDoesNotOverrideTheLocalRead() {
        // The server replied, but with nothing usable: the local colour already painted stands.
        val r = TintResolver()
        assertEquals(local, r.onLocal(local))
        assertNull(r.onServer(null))
    }
}
