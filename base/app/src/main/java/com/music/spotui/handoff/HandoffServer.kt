/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.handoff

import app.myspoti.host.android.Logbook
import com.music.spotui.party.PartyHttp
import com.music.spotui.party.PartyNet
import com.music.spotui.party.PartyParsed
import app.myspoti.handoff.HandoffAction
import app.myspoti.handoff.HandoffAnswer
import app.myspoti.handoff.HandoffControlRequest
import app.myspoti.handoff.HandoffControlResponse
import app.myspoti.handoff.HandoffError
import app.myspoti.handoff.HandoffJson
import app.myspoti.handoff.HandoffPairRequest
import app.myspoti.handoff.HandoffPairResponse
import app.myspoti.handoff.HandoffProtocol
import app.myspoti.handoff.HandoffQueueItem
import app.myspoti.handoff.HandoffResumePoint
import app.myspoti.handoff.HandoffSession
import app.myspoti.handoff.HandoffTakeoverRequest
import app.myspoti.handoff.HandoffTakeoverResponse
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
 * The handoff listener: a small HTTP/1.1 server on the party's own [PartyHttp] reader, reachable
 * only from the private network and only while the feature is on. It answers discovery ([info]),
 * pairing, one take-over, and pause/play/seek/queue of the handoff — nothing else.
 */
internal class HandoffServer(
    private val session: HandoffSession,
    private val publishNow: () -> HandoffResumePoint,
    private val onPaired: () -> Unit,
    private val onTakenOver: () -> Unit,
    private val onControl: (HandoffAction, Long?, List<HandoffQueueItem>) -> Unit,
) {
    private var socket: ServerSocket? = null
    private var accept: Thread? = null
    private val pool = Executors.newFixedThreadPool(3) { r -> Thread(r, "handoff-http").apply { isDaemon = true } }
    private val busy = AtomicInteger()
    private val open = java.util.concurrent.ConcurrentHashMap.newKeySet<Socket>()
    private val headCutoffMs = 5_000L

    var port = 0
        private set

    @Synchronized
    fun listen(address: InetAddress, wantedPort: Int) {
        val bound = try {
            ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(address, wantedPort), 16) }
        } catch (e: IOException) {
            ServerSocket(0, 16, address)
        }
        socket = bound
        port = bound.localPort
        Logbook.log("handoff: listening on ${bound.inetAddress.hostAddress}:$port")
        accept = Thread({ acceptLoop(bound) }, "handoff-accept").apply { isDaemon = true; start() }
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
        Logbook.log("handoff: stopped")
    }

    private fun acceptLoop(s: ServerSocket) {
        while (!s.isClosed) {
            val client = try { s.accept() } catch (e: IOException) { break }
            if (busy.get() >= 3) { runCatching { client.close() }; continue }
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
                val out = BufferedOutputStream(c.getOutputStream(), 8 * 1024)
                // Same rule as the party: nothing off the private network reaches the listener.
                if (peer == null || !PartyNet.isPrivate(peer)) return reply(out, 403, "Forbidden", "text/plain; charset=utf-8", "Forbidden")
                val text = PartyHttp.readHead(input, headCutoffMs) ?: return reply(out, 408, "Request Timeout", "text/plain; charset=utf-8", "Timeout")
                when (val parsed = PartyHttp.parseHead(text)) {
                    is PartyParsed.Bad -> reply(out, parsed.status, parsed.reason, "text/plain; charset=utf-8", parsed.reason)
                    is PartyParsed.Ok -> route(parsed, input, out)
                }
            }
        } catch (e: IOException) {
            // A phone that closed early: nothing to answer.
        } catch (t: Throwable) {
            Logbook.log("handoff: request failed (${t.javaClass.simpleName})")
        } finally {
            open -= client
        }
    }

    private fun route(parsed: PartyParsed.Ok, input: InputStream, out: OutputStream) {
        val head = parsed.head
        val body = when {
            head.chunked -> PartyHttp.readChunked(input)
            head.method == "POST" -> PartyHttp.readBody(input, head.contentLength)
            else -> ""
        } ?: return reply(out, 400, "Bad Request", "text/plain; charset=utf-8", "Bad Request")

        when {
            head.method == "GET" && head.path == HandoffProtocol.PATH_INFO ->
                reply(out, 200, "OK", JSON, HandoffJson.encode(session.info()))

            head.method == "GET" && head.path == HandoffProtocol.PATH_STATE -> {
                val token = head.query["token"].orEmpty()
                if (!session.hasPairingToken(token)) return reply(out, 401, "Unauthorized", JSON, "{\"error\":\"not paired\"}")
                val point = session.snapshot() ?: return reply(out, 204, "No Content", JSON, "")
                reply(out, 200, "OK", JSON, HandoffJson.encode(point))
            }

            head.method == "POST" && head.path == HandoffProtocol.PATH_PAIR -> {
                val request = HandoffJson.decode<HandoffPairRequest>(body)
                    ?: return reply(out, 400, "Bad Request", JSON, HandoffJson.encode(HandoffPairResponse(error = "bad_request")))
                when (val answer = session.pair(request.code, request.deviceId, request.deviceName)) {
                    is HandoffAnswer.Ok -> {
                        Logbook.log("handoff: paired ${request.deviceName.ifBlank { "a device" }}")
                        runCatching { onPaired() }
                        reply(out, 200, "OK", JSON, HandoffJson.encode(answer.value))
                    }
                    is HandoffAnswer.Refused ->
                        reply(out, refuseStatus(answer.error), "Refused", JSON, HandoffJson.encode(HandoffPairResponse(error = errorName(answer.error))))
                }
            }

            head.method == "POST" && head.path == HandoffProtocol.PATH_TAKEOVER -> {
                val request = HandoffJson.decode<HandoffTakeoverRequest>(body)
                    ?: return reply(out, 400, "Bad Request", JSON, HandoffJson.encode(HandoffTakeoverResponse(error = "bad_request")))
                // Publish the live point first, so the new owner resumes where the song is now.
                runCatching { session.publish(publishNow()) }
                when (val answer = session.takeover(request.token)) {
                    is HandoffAnswer.Ok -> {
                        runCatching { onTakenOver() }
                        Logbook.log("handoff: taken over by ${session.ownerDeviceName}")
                        reply(out, 200, "OK", JSON, HandoffJson.encode(answer.value))
                    }
                    is HandoffAnswer.Refused ->
                        reply(out, refuseStatus(answer.error), "Refused", JSON, HandoffJson.encode(HandoffTakeoverResponse(error = errorName(answer.error))))
                }
            }

            head.method == "POST" && head.path == HandoffProtocol.PATH_CONTROL -> {
                val request = HandoffJson.decode<HandoffControlRequest>(body)
                    ?: return reply(out, 400, "Bad Request", JSON, HandoffJson.encode(HandoffControlResponse(error = "bad_request")))
                when (val answer = session.control(request.ownerToken, request.action, request.positionMs, request.queue)) {
                    is HandoffAnswer.Ok -> {
                        runCatching { onControl(request.action, request.positionMs, request.queue) }
                        reply(out, 200, "OK", JSON, HandoffJson.encode(HandoffControlResponse(ok = true)))
                    }
                    is HandoffAnswer.Refused ->
                        reply(out, refuseStatus(answer.error), "Refused", JSON, HandoffJson.encode(HandoffControlResponse(error = errorName(answer.error))))
                }
            }

            else -> reply(out, 404, "Not Found", "text/plain; charset=utf-8", "Not Found")
        }
    }

    private fun refuseStatus(error: HandoffError): Int = when (error) {
        HandoffError.Disabled -> 403
        HandoffError.WrongCode, HandoffError.TokenUnknown, HandoffError.NotOwner -> 403
        HandoffError.TokenExpired -> 401
        HandoffError.NoTrack, HandoffError.BadRequest -> 409
    }

    private fun errorName(error: HandoffError): String = when (error) {
        HandoffError.Disabled -> "disabled"
        HandoffError.WrongCode -> "wrong_code"
        HandoffError.TokenExpired -> "token_expired"
        HandoffError.TokenUnknown -> "token_unknown"
        HandoffError.NotOwner -> "not_owner"
        HandoffError.NoTrack -> "no_track"
        HandoffError.BadRequest -> "bad_request"
    }

    private fun reply(out: OutputStream, code: Int, reason: String, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = StringBuilder()
            .append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n")
            .append("Content-Type: ").append(type).append("\r\n")
            .append("Content-Length: ").append(bytes.size).append("\r\n")
            .append("X-Content-Type-Options: nosniff\r\n")
            .append("Cache-Control: no-store\r\n")
            .append("Connection: close\r\n\r\n")
        out.write(head.toString().toByteArray(Charsets.ISO_8859_1))
        if (code != 204) out.write(bytes)
        out.flush()
    }

    private companion object {
        const val JSON = "application/json; charset=utf-8"
    }
}
