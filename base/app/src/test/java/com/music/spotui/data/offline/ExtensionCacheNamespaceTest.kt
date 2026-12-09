package com.music.spotui.data.offline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ExtensionCacheNamespaceTest {
    @Test fun responsesForSameTrackCannotAddressTheOtherProvidersSpans() {
        val untrustedOldFormat = ExtensionCacheNamespace.key("same-track", "mock-answer-1")
        val verifiedNewFormat = ExtensionCacheNamespace.key("same-track", "mock-answer-2")
        val cache = mutableMapOf(untrustedOldFormat to byteArrayOf(1, 2, 3))
        org.junit.Assert.assertNull(cache[verifiedNewFormat])
        assertEquals(verifiedNewFormat, ExtensionCacheNamespace.key("same-track", "mock-answer-2"))
    }

    @Test fun idAndRepresentationCannotAliasAnotherPair() {
        assertNotEquals(ExtensionCacheNamespace.key("a:b", "c"), ExtensionCacheNamespace.key("a", "b:c"))
    }
}
