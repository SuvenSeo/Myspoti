package com.music.spotui.data.settings

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A settings document carries what a preferences file holds and nothing that opens an account:
 * the values go out and come back in their own types, sets of strings as arrays, and a value the
 * document cannot carry is left out rather than guessed at.
 */
class SettingsBackupTest {

    @Test fun `values come back in their own types`() {
        assertEquals(true, SettingsBackup.decodeValue(SettingsBackup.encodeValue(true)))
        assertEquals(7, SettingsBackup.decodeValue(SettingsBackup.encodeValue(7)))
        assertEquals(7L, SettingsBackup.decodeValue(SettingsBackup.encodeValue(7L)))
        assertEquals(0.5f, SettingsBackup.decodeValue(SettingsBackup.encodeValue(0.5f)))
        assertEquals("dark", SettingsBackup.decodeValue(SettingsBackup.encodeValue("dark")))
    }

    @Test fun `a set of strings comes back as one`() {
        val set = setOf("liked", "downloaded")
        val back = SettingsBackup.decodeValue(SettingsBackup.encodeValue(set))
        assertEquals(set, back)
    }

    @Test fun `a set of anything else is left out, not turned into text`() {
        assertNull(SettingsBackup.encodeValue(setOf(1, 2)))
        assertNull(SettingsBackup.encodeValue(Any()))
        assertNull(SettingsBackup.encodeValue(null))
    }

    @Test fun `an array of strings decodes, and the values in it that are not strings are dropped`() {
        val array = JSONArray().put("a").put(2).put("b")
        assertEquals(setOf("a", "b"), SettingsBackup.decodeValue(array))
    }

    @Test fun `a double arrives as the float a preference takes`() {
        // JSON numbers pass through Double on the way back: a float preference must not become a String.
        assertEquals(1.5f, SettingsBackup.decodeValue(1.5))
    }
}
