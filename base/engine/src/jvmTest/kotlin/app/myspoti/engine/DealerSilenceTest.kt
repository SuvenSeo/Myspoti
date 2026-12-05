package app.myspoti.engine

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * A dealer socket that goes silent without closing (a network change, a forgotten NAT entry) is
 * taken as dropped once no frame at all came for three pings, on the test's virtual clock.
 */
class DealerSilenceTest {
    private class Started(val rig: Rig, val events: List<EngineEvent>)

    private suspend fun TestScope.started(): Started {
        val rig = Rig(backgroundScope)
        val events = ArrayList<EngineEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { rig.engine.events.collect { events += it } }
        rig.start()
        runCurrent()
        return Started(rig, events)
    }

    private fun Started.disconnects() = events.count { it is EngineEvent.Disconnected }
    private fun Started.pings() = rig.sockets.socket.sent.count { it == """{"type":"ping"}""" }

    @Test
    fun a_silent_socket_is_dropped_after_three_pings() = runTest {
        val s = started()
        advanceTimeBy(NativeEngine.DEALER_SILENCE_MS - 1_000); runCurrent()
        assertEquals(0, s.disconnects(), "${s.events}")
        advanceTimeBy(2_000); runCurrent()
        assertEquals(1, s.disconnects(), "${s.events}")
        assertTrue(s.events.any { it is EngineEvent.Failure && it.message.startsWith("dealer: no frame") }, "${s.events}")
        // The socket is closed too: nothing more is read from it.
        assertTrue(s.rig.sockets.socket.incoming.isClosedForSend)
    }

    @Test
    fun answered_pings_keep_the_socket() = runTest {
        val s = started()
        repeat(10) {
            advanceTimeBy(NativeEngine.DEALER_PING_MS); runCurrent()
            s.rig.sockets.socket.incoming.trySend("""{"type":"pong"}""")
            runCurrent()
        }
        assertEquals(10, s.pings())
        assertEquals(0, s.disconnects(), "${s.events}")
    }

    @Test
    fun any_frame_counts_and_silence_is_measured_from_the_last_one() = runTest {
        val s = started()
        advanceTimeBy(80_000); runCurrent()
        s.rig.sockets.socket.incoming.trySend("""{"type":"message","uri":"hm://somewhere/else","payloads":[]}""")
        runCurrent()
        advanceTimeBy(80_000); runCurrent()
        assertEquals(0, s.disconnects(), "${s.events}")
        advanceTimeBy(11_000); runCurrent()
        assertEquals(1, s.disconnects(), "${s.events}")
    }

    @Test
    fun a_closed_socket_is_dropped_once_at_once() = runTest {
        val s = started()
        s.rig.sockets.socket.close()
        runCurrent()
        assertEquals(1, s.disconnects())
        advanceTimeBy(NativeEngine.DEALER_SILENCE_MS * 2); runCurrent()
        assertEquals(1, s.disconnects())
        assertFalse(s.events.any { it is EngineEvent.Failure && it.message.startsWith("dealer: no frame") }, "${s.events}")
    }
}
