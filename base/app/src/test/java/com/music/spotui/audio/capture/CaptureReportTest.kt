package com.music.spotui.audio.capture

import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureReportTest {

    private fun report(verdict: CaptureVerdict, tempo: Tempo? = null) = CaptureReport(
        verdict = verdict,
        seconds = 5.02,
        rmsDb = -22.4,
        peak = 0.6f,
        droppedSamples = 0,
        pulseFrames = 431,
        tempo = tempo,
        mode = "Full (2048-point FFT, ~10 ms hop, 60 fps)",
        environment = listOf("Android 15 (SDK 35)", "Device: Test Phone", "App: 3.0.0 (app.myspoti.dev)"),
    )

    @Test
    fun `the text names the run, the levels and the verdict`() {
        val text = report(CaptureVerdict(CaptureStatus.WORKS, "Capture works: 5.0 s captured at -22.4 dBFS RMS from our own UID.")).text()
        assertTrue(text.contains("capture self-test"))
        assertTrue(text.contains("Android 15 (SDK 35)"))
        assertTrue(text.contains("Device: Test Phone"))
        assertTrue(text.contains("44.1"))
        assertTrue(text.contains("5.02 s"))
        assertTrue(text.contains("-22.4 dBFS"))
        assertTrue(text.contains("peak 60 %"))
        assertTrue(text.contains("WORKS"))
    }

    @Test
    fun `an untrusted tempo is marked as untrusted in the copied text`() {
        val tempo = Tempo(120.0, 0.25, confidence = 0.3f, beats = 20, steadiness = 0.4, driftMs = 30.0)
        val text = report(CaptureVerdict(CaptureStatus.WORKS, "fine"), tempo).text()
        assertTrue(text.contains("120.0 BPM"))
        assertTrue(text.contains("confidence 0.30"))
        assertTrue(text.contains("not trusted"))
    }

    @Test
    fun `a trusted tempo is marked as such`() {
        val tempo = Tempo(128.0, 0.1, confidence = 0.9f, beats = 40, steadiness = 0.95, driftMs = 3.0)
        val text = report(CaptureVerdict(CaptureStatus.WORKS, "fine"), tempo).text()
        assertTrue(text.contains("trusted"))
        assertTrue(!text.contains("not trusted"))
    }

    @Test
    fun `no tempo prints no tempo line`() {
        val text = report(CaptureVerdict(CaptureStatus.SILENT, "Silent: nothing reached the capture.")).text()
        assertTrue(!text.contains("Tempo:"))
        assertTrue(text.contains("SILENT"))
    }
}
