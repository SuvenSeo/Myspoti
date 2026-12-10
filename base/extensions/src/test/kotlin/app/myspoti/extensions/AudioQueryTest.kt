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
}
