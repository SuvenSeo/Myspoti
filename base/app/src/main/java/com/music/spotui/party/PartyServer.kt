/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import app.myspoti.host.android.Logbook
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * The guests' server: a small HTTP/1.1 listener for the party page, on [PartyHttp] and no other
 * library. It is reachable only while the party screen is open ([PartyHost.start] / [stop]), it
 * answers only the routes below (no file is ever read off the disk by a path), and only a peer
 * on the private network is served at all.
 */
internal class PartyServer(private val host: PartyHost, private val session: PartySession) {
    private var socket: ServerSocket? = null
    private var accept: Thread? = null
    private val pool = Executors.newFixedThreadPool(4) { r -> Thread(r, "party-http").apply { isDaemon = true } }
    private val busy = AtomicInteger()
    private val open = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()
    private val headCutoffMs = 5_000L

    var port = 0
        private set

    private val maxBusy = 4

    @Synchronized
    fun listen(address: InetAddress, wantedPort: Int) {
        val bound = try {
            ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(address, wantedPort), 16) }
        } catch (e: IOException) {
            ServerSocket(0, 16, address)
        }
        socket = bound
        port = bound.localPort
        Logbook.log("party: listening on ${bound.inetAddress.hostAddress}:$port")
        accept = Thread({ acceptLoop(bound) }, "party-accept").apply { isDaemon = true; start() }
    }

    @Synchronized
    fun stop() {
        socket?.let { runCatching { it.close() } }
        socket = null
        accept?.interrupt()
        accept = null
        open.toList().forEach { runCatching { it.close() } }
        open.clear()
        pool.shutdownNow()
        Logbook.log("party: stopped")
    }

    private fun acceptLoop(s: ServerSocket) {
        while (!s.isClosed) {
            val client = try { s.accept() } catch (e: IOException) { break }
            if (busy.get() >= maxBusy) { runCatching { client.close() }; continue }
            busy.incrementAndGet()
            runCatching { pool.execute { try { serve(client) } finally { busy.decrementAndGet() } } }
                .onFailure { busy.decrementAndGet(); runCatching { client.close() } }
        }
    }

    private fun serve(client: Socket) {
        open += client
        try {
            client.use { c ->
                c.soTimeout = headCutoffMs.toInt()
                val peer = c.inetAddress
                val input = BufferedInputStream(c.getInputStream())
                val out = BufferedOutputStream(c.getOutputStream(), 16 * 1024)
                if (peer == null || !PartyNet.isPrivate(peer)) return refuse(out)
                val text = PartyHttp.readHead(input, headCutoffMs) ?: return refuse(out, 408, "Request Timeout")
                when (val parsed = PartyHttp.parseHead(text)) {
                    is PartyParsed.Bad -> refuse(out, parsed.status, parsed.reason)
                    is PartyParsed.Ok -> route(parsed.head, input, out, peer)
                }
            }
        } catch (e: IOException) {
            // A phone that closed its tab mid-request: nothing to answer.
        } catch (t: Throwable) {
            Logbook.log("party: request failed (${t.javaClass.simpleName})")
        } finally {
            open -= client
        }
    }

    private fun route(head: PartyHead, input: InputStream, out: OutputStream, peer: InetAddress) {
        val now = System.currentTimeMillis()
        val body = when {
            head.chunked -> PartyHttp.readChunked(input)
            head.method == "POST" -> PartyHttp.readBody(input, head.contentLength)
            else -> ""
        } ?: return refuse(out, 400, "Bad Request")

        if (head.method == "GET" && (head.path == "/" || head.path == "/index.html")) return page(out)
        if (head.method == "HEAD" && head.path == "/") return page(out, headOnly = true)
        if (head.method == "GET" && head.path == "/favicon.ico") return reply(out, 204, "No Content", "image/x-icon", ByteArray(0), headOnly = true)
        if (!head.path.startsWith("/api/")) return refuse(out, 404, "Not Found")

        if (head.method == "POST" && head.path == "/api/join") return join(head, body, peer, out, now)
        val guestId = PartyHttp.cookie(head.headers["cookie"], PartyHost.COOKIE)
        val guest = host.guest(guestId, now) ?: return json(out, 401, JSONObject().put("error", "not joined"))
        when {
            head.method == "GET" && head.path == "/api/state" ->
                if (host.stateAllowed(guest, now)) json(out, 200, JSONObject(host.stateJson(guest.id))) else slow(out, 2L)
            head.method == "GET" && head.path == "/api/search" -> search(guest, head.query["q"].orEmpty(), out, now)
            // What a guest changes is limited as a whole; reading back is not.
            head.method == "POST" && head.path == "/api/add" ->
                if (host.allowed(guest, now)) add(guest, PartyHttp.parseForm(body), out) else slow(out, now)
            head.method == "POST" && head.path == "/api/vote" ->
                if (host.voteAllowed(guest, now)) upvote(guest, PartyHttp.parseForm(body), out) else slow(out, now)
            head.method == "POST" && head.path == "/api/skip" ->
                if (host.allowed(guest, now)) outcome(out, host.voteSkip(guest)) else slow(out, now)
            head.method == "POST" && head.path == "/api/reorder" ->
                if (host.allowed(guest, now)) reorder(guest, PartyHttp.parseForm(body), out) else slow(out, now)
            else -> refuse(out, 404, "Not Found")
        }
    }

    private fun join(head: PartyHead, body: String, peer: InetAddress, out: OutputStream, now: Long) {
        val form = PartyHttp.parseForm(body)
        val guest = host.join(form["code"].orEmpty(), form["name"], peer.hostAddress ?: "?", now)
            ?: return json(out, 403, JSONObject().put("error", "That code is not this room's."))
        val cookie = "${PartyHost.COOKIE}=${guest.id}; Path=/; HttpOnly; SameSite=Lax; Max-Age=86400"
        json(out, 200, JSONObject().put("ok", true).put("name", guest.name).put("code", session.code), mapOf("Set-Cookie" to cookie))
    }

    private fun search(guest: PartyGuest, query: String, out: OutputStream, now: Long) {
        if (!host.searchAllowed(guest, now)) return json(out, 429, JSONObject().put("error", "slow down"))
        val songs = JSONArray()
        host.search(query).forEach {
            songs.put(JSONObject().put("uri", it.uri).put("title", it.title).put("artist", it.artist).put("cover", it.cover))
        }
        json(out, 200, JSONObject().put("songs", songs))
    }

    private fun add(guest: PartyGuest, form: Map<String, String>, out: OutputStream) {
        if (!form["uri"].isNullOrBlank() && form["uri"]!!.length > 200) return json(out, 400, JSONObject().put("error", "bad song"))
        val next = form["next"] == "1" || form["next"] == "true"
        outcome(out, host.add(guest, form["uri"].orEmpty(), next, System.currentTimeMillis()))
    }

    private fun upvote(guest: PartyGuest, form: Map<String, String>, out: OutputStream) {
        val uri = form["uri"].orEmpty()
        if (uri.isEmpty() || uri.length > 200) return json(out, 400, JSONObject().put("error", "bad song"))
        val on = when (form["on"]) {
            "1", "true" -> true
            "0", "false" -> false
            else -> null
        }
        outcome(out, host.upvote(guest, uri, on))
    }

    private fun reorder(guest: PartyGuest, form: Map<String, String>, out: OutputStream) {
        val uri = form["uri"].orEmpty()
        val index = form["index"]?.toIntOrNull()?.takeIf { it in 0..50 } ?: return json(out, 400, JSONObject().put("error", "bad position"))
        outcome(out, host.reorder(guest, uri, index))
    }

    /** A guest asking too often waits a moment: told how long, never disconnected. */
    private fun slow(out: OutputStream, seconds: Long) =
        json(out, 429, JSONObject().put("error", "slow down"), mapOf("Retry-After" to seconds.coerceAtLeast(1).toString()))

    private fun slow(out: OutputStream, guest: PartyGuest, now: Long = System.currentTimeMillis()) =
        slow(out, host.retryAfter(guest, now) / 1000)

    private fun outcome(out: OutputStream, result: PartyOutcome) = when (result) {
        is PartyOutcome.Done -> json(out, 200, JSONObject().put("ok", true).put("message", result.message))
        is PartyOutcome.Refused -> json(out, 409, JSONObject().put("ok", false).put("error", result.message))
    }

    private fun page(out: OutputStream, headOnly: Boolean = false) {
        val html = PartyPage.html(session.code).toByteArray(Charsets.UTF_8)
        reply(out, 200, "OK", "text/html; charset=utf-8", html, headOnly, mapOf(
            "Content-Security-Policy" to "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src https: data:; connect-src 'self'; form-action 'self'; base-uri 'none'",
            "Referrer-Policy" to "no-referrer",
            "Cache-Control" to "no-store",
        ))
    }

    private fun json(out: OutputStream, code: Int, body: JSONObject, headers: Map<String, String> = emptyMap()) =
        reply(out, code, reason(code), "application/json; charset=utf-8", body.toString().toByteArray(Charsets.UTF_8), headOnly = false,
            headers = headers + ("Cache-Control" to "no-store"))

    private fun refuse(out: OutputStream, code: Int = 403, text: String = "Forbidden") =
        reply(out, code, text, "text/plain; charset=utf-8", text.toByteArray(Charsets.UTF_8), headOnly = false,
            headers = mapOf("Cache-Control" to "no-store"))

    private fun reply(
        out: OutputStream,
        code: Int,
        reason: String,
        type: String,
        body: ByteArray,
        headOnly: Boolean,
        headers: Map<String, String> = emptyMap(),
    ) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n")
        sb.append("Content-Type: ").append(type).append("\r\n")
        sb.append("Content-Length: ").append(body.size).append("\r\n")
        sb.append("X-Content-Type-Options: nosniff\r\n")
        sb.append("Connection: close\r\n")
        headers.forEach { (k, v) -> sb.append(k).append(": ").append(v).append("\r\n") }
        sb.append("\r\n")
        out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
        if (!headOnly && body.isNotEmpty()) out.write(body)
        out.flush()
    }

    private fun reason(code: Int): String = when (code) {
        200 -> "OK"
        204 -> "No Content"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        405 -> "Method Not Allowed"
        409 -> "Conflict"
        413 -> "Payload Too Large"
        415 -> "Unsupported Media Type"
        429 -> "Too Many Requests"
        431 -> "Request Header Fields Too Large"
        505 -> "HTTP Version Not Supported"
        else -> "Error"
    }
}
