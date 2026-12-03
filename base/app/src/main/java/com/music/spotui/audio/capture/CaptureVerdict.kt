package com.music.spotui.audio.capture

import kotlin.math.log10
import kotlin.math.sqrt

/** What a capture self-test came to. */
enum class CaptureStatus {
    /** Sound of our own app reached the ring at a real level. */
    WORKS,

    /** The chain ran and delivered buffers, but they were silence: the WebView's audio is not ours. */
    SILENT,

    /** Consent or permission was refused, so nothing was captured. */
    REFUSED,

    /** No buffers arrived: the recorder, the projection or the format failed. */
    NO_AUDIO,
}

/** A verdict and the sentence for it, both shown and copied by the self-test screen. */
data class CaptureVerdict(val status: CaptureStatus, val reason: String)

/**
 * The one place that decides what a capture run means, so the screen and its tests agree.
 * The order matters: a refusal is reported as a refusal even when the numbers are zero.
 */
object CaptureJudge {
    /** Under this RMS the buffers are a silent stream, not quiet music. */
    const val SILENT_DB = -55.0

    /** A run shorter than this cannot say anything: the chain may still be filling. */
    const val MIN_SECONDS = 1.0

    fun judge(
        permitted: Boolean,
        projectionGranted: Boolean,
        recording: Boolean,
        seconds: Double,
        rmsDb: Double,
    ): CaptureVerdict = when {
        !permitted -> CaptureVerdict(
            CaptureStatus.REFUSED,
            "Refused: the microphone permission (needed by Android to capture playback) is not granted.",
        )
        !projectionGranted -> CaptureVerdict(
            CaptureStatus.REFUSED,
            "Refused: screen-capture consent was declined or withdrawn.",
        )
        !recording -> CaptureVerdict(
            CaptureStatus.NO_AUDIO,
            "No audio: AudioRecord could not start for 44.1 kHz stereo (the device may refuse this format for playback capture).",
        )
        seconds < MIN_SECONDS -> CaptureVerdict(
            CaptureStatus.NO_AUDIO,
            "No audio: the capture ran for only %.2f s, too short to judge.".format(java.util.Locale.ROOT, seconds),
        )
        rmsDb < SILENT_DB -> CaptureVerdict(
            CaptureStatus.SILENT,
            ("Silent: %.1f s captured, but the level stayed at %.1f dBFS (under %.0f). Our own output did not reach the capture. " +
                "The Web Player's audio is played by the system WebView process, so it is not attributable to this app's UID.")
                .format(java.util.Locale.ROOT, seconds, rmsDb, SILENT_DB),
        )
        else -> CaptureVerdict(
            CaptureStatus.WORKS,
            "Capture works: %.1f s captured at %.1f dBFS RMS from our own UID.".format(java.util.Locale.ROOT, seconds, rmsDb),
        )
    }

    /** RMS of interleaved PCM16 in dBFS (a full-scale sine is about −3). */
    fun rmsDb(pcm: ShortArray, count: Int = pcm.size): Double {
        if (count <= 0) return CaptureReport.FLOOR_DB
        var sum = 0.0
        for (i in 0 until count) { val v = pcm[i] / 32768.0; sum += v * v }
        val rms = sqrt(sum / count)
        return if (rms <= 0.0) CaptureReport.FLOOR_DB else (20 * log10(rms)).coerceAtLeast(CaptureReport.FLOOR_DB)
    }

    /** Largest absolute sample, 0..1, for the peak line of the report. */
    fun peak(pcm: ShortArray, count: Int = pcm.size): Float {
        var p = 0
        for (i in 0 until count) { val v = kotlin.math.abs(pcm[i].toInt()); if (v > p) p = v }
        return p / 32768f
    }
}
