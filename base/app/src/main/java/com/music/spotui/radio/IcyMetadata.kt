package com.music.spotui.radio

import com.music.spotui.extensions.MediaHttp
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * The ICY metadata of a radio stream: the "StreamTitle" block Icecast and SHOUTcast write into the
 * stream itself (one length byte, then that many 16-byte blocks of it, after every `icy-metaint`
 * bytes of audio). It is the only part of the stream that says what the station is playing.
 *
 * Read over its own short connection through [MediaHttp], the client the audio itself comes from:
 * the audio path never sees this, so a stream that carries no metadata (most HLS), or carries it
 * malformed, plays exactly as it did. The connection is opened, the one block after the first
 * `icy-metaint` bytes of audio is read, and it is closed again: the rest of the station's audio is
 * not fetched twice.
 */
internal object IcyMetadata {

    /** What a stream says it plays; [artist] is blank when the stream gives a title only. */
    data class NowPlaying(val artist: String, val title: String)

    private const val KEY = "StreamTitle="
    private const val TIMEOUT_MS = 20_000

    /**
     * The song the stream at [url] plays now, or null when it carries no ICY metadata (no
     * `icy-metaint`: most HLS), says no title, or fails to answer. Blocking for about a second at a
     * radio bitrate (the metadata comes after a block of audio): call it off the main thread.
     */
    fun poll(url: String): NowPlaying? = runCatching { read(url) }.getOrNull()

    private fun read(url: String): NowPlaying? {
        // The app's own, as the audio's request has (a station that turns one away turns the other away too).
        val agent = System.getProperty("http.agent")?.takeIf { it.isNotBlank() }
        // Icy-MetaData is a fixed header: it has to follow a redirect to the stream's real address.
        MediaHttp.open(
            url, headers = agent?.let { mapOf("User-Agent" to it) } ?: emptyMap(),
            fixed = mapOf("Icy-MetaData" to "1"), timeoutMs = TIMEOUT_MS,
        ).use { opened ->
            val r = opened.response
            if (r.code !in 200..299) return null
            val metaint = r.header("icy-metaint")?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: return null
            val body = r.body.byteStream()
            discard(body, metaint)
            val size = body.read()
            if (size <= 0) return null
            val block = ByteArray(size * 16)
            var read = 0
            while (read < block.size) {
                val n = body.read(block, read, block.size - read)
                if (n < 0) return null
                read += n
            }
            return parse(block)
        }
    }

    /** Drops the [count] bytes of audio the metadata follows. */
    private fun discard(body: InputStream, count: Int) {
        val junk = ByteArray(8192)
        var left = count
        while (left > 0) {
            val n = body.read(junk, 0, minOf(left, junk.size))
            if (n < 0) throw IOException("the stream ended before its metadata")
            left -= n
        }
    }

    /** The title in one metadata block (`StreamTitle='Artist - Title';StreamUrl='…';`, NUL padded), or null. */
    private fun parse(block: ByteArray): NowPlaying? {
        val text = text(block)
        val key = text.indexOf(KEY)
        if (key < 0) return null
        val start = key + KEY.length
        if (start >= text.length) return null
        // The value is quoted, and the quotes inside a title are not escaped: the block's own
        // separator (';' right after the closing quote) is what ends it.
        val quote = text[start]
        if (quote != '\'' && quote != '"') return null
        val end = text.indexOf("$quote;", start + 1).takeIf { it > start } ?: return null
        return split(text.substring(start + 1, end).trim())
    }

    /** "Artist - Title" as the two parts the player shows; a stream that gives a title alone has a blank artist. */
    private fun split(song: String): NowPlaying? {
        if (song.isBlank()) return null
        val dash = song.indexOf(" - ")
        if (dash <= 0) return NowPlaying("", song)
        val artist = song.substring(0, dash).trim()
        val title = song.substring(dash + 3).trim()
        return if (title.isBlank()) NowPlaying("", song) else NowPlaying(artist, title)
    }

    /**
     * The block as text, its NUL padding dropped: UTF-8 when it decodes as such, else ISO-8859-1
     * (what the format says, and what a station sending "Mötley Crüe" without UTF-8 means).
     */
    private fun text(block: ByteArray): String {
        var end = block.size
        while (end > 0 && block[end - 1] == 0.toByte()) end--
        val bytes = block.copyOf(end)
        return runCatching {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        }.getOrElse { String(bytes, Charsets.ISO_8859_1) }
    }
}
