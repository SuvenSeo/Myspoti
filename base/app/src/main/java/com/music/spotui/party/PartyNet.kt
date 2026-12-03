/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Who may talk to the party server: the phones on the same home network, and nothing past the
 * router. A peer is served when its address is private (10/8, 172.16/12, 192.168/16), link-local,
 * loopback (the host's own browser, for a look) or an IPv6 unique-local address. A public peer is
 * refused before a byte of the request is read.
 */
internal object PartyNet {
    fun isPrivate(address: InetAddress): Boolean {
        if (address.isLoopbackAddress) return true
        if (address is Inet6Address) {
            if (address.isLinkLocalAddress) return true
            val b = address.address
            return b.size == 16 && (b[0].toInt() and 0xFE) == 0xFC
        }
        if (address.isSiteLocalAddress || address.isLinkLocalAddress) return true
        // Some Android builds answer isSiteLocalAddress in a way the carriers' 100.64/10 needs the mask for.
        val b = address.address
        return b.size == 4 && (b[0].toInt() and 0xFF) == 10
    }

    /**
     * The address the phones on this network reach the TV at: a private IPv4 first (a home router
     * gives one), then an IPv6 unique-local one. Nothing while the TV has no network.
     */
    fun lanAddress(): InetAddress? {
        val candidates = runCatching { NetworkInterface.getNetworkInterfaces()?.toList().orEmpty() }
            .getOrDefault(emptyList())
            .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
        val addresses = candidates.flatMap { runCatching { it.inetAddresses.toList() }.getOrDefault(emptyList()) }
        return addresses.filterIsInstance<Inet4Address>().firstOrNull { it.isSiteLocalAddress && isPrivate(it) }
            ?: addresses.filterIsInstance<InetAddress>().firstOrNull { isPrivate(it) && !it.isLoopbackAddress }
    }

    /** An address written the way a browser's URL wants it: IPv6 in brackets, its zone id off. */
    fun host(address: InetAddress): String {
        val text = address.hostAddress?.substringBefore('%') ?: return ""
        return if (address is Inet6Address) "[$text]" else text
    }
}
