/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti.handoff

import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface

/** A publishing device found on the local network, and where its handoff server answers. */
data class HandoffPeer(val deviceId: String, val deviceName: String, val host: String, val port: Int)

/**
 * A one-shot mDNS browse for the handoff service, for the desktop client (whose JVM has no
 * NsdManager). The phone advertises through NsdManager; both speak the same DNS-SD name, so a
 * client on either side finds the other. Best-effort by design: an unreadable packet is skipped.
 */
object HandoffMdns {
    private const val GROUP = "224.0.0.251"
    private const val PORT = 5353

    fun find(timeoutMs: Long = 3_000L): List<HandoffPeer> {
        val out = LinkedHashMap<String, HandoffPeer>()
        val socket = runCatching { MulticastSocket(0) }.getOrNull() ?: return emptyList()
        try {
            socket.soTimeout = 250
            runCatching { socket.joinGroup(InetSocketAddress(InetAddress.getByName(GROUP), PORT), null) }
            val query = query()
            runCatching { socket.send(DatagramPacket(query, query.size, InetAddress.getByName(GROUP), PORT)) }
            val deadline = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(9000)
            while (System.currentTimeMillis() < deadline) {
                val packet = DatagramPacket(buf, buf.size)
                val got = runCatching { socket.receive(packet); true }.getOrDefault(false)
                if (!got) continue
                runCatching { parse(packet.data.copyOf(packet.length), out) }
            }
        } finally {
            runCatching { socket.leaveGroup(InetSocketAddress(InetAddress.getByName(GROUP), PORT), null) }
            socket.close()
        }
        return out.values.toList()
    }

    private fun query(): ByteArray {
        val labels = HandoffProtocol.SERVICE_TYPE.trimEnd('.').split('.')
        val out = java.io.ByteArrayOutputStream()
        // Header: no id, no flags, one question.
        out.write(byteArrayOf(0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0))
        for (label in labels) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
        out.write(byteArrayOf(0, 12)) // PTR
        out.write(byteArrayOf(0x80.toByte(), 1)) // IN, unicast response asked
        return out.toByteArray()
    }

    private class Reader(val d: ByteArray) {
        fun u8(p: Int) = d[p].toInt() and 0xff
        fun u16(p: Int) = (u8(p) shl 8) or u8(p + 1)
        fun u32(p: Int) = (u16(p).toLong() shl 16) or u16(p + 2).toLong()

        /** A (possibly compressed) name, and the offset just past its bytes in the record. */
        fun name(start: Int): Pair<String, Int> {
            val sb = StringBuilder()
            var p = start
            var next = -1
            var hops = 0
            while (hops++ < 64 && p + 1 < d.size) {
                val len = u8(p)
                if (len == 0) { if (next < 0) next = p + 1; break }
                if ((len and 0xC0) == 0xC0) {
                    if (next < 0) next = p + 2
                    p = ((len and 0x3F) shl 8) or u8(p + 1)
                    continue
                }
                if (p + 1 + len > d.size) break
                sb.append(String(d, p + 1, len, Charsets.UTF_8)).append('.')
                p += 1 + len
            }
            return sb.toString().trimEnd('.').lowercase() to (if (next >= 0) next else p)
        }
    }

    private class Found {
        val instances = LinkedHashMap<String, String>()
        val srv = HashMap<String, Pair<Int, String>>()
        val txt = HashMap<String, Map<String, String>>()
        val addresses = HashMap<String, String>()
    }

    private fun parse(d: ByteArray, out: MutableMap<String, HandoffPeer>) {
        val r = Reader(d)
        val questions = r.u16(4)
        val answers = r.u16(6) + r.u16(8) + r.u16(10)
        var at = 12
        repeat(questions) {
            val (_, next) = r.name(at); at = next + 4
        }
        val found = Found()
        repeat(answers) {
            if (at + 10 > d.size) return
            val (name, next) = r.name(at)
            val type = r.u16(next); val length = r.u16(next + 8)
            val body = next + 10
            if (body + length > d.size) return
            when (type) {
                12 -> runCatching { r.name(body).first }.getOrNull()?.let { found.instances[it] = it }
                33 -> runCatching {
                    val port = r.u16(body + 4)
                    val target = r.name(body + 6).first
                    found.srv[name] = port to target
                }
                16 -> runCatching {
                    val attrs = HashMap<String, String>()
                    var p = body
                    while (p < body + length) {
                        val n = r.u8(p); p++
                        val text = String(d, p, n.coerceAtMost(body + length - p), Charsets.UTF_8)
                        p += n
                        val eq = text.indexOf('=')
                        if (eq > 0) attrs[text.substring(0, eq).lowercase()] = text.substring(eq + 1)
                    }
                    found.txt[name] = attrs
                }
                1 -> if (length == 4) found.addresses[name] = "${r.u8(body)}.${r.u8(body + 1)}.${r.u8(body + 2)}.${r.u8(body + 3)}"
            }
            at = body + length
        }
        for ((instance, _) in found.instances) {
            val s = found.srv[instance] ?: continue
            val host = found.addresses[s.second] ?: continue
            val attrs = found.txt[instance].orEmpty()
            val id = attrs[HandoffProtocol.TXT_DEVICE_ID].orEmpty()
            out[instance] = HandoffPeer(id, attrs["n"] ?: instance, host, s.first)
        }
    }
}
