package com.music.spotui.audio.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioRingTest {

    @Test
    fun `reads the newest samples in order`() {
        val ring = AudioRing(frames = 8, channels = 1)
        ring.write(ShortArray(5) { (it + 1).toShort() })
        val out = ShortArray(5)
        assertEquals(5, ring.readLatest(out))
        assertArrayEquals(shortArrayOf(1, 2, 3, 4, 5), out)
    }

    @Test
    fun `a full ring overwrites the oldest and counts the drop`() {
        val ring = AudioRing(frames = 4, channels = 1)
        ring.write(shortArrayOf(1, 2, 3, 4))
        ring.write(shortArrayOf(5, 6))
        val out = ShortArray(4)
        assertEquals(4, ring.readLatest(out))
        assertArrayEquals(shortArrayOf(3, 4, 5, 6), out)
        assertEquals(2L, ring.counters().dropped)
        assertEquals(6L, ring.counters().written)
    }

    @Test
    fun `one huge write keeps only the tail`() {
        val ring = AudioRing(frames = 4, channels = 1)
        ring.write(shortArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9))
        val out = ShortArray(4)
        ring.readLatest(out)
        assertArrayEquals(shortArrayOf(6, 7, 8, 9), out)
        assertEquals(5L, ring.counters().dropped)
    }

    @Test
    fun `reading more than is held returns what is held`() {
        val ring = AudioRing(frames = 16, channels = 1)
        ring.write(shortArrayOf(7, 8, 9))
        val out = ShortArray(10) { -1 }
        assertEquals(3, ring.readLatest(out))
        assertArrayEquals(shortArrayOf(7, 8, 9), out.copyOfRange(0, 3))
        assertEquals("the tail is left untouched", -1, out[3].toInt())
    }

    @Test
    fun `chunked writes are the same as one write`() {
        val a = AudioRing(frames = 10, channels = 1)
        val b = AudioRing(frames = 10, channels = 1)
        val all = ShortArray(20) { (it + 1).toShort() }
        a.write(all)
        for (i in all.indices) b.write(shortArrayOf(all[i]))
        val outA = ShortArray(10); val outB = ShortArray(10)
        a.readLatest(outA); b.readLatest(outB)
        assertArrayEquals(outA, outB)
        assertEquals(a.counters().dropped, b.counters().dropped)
    }

    @Test
    fun `stereo frames are downmixed to mono at their own level`() {
        val ring = AudioRing(frames = 8, channels = 2)
        // Two frames: (left 16384, right 16384) and (left −32768, right 0).
        ring.write(shortArrayOf(16384, 16384, -32768, 0))
        val out = FloatArray(4)
        assertEquals(2, ring.readLatestMono(out))
        assertEquals(0.5f, out[0], 0.001f)
        assertEquals(-0.5f, out[1], 0.001f)
        assertEquals(2, ring.bufferedFrames())
    }

    @Test
    fun `wraparound keeps the mono window contiguous`() {
        val ring = AudioRing(frames = 4, channels = 2)
        ring.write(shortArrayOf(1, 1, 2, 2, 3, 3)) // 3 frames in a 4-frame ring
        ring.write(shortArrayOf(4, 4))             // wraps: now 4 frames, 1 dropped
        val out = FloatArray(4)
        assertEquals(4, ring.readLatestMono(out))
        // Frames 1..4 at 1/32768 each, in order.
        for (i in 0 until 4) assertEquals((i + 1) / 32768f, out[i], 1e-6f)
    }

    @Test
    fun `clear empties the ring without losing the counters`() {
        val ring = AudioRing(frames = 4, channels = 1)
        ring.write(shortArrayOf(1, 2, 3, 4, 5))
        val dropped = ring.counters().dropped
        ring.clear()
        assertEquals(0, ring.bufferedFrames())
        assertEquals(0, ring.readLatest(ShortArray(4)))
        assertEquals(dropped, ring.counters().dropped)
        assertTrue(ring.counters().written > 0)
    }
}
