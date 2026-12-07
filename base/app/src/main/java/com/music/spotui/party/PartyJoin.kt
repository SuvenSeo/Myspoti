/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import java.net.URI

/**
 * What a scanned code may open: the party page on a host on this network, and nothing else. A QR
 * code is just text a stranger can print, so the address behind it is checked here before the
 * browser is handed anything: a private or link-local host, over http or https, and no other scheme.
 */
internal object PartyJoin {
    /** The address the host's QR carries: the network address, the port and the room's code. */
    fun url(host: String, port: Int, code: String): String = "http://$host:$port/?c=$code"

    fun page(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.length !in 10..512) return null
        val url = runCatching { URI(text) }.getOrNull() ?: return null
        val scheme = url.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = url.host ?: return null
        if (!isLanHost(host)) return null
        return url.toString()
    }

    /** A home router's address ranges, loopback, and IPv6 link-local or unique-local literals. */
    fun isLanHost(host: String): Boolean {
        val h = host.lowercase().trim('[', ']').substringBefore('%')
        if (h == "localhost") return true
        if (h.contains(':')) {
            // An IPv6 literal: a home network hands out unique-local (fc00::/7) and link-local (fe80::/10).
            return h.startsWith("fd") || h.startsWith("fc") || h.startsWith("fe8") || h.startsWith("fe9") ||
                h.startsWith("fea") || h.startsWith("feb") || h == "::1"
        }
        val parts = h.split('.')
        if (parts.size != 4) return false
        val n = parts.map { part -> part.toIntOrNull()?.takeIf { it in 0..255 } ?: return false }
        return when {
            n[0] == 10 || n[0] == 127 -> true
            n[0] == 192 && n[1] == 168 -> true
            n[0] == 172 && n[1] in 16..31 -> true
            n[0] == 169 && n[1] == 254 -> true
            // Wi-Fi tethering and some carriers: 100.64/10.
            n[0] == 100 && n[1] in 64..127 -> true
            else -> false
        }
    }
}
