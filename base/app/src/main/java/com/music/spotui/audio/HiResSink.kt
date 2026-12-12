/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.audio

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Keeps a Hi-Res song Hi-Res on its way to the speaker, with the app's own effects still heard.
 *
 * The player's sink is built with float output on. On its own, a sink that writes float runs none
 * of the app's audio stages (the segue, loudness, the equalizer, the vocal fader, crossfeed and
 * spatial): it skips its whole processor chain for float audio. This sink, set in front of it, runs
 * those same stages itself on each buffer, in float, then hands the result on. All six stages keep
 * the length of what they are given, so a buffer comes out the size it went in and the player's
 * clock is untouched.
 *
 * What decoders give it:
 * - float (any decoder, once [allowFloat] says so: the sink then tells the decoder float is welcome),
 * - 24 or 32-bit integer PCM (a WAV file read as it is), which it turns into float first.
 *
 * Silence skipping is a stage that shortens the audio, so it can't run here. While it is on,
 * [allowFloat] is false and every song takes the 16-bit way it took before (its stages, its
 * silence skipping and its speed in the sink behind this one), with Hi-Res audio cut to 16 bits
 * there, as it always was.
 */
@UnstableApi
class HiResSink(
    sink: AudioSink,
    private val stages: Array<AudioProcessor>,
    private val allowFloat: () -> Boolean,
) : ForwardingAudioSink(sink) {

    /** What the sink last heard and played: read by the lossless badge and Stats for nerds. */
    data class Path(
        /** The encoding the decoder handed over (C.ENCODING_PCM_*). */
        val sourceEncoding: Int,
        val sampleRate: Int,
        val channels: Int,
        /** True when the audio reaches the system mixer as float, every bit of the source kept. */
        val floatOut: Boolean,
    )

    @Volatile var path: Path? = null
        private set

    private enum class Mode { PASS, FLOAT_EFFECTS, TO_16 }

    private var mode = Mode.PASS
    private var sourceEncoding = C.ENCODING_INVALID
    private var configured: AudioProcessor.AudioFormat? = null
    private var active: List<AudioProcessor> = emptyList()
    private var converted: ByteBuffer = EMPTY
    /** The buffer handed on for the renderer's current one, until the sink behind takes it all. */
    private var pending: ByteBuffer? = null

    override fun getFormatSupport(format: Format): Int {
        if (MimeTypes.AUDIO_RAW == format.sampleMimeType && format.pcmEncoding == C.ENCODING_PCM_FLOAT && !allowFloat())
            // The decoder keeps to 16 bits (it asks for float only when float is supported as it is).
            return AudioSink.SINK_FORMAT_SUPPORTED_WITH_TRANSCODING
        return super.getFormatSupport(format)
    }

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        pending = null
        val enc = if (MimeTypes.AUDIO_RAW == inputFormat.sampleMimeType) inputFormat.pcmEncoding else C.ENCODING_INVALID
        val handled = enc == C.ENCODING_PCM_FLOAT || enc == C.ENCODING_PCM_24BIT || enc == C.ENCODING_PCM_32BIT
        mode = when {
            !handled -> Mode.PASS
            allowFloat() -> Mode.FLOAT_EFFECTS
            // Without float, the sink behind would still write 24 and 32-bit audio as float and
            // skip the stages: it gets 16 bits, as before, and runs them itself.
            else -> Mode.TO_16
        }
        sourceEncoding = enc
        // The stages are the sink chain's while this sink doesn't run them: their next float use
        // configures them again.
        if (mode != Mode.FLOAT_EFFECTS) configured = null
        when (mode) {
            Mode.PASS -> { active = emptyList(); super.configure(inputFormat, specifiedBufferSize, outputChannels) }
            Mode.TO_16 -> {
                active = emptyList()
                super.configure(inputFormat.buildUpon().setPcmEncoding(C.ENCODING_PCM_16BIT).build(), specifiedBufferSize, outputChannels)
            }
            Mode.FLOAT_EFFECTS -> {
                val f = AudioProcessor.AudioFormat(inputFormat.sampleRate, inputFormat.channelCount, C.ENCODING_PCM_FLOAT)
                // The same format again (the next song of a gapless queue): the stages carry on as
                // they are, with no flush, as they do in the sink's own chain.
                if (f != configured) {
                    active = stages.filter { stage ->
                        runCatching { stage.configure(f) }.isSuccess && stage.isActive
                    }
                    active.forEach { it.flush() }
                    configured = f
                }
                super.configure(inputFormat.buildUpon().setPcmEncoding(C.ENCODING_PCM_FLOAT).build(), specifiedBufferSize, outputChannels)
            }
        }
        path = if (enc == C.ENCODING_INVALID) null
            else Path(enc, inputFormat.sampleRate, inputFormat.channelCount, mode == Mode.FLOAT_EFFECTS)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (mode == Mode.PASS) return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        // The renderer hands the same buffer back while the sink behind is full: only a new one is
        // converted and run through the stages, once.
        val out = pending ?: prepare(buffer).also { pending = it }
        val done = super.handleBuffer(out, presentationTimeUs, encodedAccessUnitCount)
        if (done) pending = null
        return done
    }

    private fun prepare(buffer: ByteBuffer): ByteBuffer {
        // The renderer's buffer is the codec's, read only: it is read through a copy of its bounds.
        val input = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        return when (mode) {
            Mode.TO_16 -> toPcm16(input)
            else -> {
                var data = if (sourceEncoding == C.ENCODING_PCM_FLOAT) input.order(ByteOrder.nativeOrder()) else toFloat(input)
                for (stage in active) {
                    stage.queueInput(data)
                    data = stage.output
                }
                data
            }
        }
    }

    private fun room(size: Int): ByteBuffer {
        if (converted.capacity() < size) converted = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        converted.clear()
        return converted
    }

    private fun toFloat(input: ByteBuffer): ByteBuffer {
        val bytes = if (sourceEncoding == C.ENCODING_PCM_24BIT) 3 else 4
        val samples = input.remaining() / bytes
        val out = room(samples * 4)
        for (i in 0 until samples) out.putFloat(PcmConvert.toFloat(input, sourceEncoding))
        out.flip()
        return out
    }

    private fun toPcm16(input: ByteBuffer): ByteBuffer {
        val bytes = if (sourceEncoding == C.ENCODING_PCM_24BIT) 3 else 4
        val samples = input.remaining() / bytes
        val out = room(samples * 2)
        for (i in 0 until samples) out.putShort(PcmConvert.to16(PcmConvert.toFloat(input, sourceEncoding)))
        out.flip()
        return out
    }

    override fun flush() {
        pending = null
        active.forEach { it.flush() }
        super.flush()
    }

    override fun reset() {
        pending = null
        // The stages are the sink chain's too: they're reset here only while this sink runs them.
        if (mode == Mode.FLOAT_EFFECTS) active.forEach { it.reset() }
        active = emptyList()
        configured = null
        mode = Mode.PASS
        path = null
        super.reset()
    }

    private companion object {
        val EMPTY: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}

/** Sample conversions for [HiResSink], kept apart so the unit tests reach them without a player. */
object PcmConvert {
    /** Reads one little-endian sample of [encoding] (float, 24 or 32-bit integer) as a float in [-1, 1). */
    fun toFloat(input: ByteBuffer, encoding: Int): Float = when (encoding) {
        C.ENCODING_PCM_FLOAT -> input.getFloat()
        C.ENCODING_PCM_24BIT -> {
            val b0 = input.get().toInt() and 0xFF
            val b1 = input.get().toInt() and 0xFF
            val b2 = input.get().toInt()
            ((b2 shl 16) or (b1 shl 8) or b0) / 8_388_608f
        }
        C.ENCODING_PCM_32BIT -> input.getInt() / 2_147_483_648f
        else -> error("Unhandled encoding $encoding")
    }

    /** One float sample as 16-bit, clipped to full scale. */
    fun to16(sample: Float): Short = (sample * 32768f).toInt().coerceIn(-32768, 32767).toShort()
}
