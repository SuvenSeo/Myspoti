package com.music.spotui.audio.capture

/**
 * One self-test run, as the Diagnostics screen shows and copies it: the verdict, the levels it
 * was built from and the parameters of the chain. Plain data so a test can put a run together and
 * read the text back, and so a tester can paste the whole thing into a bug report.
 */
data class CaptureReport(
    val verdict: CaptureVerdict,
    val seconds: Double,
    val rmsDb: Double,
    val peak: Float,
    val droppedSamples: Long,
    val pulseFrames: Long,
    val tempo: Tempo?,
    /** "Full (2048-point FFT, ~10 ms hop)" or "Low-rate (…)". */
    val mode: String,
    /** Build.VERSION.RELEASE, Build.MODEL, VERSION_NAME and the like, one per line. */
    val environment: List<String>,
) {
    fun text(): String = buildString {
        appendLine("Spotless Show mode — capture self-test")
        environment.forEach { appendLine(it) }
        appendLine("Mode: $mode")
        appendLine(
            "Capture: %.1f kHz, stereo, PCM 16-bit, our UID and USAGE_MEDIA only".format(
                java.util.Locale.ROOT, PulseAnalyzer.SAMPLE_RATE / 1000.0,
            ),
        )
        appendLine("Ran: %.2f s · RMS %.1f dBFS · peak %.0f %%".format(java.util.Locale.ROOT, seconds, rmsDb, peak * 100))
        appendLine("Dropped: $droppedSamples samples · pulse frames: $pulseFrames")
        tempo?.let {
            appendLine(
                "Tempo: %.1f BPM, phase %.3f s, confidence %.2f (%s)".format(
                    java.util.Locale.ROOT, it.bpm, it.phaseSec, it.confidence, if (it.trusted) "trusted" else "not trusted",
                ),
            )
        }
        appendLine("Result: ${verdict.status}")
        appendLine(verdict.reason)
    }

    companion object {
        /** The floor both the RMS and the level read at: nothing audible is below this. */
        const val FLOOR_DB = -120.0
    }
}
