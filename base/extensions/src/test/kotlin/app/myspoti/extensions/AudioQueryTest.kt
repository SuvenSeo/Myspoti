package app.myspoti.extensions

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AudioQueryTest {
    @Test fun againIsOnlyPresentForAnExplicitPlaybackRefresh() {
        val track = TrackInfo("fixture", "spotify:track:fixture", "Title", "Artist", listOf("Artist"), "Album", 1000)
        fun query(ahead: Boolean, again: Boolean) = ExtJson.parseToJsonElement(AudioQuery.toJson(track, ahead, again)).jsonObject
        assertFalse("again" in query(false, false))
        assertFalse("again" in query(true, true))
        assertEquals("true", query(false, true).getValue("again").jsonPrimitive.content)
    }
    @org.junit.Test fun patientBudgetFlagOnlyGoesWithForegroundFlac() {
        val track = TrackInfo("fixture", "spotify:track:fixture", "Title", "Artist", listOf("Artist"), "Album", 1000)
        fun query(ahead: Boolean, flac: Boolean) = ExtJson.parseToJsonElement(
            AudioQuery.toJson(track, ahead, requireFlac = flac, patientFlac = true)
        ) as kotlinx.serialization.json.JsonObject
        org.junit.Assert.assertEquals(kotlinx.serialization.json.JsonPrimitive(true), query(false, true)["requireFlac"])
        org.junit.Assert.assertEquals(kotlinx.serialization.json.JsonPrimitive(true), query(false, true)["patientFlac"])
        org.junit.Assert.assertNull(query(true, true)["patientFlac"])
        org.junit.Assert.assertNull(query(false, false)["patientFlac"])
    }
    @Test fun parallelIsOnlySentWhenExplicitlyEnabledForFirstForegroundFlacLookup() {
        val track = TrackInfo("test", "spotify:track:test", "Title", "Artist", listOf("Artist"), "Album", 1000)
        fun query(ahead: Boolean = false, again: Boolean = false, flac: Boolean = true, patient: Boolean = true, enabled: Boolean = true) =
            ExtJson.parseToJsonElement(AudioQuery.toJson(track, ahead, again, flac, patient, enabled)).jsonObject
        assertEquals("true", query().getValue("parallelFlac").jsonPrimitive.content)
        listOf(query(ahead = true), query(again = true), query(flac = false), query(patient = false), query(enabled = false))
            .forEach { assertFalse("parallelFlac" in it) }
    }
}
