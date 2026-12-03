package com.music.spotui.audio.capture

import kotlin.math.min

/**
 * The capture loop's decoded sound, kept only as far back as the next reader needs it: a bounded
 * ring of interleaved PCM16 samples. The recorder thread writes, the pulse thread reads the newest
 * window; when the reader falls behind, the oldest samples are dropped rather than the newest
 * (dropped counts them, so a test can tell a starved reader from a quiet one).
 *
 * The ring holds [frames] frames of [channels] samples. Both ends take one lock, which is the
 * price of a buffer shared by two threads; the copy in and out is two array copies.
 */
class AudioRing(val frames: Int, val channels: Int = 2) {
    init {
        require(frames > 0) { "frames must be positive" }
        require(channels in 1..2) { "channels $channels" }
    }

    private val samples = ShortArray(frames * channels)

    /** Next slot written, in samples. */
    private var writeAt = 0

    /** Samples held, at most [samples].size. */
    private var buffered = 0

    private var dropped = 0L
    private var written = 0L

    /** Copies [count] samples (interleaved, as the recorder decoded them), overwriting the oldest. */
    @Synchronized
    fun write(src: ShortArray, count: Int = src.size) {
        if (count <= 0) return
        val n = min(count, src.size)
        var off = 0
        var left = n
        while (left > 0) {
            val chunk = min(left, samples.size - writeAt)
            System.arraycopy(src, off, samples, writeAt, chunk)
            writeAt = (writeAt + chunk) % samples.size
            off += chunk
            left -= chunk
        }
        val overflow = buffered + n - samples.size
        if (overflow > 0) {
            dropped += overflow
            buffered = samples.size
        } else {
            buffered += n
        }
        written += n
    }

    /**
     * The newest samples, oldest first, into [out] (as many as fit and are held). Returns how many
     * were copied; with fewer held than asked for, [out] keeps its tail untouched and the copy
     * starts at index 0.
     */
    @Synchronized
    fun readLatest(out: ShortArray): Int {
        val take = min(buffered, out.size)
        if (take == 0) return 0
        val start = ((writeAt - take) % samples.size + samples.size) % samples.size
        val first = min(take, samples.size - start)
        System.arraycopy(samples, start, out, 0, first)
        if (first < take) System.arraycopy(samples, 0, out, first, take - first)
        return take
    }

    /**
     * The newest [out.size] frames downmixed to mono in −1..1: each frame's channels averaged, so a
     * stereo capture of one sound reaches the analyser once, at its own level.
     */
    @Synchronized
    fun readLatestMono(out: FloatArray): Int {
        val want = out.size
        val heldFrames = buffered / channels
        val take = min(heldFrames, want)
        if (take == 0) return 0
        var at = writeAt - take * channels
        if (at < 0) at += samples.size
        val scale = 1f / 32768f
        for (i in 0 until take) {
            var sum = 0
            var j = at
            for (c in 0 until channels) {
                sum += samples[j]
                j = (j + 1) % samples.size
            }
            out[i] = sum * scale / channels
            at = (at + channels) % samples.size
        }
        return take
    }

    /** Frames (not samples) held right now. */
    @Synchronized
    fun bufferedFrames(): Int = buffered / channels

    /** Samples thrown away because the reader was behind, and samples ever written. */
    @Synchronized
    fun counters(): Counters = Counters(dropped, written)

    data class Counters(val dropped: Long, val written: Long)

    @Synchronized
    fun clear() {
        writeAt = 0
        buffered = 0
    }
}
