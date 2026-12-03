package com.music.spotui.audio.capture

import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** What the visualiser and the haptics draw: the newest frame and, once it is known, the tempo. */
class PulseSnapshot(
    val level: Float,
    val bands: FloatArray,
    val flux: Float,
    val tempo: Tempo?,
    val atMillis: Long,
) {
    companion object {
        val SILENT = PulseSnapshot(0f, FloatArray(PulseAnalyzer.BANDS), 0f, null, 0L)
    }
}

/** The newest pulse, for every screen that draws Show mode: silent until a capture runs. */
object CapturePulse {
    val latest = MutableStateFlow(PulseSnapshot.SILENT)
}

/**
 * The pulse of the captured sound: one dedicated thread (audio priority) that reads the newest
 * window from the [AudioRing] every hop, runs [PulseAnalyzer] on it and publishes a [PulseSnapshot]
 * the UI draws from. Publishing is throttled and conflated — a busy UI simply misses intermediate
 * frames and always draws the newest — so the visualiser stays at or under 60 fps and the audio
 * thread never waits on Compose.
 *
 * Tempo is tracked on the same thread but off the hot path: every couple of seconds the last
 * [TEMPO_SECONDS] of sound are handed to a single worker that runs AutoMix's analysis (see
 * [TempoTracker]). Its result replaces the snapshot's tempo when it lands.
 *
 * Low-rate mode analyses every 40 ms and publishes at most 12 times a second: the same picture
 * with a quarter of the FFTs, for battery. Full mode is ~100 FFTs a second of 2048 points.
 */
class PulseEngine(private val sink: MutableStateFlow<PulseSnapshot> = CapturePulse.latest) {

    val pulses: StateFlow<PulseSnapshot> = sink.asStateFlow()

    private var thread: Thread? = null
    private val running = AtomicBoolean(false)
    private var ring: AudioRing? = null
    private var analyzer = PulseAnalyzer()
    private var lowRate = false
    private val loopFrames = java.util.concurrent.atomic.AtomicLong()

    private val tempoWorker = Executors.newSingleThreadExecutor { r -> Thread(r, "myspoti-tempo").apply { isDaemon = true } }
    private val tempoBusy = AtomicBoolean(false)

    @Volatile private var tempo: Tempo? = null
    @Volatile private var stopping = false

    fun start(ring: AudioRing, lowRate: Boolean) {
        stop()
        this.ring = ring
        this.lowRate = lowRate
        analyzer = PulseAnalyzer(hop = if (lowRate) HOP_LOW else PulseAnalyzer.HOP)
        loopFrames.set(0)
        tempo = null
        stopping = false
        running.set(true)
        thread = Thread(::loop, "myspoti-pulse").apply {
            priority = Thread.NORM_PRIORITY + 1
            start()
        }
    }

    fun stop() {
        stopping = true
        running.set(false)
        thread?.interrupt()
        thread = null
        ring = null
        tempo = null
        sink.value = PulseSnapshot.SILENT
    }

    private fun loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val hop = if (lowRate) HOP_LOW else PulseAnalyzer.HOP
        val publishEveryMs = if (lowRate) LOW_PUBLISH_MS else FULL_PUBLISH_MS
        val window = FloatArray(PulseAnalyzer.FFT_SIZE)
        val tempoBuffer = FloatArray((TEMPO_SECONDS * PulseAnalyzer.SAMPLE_RATE).toInt())

        var seen = 0L
        var lastPublish = 0L
        var lastTempo = SystemClock.elapsedRealtime()
        while (running.get()) {
            val ring = ring ?: break
            try {
                val written = ring.counters().written
                if (written - seen < hop) {
                    Thread.sleep(2)
                    continue
                }
                seen = written
                if (ring.readLatestMono(window) < PulseAnalyzer.FFT_SIZE) {
                    Thread.sleep(2)
                    continue
                }
                val frame = analyzer.analyse(window)
                loopFrames.incrementAndGet()
                val now = SystemClock.elapsedRealtime()
                if (now - lastPublish >= publishEveryMs) {
                    lastPublish = now
                    sink.value = PulseSnapshot(frame.level, frame.bands, frame.flux, tempo, now)
                }
                if (now - lastTempo >= (if (lowRate) TEMPO_EVERY_LOW_MS else TEMPO_EVERY_MS) && ring.readLatestMono(tempoBuffer) == tempoBuffer.size) {
                    lastTempo = now
                    submitTempo(tempoBuffer)
                }
            } catch (_: InterruptedException) {
                break
            } catch (_: Throwable) {
                // A malformed read must not kill the pulse: the next poll tries again.
                Thread.sleep(5)
            }
        }
    }

    private fun submitTempo(buffer: FloatArray) {
        if (!tempoBusy.compareAndSet(false, true)) return
        val copy = buffer.copyOf()
        tempoWorker.execute {
            try {
                val found = TempoTracker.analyse(copy)
                if (found != null && !stopping) {
                    tempo = found
                    // Republish so a tempo that lands between frames is drawn at once.
                    val last = sink.value
                    sink.value = PulseSnapshot(last.level, last.bands, last.flux, found, SystemClock.elapsedRealtime())
                }
            } catch (_: Throwable) {
                // No tempo this round (too quiet, or the analyser had nothing to fit).
            } finally {
                tempoBusy.set(false)
            }
        }
    }

    /** Frames analysed since the last start, for the self-test report. */
    fun frames(): Long = loopFrames.get()

    /** Shuts the tempo worker down with the capture it belongs to. */
    fun close() {
        stop()
        tempoWorker.shutdownNow()
    }

    companion object {
        /** 40 ms hop in low-rate mode: 25 FFTs a second instead of 100. */
        const val HOP_LOW = 1764
        const val FULL_PUBLISH_MS = 16L
        const val LOW_PUBLISH_MS = 80L
        const val TEMPO_SECONDS = 8.0
        const val TEMPO_EVERY_MS = 1_500L
        const val TEMPO_EVERY_LOW_MS = 4_000L
    }
}
