/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartyJoinTest {
    @Test fun aHomeAddressWithItsCodeOpens() {
        val page = "http://192.168.1.24:8765/?c=418204"
        assertEquals(page, PartyJoin.page(page))
        assertTrue(PartyJoin.isLanHost("192.168.1.24"))
        assertTrue(PartyJoin.isLanHost("10.0.0.7"))
        assertTrue(PartyJoin.isLanHost("172.16.4.2"))
    }

    @Test fun aPublicAddressIsNotAParty() {
        assertNull(PartyJoin.page("http://8.8.8.8:8765/?c=418204"))
        assertNull(PartyJoin.page("https://example.com/?c=418204"))
        assertFalse(PartyJoin.isLanHost("203.0.113.9"))
    }

    @Test fun onlyAPageSchemeIsOpened() {
        assertNull(PartyJoin.page("javascript:alert(1)"))
        assertNull(PartyJoin.page("spotify:track:abc"))
        assertNull(PartyJoin.page("intent://evil#Intent;end"))
        assertNull(PartyJoin.page(""))
        assertNull(PartyJoin.page(null))
    }

    @Test fun aBadAddressIsRefused() {
        assertNull(PartyJoin.page("http://192.168.1.999:8765/"))
        assertFalse(PartyJoin.isLanHost("192.168.1"))
        assertFalse(PartyJoin.isLanHost("192.168.one.one"))
    }

    @Test fun anIpv6RoomOnTheNetworkOpens() {
        assertTrue(PartyJoin.isLanHost("fd12:3456:789a::1"))
        assertTrue(PartyJoin.isLanHost("fe80::1"))
        assertTrue(PartyJoin.isLanHost("[fd12:3456:789a::1]"))
        assertEquals("http://[fd12:3456:789a::1]:8765/?c=418204", PartyJoin.page("http://[fd12:3456:789a::1]:8765/?c=418204"))
    }

    @Test fun theQrCarriesTheRoomAddressAndCode() {
        assertEquals("http://192.168.1.24:8765/?c=418204", PartyJoin.url("192.168.1.24", 8765, "418204"))
        assertEquals("http://192.168.1.24:8765/?c=418204", PartyJoin.page(PartyJoin.url("192.168.1.24", 8765, "418204")))
    }

    @Test fun theHostsOwnBrowserCanOpenIt() {
        assertEquals("http://localhost:8765/?c=418204", PartyJoin.page("http://localhost:8765/?c=418204"))
    }
}
