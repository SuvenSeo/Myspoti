package com.music.spotui.di

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class LoudnessProcessorTest {
    private var previousLevel: Loudness.Level? = null

    @Before fun level() {
        previousLevel = Loudness.level
        Loudness.level = Loudness.Level.NORMAL
    }

    @After fun restoreLevel() { Loudness.level = previousLevel }

    private fun processor(lufs: Float?) = LoudnessProcessor().apply {
        follow(lufs)
        configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
        flush()
    }

    private fun sample(p: LoudnessProcessor): Float {
        val buf = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
        buf.putFloat(0.5f)
        buf.flip()
        p.queueInput(buf)
        return p.output.order(ByteOrder.nativeOrder()).float
    }

    @Test fun `a measured track uses its selected attenuation on the first frame and after a seek`() {
        val p = processor(-8f)
        assertEquals(0.250594f, sample(p), 0.00001f)
        p.flush()
        assertEquals(0.250594f, sample(p), 0.00001f)
    }

    @Test fun `an unmeasured play uses unity until a new measurement is expressly selected`() {
        val p = processor(null)
        assertEquals(0.5f, sample(p), 0f)
        p.flush()
        assertEquals(0.5f, sample(p), 0f)

        p.follow(-8f)
        p.flush()
        assertEquals(0.250594f, sample(p), 0.00001f)
    }
    @Test fun `normalization off copies even near clipping and after a seek`() {
        Loudness.level = null
        val p = LoudnessProcessor().apply {
            follow(-25f)
            configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
            flush()
        }
        fun copy() {
            val samples = shortArrayOf(Short.MIN_VALUE, -2345, 0, 2345, Short.MAX_VALUE)
            val input = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
            samples.forEach { input.putShort(it) }
            input.flip()
            p.queueInput(input)
            val output = p.output.order(ByteOrder.nativeOrder())
            for (sample in samples) assertEquals(sample, output.short)
        }
        copy()
        p.flush()
        copy()
    }

}
