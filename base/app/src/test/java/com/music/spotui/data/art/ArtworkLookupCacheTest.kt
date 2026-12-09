package com.music.spotui.data.art

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkLookupCacheTest {
    @Test fun memoryReadDoesNotWaitForColdDiskLoad() {
        val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val readers = Executors.newSingleThreadExecutor()
        val began = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        try {
            val cache = ArtworkLookupCache(2, io, read = {
                began.countDown()
                check(unblock.await(5, TimeUnit.SECONDS))
                linkedMapOf("cover" to "url", "miss" to "")
            }, write = {})
            cache.warm()
            assertTrue(began.await(2, TimeUnit.SECONDS))
            assertNull(readers.submit<String?> { cache.get("cover") }.get(1, TimeUnit.SECONDS))
            unblock.countDown()
            runBlocking { withTimeout(2_000) { cache.awaitLoaded() } }
            assertEquals("url", cache.get("cover"))
            assertEquals("", cache.get("miss"))
        } finally {
            unblock.countDown()
            readers.shutdownNow()
            io.cancel()
        }
    }

    @Test fun lookupsStayLiveDuringWriteAndUpdatesAreCoalesced() {
        val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val readers = Executors.newSingleThreadExecutor()
        val firstWrite = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        val saved = LinkedBlockingQueue<Map<String, String>>()
        try {
            val cache = ArtworkLookupCache(2, io, read = { linkedMapOf("old" to "0") }, write = {
                saved += it
                firstWrite.countDown()
                check(unblock.await(5, TimeUnit.SECONDS))
            })
            runBlocking { withTimeout(2_000) { cache.awaitLoaded() } }
            cache.remember("first", "1")
            assertTrue(firstWrite.await(2, TimeUnit.SECONDS))
            assertEquals("0", readers.submit<String?> { cache.get("old") }.get(1, TimeUnit.SECONDS))
            repeat(30) { cache.remember("hot", it.toString()) }
            assertNull(cache.get("first"))
            unblock.countDown()
            assertEquals(mapOf("old" to "0", "first" to "1"), saved.poll(2, TimeUnit.SECONDS))
            assertEquals(mapOf("old" to "0", "hot" to "29"), saved.poll(2, TimeUnit.SECONDS))
            assertNull(saved.poll(150, TimeUnit.MILLISECONDS))
        } finally {
            unblock.countDown()
            readers.shutdownNow()
            io.cancel()
        }
    }
}
