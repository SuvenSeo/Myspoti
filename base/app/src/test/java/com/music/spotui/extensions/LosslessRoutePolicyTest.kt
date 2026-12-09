package com.music.spotui.extensions

import app.myspoti.extensions.AudioStream
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LosslessRoutePolicyTest {
    private fun stream(codec: String? = null, mime: String? = null, label: String? = null) =
        AudioStream("https://example.invalid/audio", emptyMap(), mime, null, codec = codec, source = label)

    @Test fun strictAcceptsStructuredFlacAndDoesNotMistakeLabelsForCodec() {
        assertTrue(LosslessRoutePolicy.accept(true, stream(codec = "FLAC", mime = "audio/mp4")))
        assertTrue(LosslessRoutePolicy.accept(true, stream(mime = "audio/x-flac; charset=utf-8")))
        assertFalse(LosslessRoutePolicy.accept(true, stream(mime = "audio/aac", label = "FLAC")))
        assertFalse(LosslessRoutePolicy.accept(true, stream(label = "FLAC")))
        assertFalse(LosslessRoutePolicy.accept(true, stream(codec = "aac", mime = "audio/flac")))
    }

    @Test fun preferenceOffKeepsPriorSourceBehavior() {
        assertTrue(LosslessRoutePolicy.accept(false, stream(codec = "aac")))
        assertTrue(LosslessRoutePolicy.accept(false, stream()))
    }
}
