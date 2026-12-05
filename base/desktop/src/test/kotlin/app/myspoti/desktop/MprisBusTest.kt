package app.myspoti.desktop

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.TimeUnit

/** Against the real session bus, with the desktop's own tools: run with MYSPOTI_DBUS_TEST=1 on a Linux desktop. */
class MprisBusTest {
    private fun run(vararg cmd: String): String {
        val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        p.waitFor(10, TimeUnit.SECONDS)
        return p.inputStream.bufferedReader().readText().trim()
    }

    @Test fun `the desktop reads the song and sends the keys back`() {
        assumeTrue(System.getenv("MYSPOTI_DBUS_TEST") == "1")
        val calls = java.util.Collections.synchronizedList(mutableListOf<String>())
        val mpris = Mpris(object : Mpris.Controls {
            override fun playPause() { calls += "playPause" }
            override fun play() { calls += "play" }
            override fun pause() { calls += "pause" }
            override fun next() { calls += "next" }
            override fun previous() { calls += "previous" }
            override fun seekBy(deltaUs: Long) { calls += "seekBy $deltaUs" }
            override fun seekTo(positionUs: Long) { calls += "seekTo $positionUs" }
            override fun positionUs() = 42_000_000L
        })
        assertTrue(mpris.start())
        mpris.use {
            it.update(Mpris.Track("abc", "Song é", listOf("Band", "Other"), "Album", 200_000_000L, "https://i.example/c.jpg", "https://music.example/track/abc"), playing = true)
            Thread.sleep(300)
            val bus = arrayOf("busctl", "--user")
            val obj = arrayOf(Mpris.NAME, "/org/mpris/MediaPlayer2")
            assertEquals("s \"Playing\"", run(*bus, "get-property", *obj, "org.mpris.MediaPlayer2.Player", "PlaybackStatus"))
            assertEquals("x 42000000", run(*bus, "get-property", *obj, "org.mpris.MediaPlayer2.Player", "Position"))
            val meta = run(*bus, "get-property", *obj, "org.mpris.MediaPlayer2.Player", "Metadata")
            assertTrue(meta.contains("\"Song \\303\\251\"") && meta.contains("\"Band\" \"Other\"") && meta.contains("200000000"), meta)
            assertTrue(meta.contains("\"mpris:artUrl\" s \"https://i.example/c.jpg\"") && meta.contains("\"xesam:url\" s \"https://music.example/track/abc\""), meta)
            assertTrue(meta.contains("\"mpris:trackid\" o \"/app/myspoti/track/abc\""), meta)
            assertEquals("b true", run(*bus, "get-property", *obj, "org.mpris.MediaPlayer2.Player", "CanControl"))
            assertEquals("b true", run(*bus, "get-property", *obj, "org.mpris.MediaPlayer2.Player", "CanSeek"))
            assertEquals("s \"Myspoti\"", run(*bus, "get-property", *obj, "org.mpris.MediaPlayer2", "Identity"))
            run(*bus, "call", *obj, "org.mpris.MediaPlayer2.Player", "PlayPause")
            run(*bus, "call", *obj, "org.mpris.MediaPlayer2.Player", "Next")
            run(*bus, "call", *obj, "org.mpris.MediaPlayer2.Player", "Seek", "x", "5000000")
            run(*bus, "call", *obj, "org.mpris.MediaPlayer2.Player", "SetPosition", "ox", "/app/myspoti/track/other", "1000000")
            run(*bus, "call", *obj, "org.mpris.MediaPlayer2.Player", "SetPosition", "ox", "/app/myspoti/track/abc", "7000000")
            assertTrue(run(*bus, "introspect", *obj).contains("PlayPause"))
            assertEquals(listOf("playPause", "next", "seekBy 5000000", "seekTo 7000000"), calls.toList())
        }
    }
}
