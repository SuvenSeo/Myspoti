/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.handoff

import app.myspoti.handoff.HandoffAction
import app.myspoti.handoff.HandoffControlRequest
import app.myspoti.handoff.HandoffControlResponse
import app.myspoti.handoff.HandoffInfo
import app.myspoti.handoff.HandoffJson
import app.myspoti.handoff.HandoffPairRequest
import app.myspoti.handoff.HandoffPairResponse
import app.myspoti.handoff.HandoffPeer
import app.myspoti.handoff.HandoffProtocol
import app.myspoti.handoff.HandoffTakeoverRequest
import app.myspoti.handoff.HandoffTakeoverResponse
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * The client half on the phone: plain HTTP to a discovered device's handoff port. A socket, not
 * OkHttp, for the same reason [com.music.spotui.connect.LanDiscovery] uses one — the app does not
 * allow cleartext HTTP, which is right for everything but the home network's own servers.
 */
object HandoffClient {
    fun info(peer: HandoffPeer): HandoffInfo? =
        exchange(peer, "GET", HandoffProtocol.PATH_INFO, null)?.takeIf { it.first == 200 }
            ?.let { HandoffJson.decode<HandoffInfo>(it.second) }

    fun pair(peer: HandoffPeer, code: String, deviceId: String, deviceName: String): HandoffPairResponse? {
        val body = HandoffJson.encode(HandoffPairRequest(code, deviceId, deviceName))
        val answer = exchange(peer, "POST", HandoffProtocol.PATH_PAIR, body) ?: return null
        return HandoffJson.decode(answer.second)
    }

    fun takeOver(peer: HandoffPeer, token: String): HandoffTakeoverResponse? {
        val body = HandoffJson.encode(HandoffTakeoverRequest(token))
        val answer = exchange(peer, "POST", HandoffProtocol.PATH_TAKEOVER, body) ?: return null
        return HandoffJson.decode(answer.second)
    }

    fun control(peer: HandoffPeer, ownerToken: String, action: HandoffAction, positionMs: Long? = null): HandoffControlResponse? {
        val body = HandoffJson.encode(HandoffControlRequest(ownerToken, action, positionMs))
        val answer = exchange(peer, "POST", HandoffProtocol.PATH_CONTROL, body) ?: return null
        return HandoffJson.decode(answer.second)
    }

    private fun exchange(peer: HandoffPeer, method: String, path: String, body: String?, timeoutMs: Int = 6_000): Pair<Int, String>? =
        runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(peer.host, peer.port), timeoutMs)
                s.soTimeout = timeoutMs
                val bytes = body?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
                val head = StringBuilder()
                    .append(method).append(' ').append(path).append(" HTTP/1.1\r\n")
                    .append("Host: ").append(peer.host).append(':').append(peer.port).append("\r\n")
                    .append("Connection: close\r\n")
                if (body != null) {
                    head.append("Content-Type: application/json\r\n")
                    head.append("Content-Length: ").append(bytes.size).append("\r\n")
                }
                head.append("\r\n")
                s.getOutputStream().apply { write(head.toString().toByteArray(Charsets.ISO_8859_1)); write(bytes); flush() }
                val raw = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                while (raw.size() < 256 * 1024) {
                    val n = try { s.getInputStream().read(buf) } catch (_: java.net.SocketTimeoutException) { -1 }
                    if (n < 0) break
                    raw.write(buf, 0, n)
                    if (complete(raw.toByteArray())) break
                }
                response(raw.toByteArray())
            }
        }.getOrNull()

    private fun complete(bytes: ByteArray): Boolean {
        val text = String(bytes, Charsets.ISO_8859_1)
        val split = text.indexOf("\r\n\r\n")
        if (split < 0) return false
        val length = text.substring(0, split).lineSequence()
            .firstOrNull { it.lowercase().startsWith("content-length:") }
            ?.substringAfter(':')?.trim()?.toIntOrNull() ?: return true
        return bytes.size - (split + 4) >= length
    }

    private fun response(bytes: ByteArray): Pair<Int, String>? {
        val text = String(bytes, Charsets.ISO_8859_1)
        val split = text.indexOf("\r\n\r\n")
        if (split < 0) return null
        val status = text.substringBefore("\r\n").split(' ').getOrNull(1)?.toIntOrNull() ?: return null
        val body = bytes.copyOfRange(split + 4, bytes.size).toString(Charsets.UTF_8)
        return status to body
    }
}
