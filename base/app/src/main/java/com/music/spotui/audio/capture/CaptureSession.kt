package com.music.spotui.audio.capture

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.DoubleAdder
import java.util.concurrent.atomic.AtomicLong

/**
 * One capture run: the app's own sound, decoded to PCM at 44.1 kHz stereo, into a one-second
 * [AudioRing] that [PulseEngine] reads.
 *
 * It captures *only this app*: [AudioPlaybackCaptureConfiguration] is given our UID and
 * [AudioAttributes.USAGE_MEDIA], so another app's music is never in the buffers (the system would
 * not deliver it whatever we asked for; asking for our UID is the extra guarantee).
 *
 * The run ends by itself, with a reason the screens show, when:
 * - the projection is revoked (the system's stop button, a permission change, the app going away),
 * - playback stops for good (see [watchPlayback]) — we never request audio focus ourselves, since
 *   that would take focus from the page we are capturing,
 * - the output route is lost, or
 * - the recorder fails.
 *
 * Every path releases the AudioRecord and stops the projection: a stopped session holds nothing.
 */
class CaptureSession(
    private val context: Context,
    val projection: MediaProjection,
    val lowRate: Boolean = false,
) {
    companion object {
        const val SAMPLE_RATE = PulseAnalyzer.SAMPLE_RATE
        /** One second: enough for the pulse's 2048-point window to always be complete. */
        const val RING_FRAMES = SAMPLE_RATE
        /** How long playback may stay stopped before the capture is stopped with it. */
        private const val SILENCE_GRACE_MS = 2_500L
    }

    val ring = AudioRing(RING_FRAMES, channels = 2)
    val pulse = PulseEngine()

    private val samples = AtomicLong()
    private val squares = DoubleAdder()
    private val peakSample = AtomicInteger()
    private val finished = AtomicBoolean()
    private val audio = context.getSystemService(AudioManager::class.java)

    @Volatile private var record: AudioRecord? = null
    @Volatile private var reader: Thread? = null
    @Volatile private var failure: String? = null
    private var callback: MediaProjection.Callback? = null

    private val main = Handler(Looper.getMainLooper())

    /** The recorder is running and reading. */
    val recording: Boolean get() = record?.recordingState == AudioRecord.RECORDSTATE_RECORDING

    /** Why the recorder could not start, when it could not. */
    val startFailure: String? get() = failure

    val capturedSeconds: Double get() = samples.get() / (SAMPLE_RATE.toDouble() * 2)
    val droppedSamples: Long get() = ring.counters().dropped
    val pulseFrames: Long get() = pulse.frames()

    fun rmsDb(): Double {
        val n = samples.get()
        if (n <= 0) return CaptureReport.FLOOR_DB
        val mean = squares.sum() / n / (32768.0 * 32768.0)
        return if (mean <= 0.0) CaptureReport.FLOOR_DB
        else (10 * Math.log10(mean)).coerceAtLeast(CaptureReport.FLOOR_DB)
    }

    fun peak(): Float = peakSample.get() / 32768f

    /** Builds the recorder and starts reading. False when the device refused the format or the permission. */
    fun start(): Boolean {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            failure = "RECORD_AUDIO permission missing"
            return false
        }
        val config = try {
            AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUid(Process.myUid())
                .build()
        } catch (e: Throwable) {
            failure = "capture configuration refused: ${e.message}"
            return false
        }
        val forward = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
            .build()
        val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) {
            failure = "device reports no buffer size for 44.1 kHz stereo"
            return false
        }
        val built = try {
            AudioRecord.Builder()
                .setAudioPlaybackCaptureConfig(config)
                .setAudioFormat(forward)
                .setBufferSizeInBytes(minBuffer * 4)
                .build()
        } catch (e: Throwable) {
            failure = "AudioRecord refused: ${e.message}"
            return false
        }
        if (built.state != AudioRecord.STATE_INITIALIZED) {
            built.release()
            failure = "AudioRecord not initialised for playback capture"
            return false
        }
        record = built
        try {
            built.startRecording()
        } catch (e: Throwable) {
            built.release()
            record = null
            failure = "AudioRecord could not start: ${e.message}"
            return false
        }
        if (built.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            built.release()
            record = null
            failure = "AudioRecord stayed idle after start"
            return false
        }

        val cb = object : MediaProjection.Callback() {
            override fun onStop() {
                stop("Projection revoked by the system.", refused = true)
            }
        }
        callback = cb
        projection.registerCallback(cb, main)

        pulse.start(ring, lowRate)
        reader = Thread(::readLoop, "myspoti-capture").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
        watchPlayback()
        return true
    }

    private fun readLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val buffer = ShortArray(2048 * 2)
        try {
            while (!finished.get()) {
                val record = record ?: break
                val read = record.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                if (read <= 0) {
                    if (read == AudioRecord.ERROR_DEAD_OBJECT || read == AudioRecord.ERROR_INVALID_OPERATION) {
                        failure = "the recorder died (error $read)"
                        break
                    }
                    continue
                }
                ring.write(buffer, read)
                var sum = 0.0
                var peak = peakSample.get()
                for (i in 0 until read) {
                    val v = buffer[i].toInt()
                    sum += v.toDouble() * v
                    val a = if (v < 0) -v else v
                    if (a > peak) peak = a
                }
                squares.add(sum)
                samples.addAndGet(read.toLong())
                peakSample.set(peak)
            }
        } catch (_: Throwable) {
            // A read cut off by stop() is the normal way out.
        } finally {
            releaseRecord()
        }
    }

    /**
     * Stops the run when there is nothing left to capture: the page paused, the song ended, or the
     * app left the foreground for good. Checked on the main thread, twice a second, with a grace
     * period so a moment of silence between songs does not end Show mode.
     */
    private fun watchPlayback() {
        val check = object : Runnable {
            private var quietSince = 0L
            private var analysingPaused = false
            override fun run() {
                if (finished.get()) return
                // Nobody is looking and nothing wants to feel the beat: the analyser (an FFT every
                // ten milliseconds plus a tempo fit every second and a half) then has no reader at
                // all, so it stands down while the phone is in a pocket. The recorder keeps filling
                // the ring, so nothing of the sound is lost and the first frame back is live.
                val wanted = com.music.spotui.data.AppVisible.value ||
                    com.music.spotui.data.preferences.ShowModePref.haptics
                if (!wanted && !analysingPaused) {
                    pulse.stop()
                    analysingPaused = true
                } else if (wanted && analysingPaused) {
                    pulse.start(ring, lowRate)
                    analysingPaused = false
                }
                val playing = audio?.isMusicActive == true
                if (playing) quietSince = 0L
                else if (quietSince == 0L) quietSince = SystemClock.elapsedRealtime()
                else if (SystemClock.elapsedRealtime() - quietSince > SILENCE_GRACE_MS && samples.get() > 0) {
                    stop("Playback stopped.")
                    return
                }
                main.postDelayed(this, 500)
            }
        }
        main.postDelayed(check, 500)
    }

    /**
     * Ends the run once. [reason] is what the screens show; [refused] marks a stop the system
     * forced (revocation), which is reported as a refusal whatever the levels were.
     */
    fun stop(reason: String, refused: Boolean = false) {
        if (!finished.compareAndSet(false, true)) return
        main.removeCallbacksAndMessages(null)
        pulse.stop()
        record?.let { runCatching { it.stop() } }
        // The reader releases the recorder; when there is no reader (start failed) do it here.
        if (reader == null) releaseRecord()
        callback?.let { cb -> runCatching { projection.unregisterCallback(cb) } }
        callback = null
        runCatching { projection.stop() }
        val verdict = if (refused) CaptureVerdict(CaptureStatus.REFUSED, reason)
        else CaptureJudge.judge(
            permitted = true,
            projectionGranted = true,
            recording = samples.get() > 0,
            seconds = capturedSeconds,
            rmsDb = rmsDb(),
        )
        CaptureState.ended(verdict)
    }

    private fun releaseRecord() {
        record?.let { runCatching { it.release() } }
        record = null
    }

    fun close() {
        stop("Capture closed.")
        pulse.close()
    }
}
