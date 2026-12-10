package com.music.spotui.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnownSourceUpdateTest {
    private val source = KnownSources.single()

    @Test fun onlyTheOlderOfficialDownloadGetsAnUpdateOffer() {
        assertTrue(source.offersUpdate(source.id, source.legacyUrl, source.versionCode - 1))
        assertTrue(source.offersUpdate(source.id, source.url, source.versionCode - 1))
        assertFalse(source.offersUpdate(source.id, source.legacyUrl, source.versionCode))
        assertFalse(source.offersUpdate(source.id, source.legacyUrl, source.versionCode + 1))
        assertFalse(source.offersUpdate(source.id, "https://example.test/extension.zip", source.versionCode - 1))
        assertFalse(source.offersUpdate("other-flac", source.legacyUrl, source.versionCode - 1))
    }
}
