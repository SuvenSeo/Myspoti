/* SPDX-License-Identifier: GPL-3.0-only */
package app.myspoti.desktop

import app.myspoti.handoff.HandoffJson
import app.myspoti.handoff.HandoffMdns
import app.myspoti.handoff.HandoffPairRequest
import app.myspoti.handoff.HandoffPairResponse
import app.myspoti.handoff.HandoffPeer
import app.myspoti.handoff.HandoffProtocol
import app.myspoti.handoff.HandoffResumePoint
import app.myspoti.handoff.HandoffTakeoverRequest
import app.myspoti.handoff.HandoffTakeoverResponse
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * The desktop half of the handoff: find the phones advertising on this network and ask one to
 * continue its music here. About a hundred lines, speaking the same HTTP/JSON as the phone
 * ([app.myspoti.handoff.HandoffProtocol]); the window would call [takeOver] from a device row
 * and hand the returned point to its own player.
 *
 * Discovery uses [HandoffMdns] (a one-shot mDNS browse; the desktop JVM has no NsdManager).
 * Not built in this checkout — it needs a machine with the desktop toolchain
 * (`./gradlew :desktop:run`), but it shares the phone's tested protocol module.
 */
object DesktopHandoff {
    private const val DEVICE_ID = "desktop"
    private const val DEVICE_NAME = "Desktop"

    fun discover(timeoutMs: Long = 3_000L): List<HandoffPeer> = HandoffMdns.find(timeoutMs)

    /**
     * Pairs with [peer] using the six-digit code the phone shows, takes the music over, and
     * returns the point to resume from. On success the phone has paused.
     */
    fun takeOver(peer: HandoffPeer, code: String): HandoffResumePoint? {
        val pair = HandoffJson.decode<HandoffPairResponse>(
            exchange(peer, "POST", HandoffProtocol.PATH_PAIR, HandoffJson.encode(HandoffPairRequest(code, DEVICE_ID, DEVICE_NAME)))?.second ?: return null,
        )
        if (pair?.ok != true) return null
        val taken = HandoffJson.decode<HandoffTakeoverResponse>(
            exchange(peer, "POST", HandoffProtocol.PATH_TAKEOVER, HandoffJson.encode(HandoffTakeoverRequest(pair.token)))?.second ?: return null,
        )
        return taken?.takeIf { it.ok }?.resume
    }

    /** The other device's answer to pause/play/seek/queue, while it still owns the music. */
    fun control(peer: HandoffPeer, token: String, action: app.myspoti.handoff.HandoffAction, positionMs: Long? = null): Boolean =
        exchange(
            peer, "POST", HandoffProtocol.PATH_CONTROL,
            HandoffJson.encode(app.myspoti.handoff.HandoffControlRequest(token, action, positionMs)),
        )?.first == 200

    private fun exchange(peer: HandoffPeer, method: String, path: String, body: String): Pair<Int, String>? = runCatching {
        Socket().use { s ->
            s.connect(InetSocketAddress(peer.host, peer.port), 6_000)
            s.soTimeout = 6_000
            val bytes = body.toByteArray(Charsets.UTF_8)
            val head = "$method $path HTTP/1.1\r\nHost: ${peer.host}:${peer.port}\r\n" +
                "Content-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
            s.getOutputStream().apply { write(head.toByteArray(Charsets.ISO_8859_1)); write(bytes); flush() }
            val raw = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (raw.size() < 256 * 1024) {
                val n = s.getInputStream().read(buf)
                if (n < 0) break
                raw.write(buf, 0, n)
                val text = String(raw.toByteArray(), Charsets.ISO_8859_1)
                if (text.contains("\r\n\r\n")) {
                    val length = text.substringBefore("\r\n\r\n").lines()
                        .firstOrNull { it.lowercase().startsWith("content-length:") }
                        ?.substringAfter(':')?.trim()?.toIntOrNull()
                    if (length != null && text.indexOf("\r\n\r\n").let { text.length - it - 4 } >= length) break
                }
            }
            val text = String(raw.toByteArray(), Charsets.ISO_8859_1)
            val split = text.indexOf("\r\n\r\n")
            if (split < 0) return@use null
            val status = text.substringBefore("\r\n").split(' ').getOrNull(1)?.toIntOrNull() ?: return@use null
            status to text.substring(split + 4)
        }
    }.getOrNull()
}

/**
 * `java -cp <desktop jars> app.myspoti.desktop.HandoffCli [code]`
 *
 * Lists the handoff devices on the network; with a six-digit code, takes the first one over and
 * prints the resume point. The window's own client is [DesktopHandoff.takeOver].
 */
object HandoffCli {
    @JvmStatic
    fun main(args: Array<String>) {
        val devices = DesktopHandoff.discover()
        if (devices.isEmpty()) {
            println("no device is playing nearby")
            return
        }
        devices.forEach { println("${it.deviceName} at ${it.host}:${it.port}") }
        val code = args.firstOrNull() ?: return
        val point = DesktopHandoff.takeOver(devices.first(), code)
        if (point == null) println("take-over refused") else
            println("continue ${point.title} at ${point.positionMs} ms in ${point.contextName}")
    }
}
