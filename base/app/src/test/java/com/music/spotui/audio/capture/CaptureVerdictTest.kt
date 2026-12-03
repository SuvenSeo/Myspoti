package com.music.spotui.audio.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureVerdictTest {

    private fun judge(
        permitted: Boolean = true,
        projection: Boolean = true,
        recording: Boolean = true,
        seconds: Double = 5.0,
        rmsDb: Double = -20.0,
    ) = CaptureJudge.judge(permitted, projection, recording, seconds, rmsDb)

    @Test
    fun `a refusal beats every number`() {
        assertEquals(CaptureStatus.REFUSED, judge(permitted = false, rmsDb = -3.0).status)
        assertEquals(CaptureStatus.REFUSED, judge(projection = false, rmsDb = -3.0).status)
    }

    @Test
    fun `no recorder is no audio`() {
        assertEquals(CaptureStatus.NO_AUDIO, judge(recording = false).status)
    }

    @Test
    fun `a run too short to judge is no audio`() {
        assertEquals(CaptureStatus.NO_AUDIO, judge(seconds = 0.4).status)
    }

    @Test
    fun `a buffer of nothing is silent, with the reason saying why`() {
        val v = judge(rmsDb = -80.0)
        assertEquals(CaptureStatus.SILENT, v.status)
        assertTrue(v.reason.contains("-80.0"))
        assertTrue(v.reason.contains("WebView"))
    }

    @Test
    fun `sound at a real level works`() {
        assertEquals(CaptureStatus.WORKS, judge(rmsDb = -18.0).status)
    }

    @Test
    fun `the silent threshold is exact`() {
        assertEquals(CaptureStatus.SILENT, judge(rmsDb = CaptureJudge.SILENT_DB - 0.1).status)
        assertEquals(CaptureStatus.WORKS, judge(rmsDb = CaptureJudge.SILENT_DB).status)
    }

    @Test
    fun `RMS of a digital silence is the floor`() {
        assertEquals(CaptureReport.FLOOR_DB, CaptureJudge.rmsDb(ShortArray(1024)), 0.0)
    }

    @Test
    fun `RMS of a full-scale square wave is about minus three dB`() {
        val pcm = ShortArray(1000) { if (it % 2 == 0) Short.MAX_VALUE else Short.MIN_VALUE }
        // 32767 / 32768 ≈ 1, so RMS ≈ 1: about −0.0003 dB.
        assertEquals(0.0, CaptureJudge.rmsDb(pcm), 0.05)
    }

    @Test
    fun `RMS of a quarter-scale signal is about minus twelve dB`() {
        val pcm = ShortArray(1000) { if (it % 2 == 0) 8192 else -8192 }
        assertEquals(-12.0, CaptureJudge.rmsDb(pcm), 0.1)
    }

    @Test
    fun `the peak is the largest sample in full scale`() {
        val pcm = shortArrayOf(0, 16384, -32768, 100)
        assertEquals(1.0f, CaptureJudge.peak(pcm), 0.0001f)
        assertEquals(0.5f, CaptureJudge.peak(pcm, count = 2), 0.0001f)
    }
}
