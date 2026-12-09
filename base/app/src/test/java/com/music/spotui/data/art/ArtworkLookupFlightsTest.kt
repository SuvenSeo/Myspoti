package com.music.spotui.data.art

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtworkLookupFlightsTest {
    @Test fun bridgeAndSleeveShareOneCatalogueLookupAndBothSeeTheAnswer() = runBlocking {
        val flights = ArtworkLookupFlights()
        val release = CompletableDeferred<Unit>()
        val key = Artwork.lookup("69kOkLUCkxIZYexIgSG8rq", "Get Lucky", "Daft Punk", "Random Access Memories")!!.key
        var queries = 0
        val bridge = async(start = CoroutineStart.UNDISPATCHED) {
            flights.resolve(key) { queries++; release.await(); "art" }
        }
        val sleeve = async(start = CoroutineStart.UNDISPATCHED) {
            flights.resolve(key) { queries++; "wrong worker" }
        }
        release.complete(Unit)
        assertEquals("art", bridge.await())
        assertEquals("art", sleeve.await())
        assertEquals(1, queries)
    }

    @Test fun cancelledTrackLookupDoesNotPinAWorkerOrPoisonTheNextRequest() = runBlocking {
        val flights = ArtworkLookupFlights()
        val release = CompletableDeferred<Unit>()
        val bridge = async(start = CoroutineStart.UNDISPATCHED) {
            flights.resolve("track") { release.await(); "abandoned" }
        }
        val sleeve = async(start = CoroutineStart.UNDISPATCHED) {
            flights.resolve("track") { error("already running") }
        }
        bridge.cancelAndJoin()
        assertNull(sleeve.await())
        assertEquals("fresh", flights.resolve("track") { "fresh" })
    }
}
