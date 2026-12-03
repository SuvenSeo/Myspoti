/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import java.io.InputStream
import java.net.URLDecoder

/** The request line and headers of one party request, before its body is read. */
internal data class PartyHead(
    val method: String,
    val path: String,
    val query: Map<String, String>,
    val headers: Map<String, String>,
    val contentLength: Int,
    val chunked: Boolean,
)

internal sealed interface PartyParsed {
    data class Ok(val head: PartyHead) : PartyParsed
    data class Bad(val status: Int, val reason: String) : PartyParsed
}

/**
 * The party server's own HTTP/1.1 reader. Guests are phones on the same network, so this
 * understands the little browsers send: a request line, headers, and a small url-encoded body
 * (or one sent in chunks). Every limit is a hard cap, so no request can make the server hold
 * memory or a worker: [MAX_HEAD] bytes of head, [MAX_HEADERS] headers, [MAX_BODY] bytes of body.
 */
internal object PartyHttp {
    const val MAX_HEAD = 8 * 1024
    const val MAX_HEADERS = 40
    const val MAX_LINE = 2 * 1024
    const val MAX_BODY = 8 * 1024
    private const val MAX_TARGET = 1024

    private val METHODS = setOf("GET", "HEAD", "POST")

    /** The head as text (its blank line already cut off), or what to answer instead. */
    fun parseHead(text: String): PartyParsed {
        if (text.length > MAX_HEAD) return PartyParsed.Bad(431, "Request Header Fields Too Large")
        if (text.isEmpty() || text.any { it == '\u0000' }) return PartyParsed.Bad(400, "Bad Request")
        val lines = text.split("\r\n")
        val request = lines.first().split(' ')
        if (request.size != 3) return PartyParsed.Bad(400, "Bad Request")
        val method = request[0]
        if (method !in METHODS) return PartyParsed.Bad(405, "Method Not Allowed")
        val target = request[1]
        if (target.length > MAX_TARGET || !target.startsWith('/') || target.any { it < ' ' || it == '\u007f' })
            return PartyParsed.Bad(400, "Bad Request")
        if (request[2] != "HTTP/1.1" && request[2] != "HTTP/1.0") return PartyParsed.Bad(505, "HTTP Version Not Supported")

        val headers = LinkedHashMap<String, String>()
        for (line in lines.drop(1)) {
            if (line.isEmpty()) continue
            if (line.length > MAX_LINE) return PartyParsed.Bad(431, "Request Header Fields Too Large")
            val colon = line.indexOf(':')
            if (colon <= 0) return PartyParsed.Bad(400, "Bad Request")
            val name = line.substring(0, colon).trim().lowercase()
            if (name.isEmpty() || name.any { it <= ' ' || it in "()<>@,;:\\\"/[]?={}" || it == '\u007f' })
                return PartyParsed.Bad(400, "Bad Request")
            val value = line.substring(colon + 1).trim()
            if (value.any { it == '\r' || it == '\n' || it == '\u0000' }) return PartyParsed.Bad(400, "Bad Request")
            headers.putIfAbsent(name, value)
            if (headers.size > MAX_HEADERS) return PartyParsed.Bad(431, "Request Header Fields Too Large")
        }

        val transfer = headers["transfer-encoding"]
        val declared = headers["content-length"]
        // Both at once is ambiguous, and some proxies disagree about it: refused, as RFC 9112 says.
        if (transfer != null && declared != null) return PartyParsed.Bad(400, "Bad Request")
        if (transfer != null && !transfer.equals("chunked", ignoreCase = true))
            return PartyParsed.Bad(415, "Unsupported Media Type")
        val length = if (declared == null) 0 else declared.toIntOrNull() ?: return PartyParsed.Bad(400, "Bad Request")
        if (length < 0) return PartyParsed.Bad(400, "Bad Request")
        if (length > MAX_BODY) return PartyParsed.Bad(413, "Payload Too Large")

        return PartyParsed.Ok(
            PartyHead(
                method = method,
                path = target.substringBefore('?').ifEmpty { "/" },
                query = parseForm(target.substringAfter('?', "")),
                headers = headers,
                contentLength = length,
                chunked = transfer != null,
            ),
        )
    }

    /** A chunked body decoded, or null when its framing is broken or it is bigger than [MAX_BODY]. */
    fun decodeChunked(text: String): String? {
        var at = 0
        val out = StringBuilder()
        while (true) {
            val eol = text.indexOf("\r\n", at)
            if (eol < 0 || eol - at > 16) return null
            val sizeText = text.substring(at, eol).substringBefore(';').trim()
            if (sizeText.isEmpty()) return null
            val size = sizeText.toIntOrNull(16) ?: return null
            if (size < 0) return null
            at = eol + 2
            if (size == 0) return out.toString()
            if (at + size > text.length) return null
            if (out.length + size > MAX_BODY) return null
            out.append(text, at, at + size)
            at += size
            if (at + 1 >= text.length || text[at] != '\r' || text[at + 1] != '\n') return null
            at += 2
        }
    }

    /** A url-encoded form (or query string) as a map; a name given twice keeps its first value. */
    fun parseForm(text: String): Map<String, String> {
        if (text.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (pair in text.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val name = decode(if (eq < 0) pair else pair.substring(0, eq))
            val value = if (eq < 0) "" else decode(pair.substring(eq + 1))
            if (name.isNotEmpty()) out.putIfAbsent(name, value)
        }
        return out
    }

    /** One cookie out of a `Cookie` header. */
    fun cookie(header: String?, name: String): String? =
        header?.split(';')?.map { it.trim() }?.firstOrNull { it.startsWith("$name=") }?.substringAfter('=')?.ifEmpty { null }

    private fun decode(s: String): String =
        runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)

    /**
     * The request head off [input], its blank line cut away: null when the peer went away or spent
     * more than [timeoutMs] sending it.
     */
    fun readHead(input: InputStream, timeoutMs: Long): String? {
        val buf = StringBuilder()
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        while (buf.length <= MAX_HEAD) {
            if (System.nanoTime() > deadline) return null
            val c = input.read()
            if (c < 0) return null
            buf.append(c.toChar())
            if (buf.endsWith("\r\n\r\n")) return buf.substring(0, buf.length - 4)
        }
        return null
    }

    /** Exactly [length] bytes of body, or null when the peer stopped before that. */
    fun readBody(input: InputStream, length: Int): String? {
        if (length == 0) return ""
        val bytes = ByteArray(length)
        var got = 0
        while (got < length) {
            val n = input.read(bytes, got, length - got)
            if (n < 0) return null
            got += n
        }
        return String(bytes, Charsets.UTF_8)
    }

    /** A chunked body read off the wire, up to a chunk past [MAX_BODY] (which fails it). */
    fun readChunked(input: InputStream): String? {
        val out = StringBuilder()
        while (true) {
            val line = StringBuilder()
            while (!line.endsWith("\r\n")) {
                val c = input.read()
                if (c < 0 || line.length > 16) return null
                line.append(c.toChar())
            }
            val size = line.substring(0, line.length - 2).substringBefore(';').trim().toIntOrNull(16) ?: return null
            if (size < 0) return null
            if (size == 0) return out.toString()
            if (out.length + size > MAX_BODY) return null
            val chunk = readBody(input, size) ?: return null
            out.append(chunk)
            if (input.read() != '\r'.code || input.read() != '\n'.code) return null
        }
    }
}
