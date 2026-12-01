package com.music.spotui.di

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** The level the local player normalises toward; null: off (see EqualizerPref). Read on the audio thread. */
object Loudness {
    /**
     * The three levels to choose from, in LUFS: Spotify's own (Loud, Normal, Quiet), so a library
     * sounds as it does there.
     */
    enum class Level(val lufs: Float) { LOUD(-11f), NORMAL(-14f), QUIET(-18f) }

    /**
     * How far a song is moved either way, in dB. Past it a measurement is likelier to be of an odd
     * recording (a test tone, a field recording) than of music in need of leveling, and pushing it
     * there would mangle it.
     */
    const val GAIN_LIMIT_DB = 12f

    @Volatile var level: Level? = null

    /** The gain in dB taking a song measured at [lufs] to [level]; 0 (unity, the song as it came) when either is unknown. */
    fun gainDb(lufs: Float?, level: Level?): Float {
        if (lufs == null || level == null || lufs.isNaN()) return 0f
        return (level.lufs - lufs).coerceIn(-GAIN_LIMIT_DB, GAIN_LIMIT_DB)
    }
}

/**
 * Loudness normalization for the local player (extensions' streams, downloads and the phone's
 * files: the songs whose sound the app decodes), first in ExoPlayer's chain so the equalizer's
 * curve acts on the leveled signal. Each player has its own, told which song it plays by [follow].
 *
 * A song's gain is its measured loudness against the level set in the settings, within
 * [Loudness.GAIN_LIMIT_DB] (see [Loudness.gainDb]). A song without an analysis yet plays as it
 * came: the gain appears when the measurement arrives, gliding over a few milliseconds rather than
 * stepping. Each item starts with a straight 50 ms ramp from unity, so the first frames of a loud
 * or quiet song do not click. A boost that would push a peak past full scale is caught by a limiter
 * at -0.1 dBFS, the ceiling the equalizer and the spatial stage use. Off, or with nothing to
 * change, it copies its input as it came. 16-bit and float PCM; anything else passes untouched
 * (the processor is then inactive).
 */
@UnstableApi
class LoudnessProcessor : BaseAudioProcessor() {
    /** Integrated loudness of the song this player has (LUFS), null while none was measured. */
    @Volatile private var songLufs: Float? = null

    private var channels = 0
    private var float = false
    private var rampFrames = 0
    private var rampLeft = 0
    private var rampStep = 0f
    private var gain = 1f
    private var limiterGain = 1f
    private var release = 0f
    private var frame = FloatArray(0)

    /** The song this player is to level: its measured loudness, or null for one not analysed yet. */
    fun follow(lufs: Float?) {
        songLufs = lufs?.takeUnless { it.isNaN() }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if ((enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) || inputAudioFormat.channelCount < 1 || inputAudioFormat.sampleRate <= 0)
            return AudioProcessor.AudioFormat.NOT_SET
        channels = inputAudioFormat.channelCount
        float = enc == C.ENCODING_PCM_FLOAT
        rampFrames = inputAudioFormat.sampleRate * RAMP_MS / 1000
        // Back up in about 200 ms once a peak has passed.
        release = 1f - exp(-1f / (0.2f * inputAudioFormat.sampleRate))
        frame = FloatArray(channels)
        return inputAudioFormat
    }

    override fun onFlush() {
        // A new item starts at unity and ramps to its gain: no click, and heard within 50 ms.
        gain = 1f; limiterGain = 1f
        val target = 10f.pow(Loudness.gainDb(songLufs, Loudness.level) / 20f)
        rampLeft = rampFrames
        rampStep = if (rampFrames > 0) (target - 1f) / rampFrames else 0f
    }

    override fun onReset() {
        channels = 0; rampFrames = 0; rampLeft = 0; frame = FloatArray(0)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val target = 10f.pow(Loudness.gainDb(songLufs, Loudness.level) / 20f)
        if (abs(target - 1f) < SETTLED && abs(gain - 1f) < SETTLED && limiterGain > 1f - SETTLED) {
            // Nothing to change: the exact copy, nothing computed.
            gain = 1f; limiterGain = 1f; rampLeft = 0
            val out = replaceOutputBuffer(inputBuffer.remaining())
            out.put(inputBuffer)
            out.flip()
            return
        }
        val bytes = if (float) 4 else 2
        val frames = inputBuffer.remaining() / (bytes * channels)
        if (frames == 0) return
        val out = replaceOutputBuffer(frames * bytes * channels)
        inputBuffer.order(ByteOrder.nativeOrder())
        var left = frames
        while (left > 0) {
            val block = min(left, GLIDE_FRAMES)
            // A gain that changed mid-song (a measurement arriving, another level) glides as the
            // other stages' changes do; the item's own gain ramps below it, frame by frame.
            if (rampLeft == 0) {
                gain += (target - gain) * GLIDE_RATE
                if (abs(target - gain) < SETTLED) gain = target
            }
            repeat(block) {
                var peak = 0f
                for (c in 0 until channels) {
                    val s = (if (float) inputBuffer.float else inputBuffer.short * (1f / 32768f)) * gain
                    frame[c] = s
                    if (abs(s) > peak) peak = abs(s)
                }
                // The limiter: down at once to what keeps this frame under the ceiling, back up slowly.
                if (peak * limiterGain > CEILING) limiterGain = CEILING / peak else limiterGain += (1f - limiterGain) * release
                for (c in 0 until channels) {
                    val s = frame[c] * limiterGain
                    if (float) out.putFloat(s) else out.putShort((s * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
                }
                if (rampLeft > 0) { gain += rampStep; rampLeft-- }
            }
            left -= block
        }
        out.flip()
    }

    private companion object {
        /** Frames between two steps of a glide (about 1.5 ms at 44.1 kHz). */
        const val GLIDE_FRAMES = 64
        /** The part of what is left of a change made at each step (about 18 ms to get there). */
        const val GLIDE_RATE = 0.08f
        /** The ramp an item starts with: long enough not to be heard as a step, short enough to miss nothing. */
        const val RAMP_MS = 50
        const val SETTLED = 0.001f
        /** -0.1 dBFS. */
        const val CEILING = 0.9886f
    }
}
