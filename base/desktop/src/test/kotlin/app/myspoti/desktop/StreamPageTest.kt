package app.myspoti.desktop

import app.myspoti.extensions.AudioStream
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The extensions' player page in a real browser (opt-in: `MYSPOTI_BROWSER_TEST=<chrome>`): a
 * stream that needs a header plays through the relay and ends.
 */
class StreamPageTest {
    @Test
    fun playsAStreamThatNeedsAHeader() {
        val chrome = System.getenv("MYSPOTI_BROWSER_TEST")?.let(::File)?.takeIf { it.canExecute() }
        assumeTrue(chrome != null, "MYSPOTI_BROWSER_TEST not set")
        val wav = wav(seconds = 1.5)
        val source = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/song.wav") { x ->
                if (x.requestHeaders.getFirst("X-Key") != "secret") { x.sendResponseHeaders(403, -1); x.close(); return@createContext }
                x.responseHeaders.add("Content-Type", "audio/wav")
                x.sendResponseHeaders(200, wav.size.toLong()); x.responseBody.use { it.write(wav) }
            }
            start()
        }
        val profile = Files.createTempDirectory("stream-page").toFile()
        val browser = ProcessBuilder(chrome!!.path, "--headless=new", "--user-data-dir=${profile.path}", "--remote-debugging-port=0",
            "--autoplay-policy=no-user-gesture-required", "--no-first-run", "about:blank").redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        val events = CopyOnWriteArrayList<String>()
        val page = StreamPage { e: JsonObject -> events.add(e["type"]!!.jsonPrimitive.content) }
        try {
            val portFile = File(profile, "DevToolsActivePort")
            val deadline = System.currentTimeMillis() + 20_000
            while (!portFile.isFile && System.currentTimeMillis() < deadline) Thread.sleep(100)
            val port = portFile.readLines().first()
            OkHttpClient().newCall(Request.Builder().url("http://127.0.0.1:$port/json/new?${page.pageUrl}").put(RequestBody.EMPTY).build()).execute().close()
            while (!page.ready && System.currentTimeMillis() < deadline) Thread.sleep(50)
            assertTrue(page.ready, "the page never said it was ready")
            page.load(1, AudioStream(url = "http://127.0.0.1:${source.address.port}/song.wav", headers = mapOf("X-Key" to "secret"), mimeType = "audio/wav", durationMs = 1500))
            val end = System.currentTimeMillis() + 15_000
            while ("ended" !in events && "error" !in events && System.currentTimeMillis() < end) Thread.sleep(100)
            println("events: $events")
            assertTrue("playing" in events && "ended" in events, "events: $events")
        } finally {
            page.close(); source.stop(0); browser.destroy(); profile.deleteRecursively()
        }
    }

    /** [seconds] of a quiet 440 Hz tone, 16-bit mono WAV at 22.05 kHz. */
    private fun wav(seconds: Double): ByteArray {
        val rate = 22_050; val n = (rate * seconds).toInt()
        val data = ByteArray(n * 2)
        for (i in 0 until n) {
            val v = (Math.sin(2 * Math.PI * 440 * i / rate) * 2000).toInt()
            data[2 * i] = v.toByte(); data[2 * i + 1] = (v shr 8).toByte()
        }
        val out = ByteArrayOutputStream()
        fun int(v: Int) { for (k in 0..3) out.write(v shr (8 * k) and 0xff) }
        fun short(v: Int) { out.write(v and 0xff); out.write(v shr 8 and 0xff) }
        out.write("RIFF".toByteArray()); int(36 + data.size); out.write("WAVEfmt ".toByteArray())
        int(16); short(1); short(1); int(rate); int(rate * 2); short(2); short(16)
        out.write("data".toByteArray()); int(data.size); out.write(data)
        return out.toByteArray()
    }
}
