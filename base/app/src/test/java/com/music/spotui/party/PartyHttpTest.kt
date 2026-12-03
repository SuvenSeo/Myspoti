/* SPDX-License-Identifier: GPL-3.0-only */
package com.music.spotui.party

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartyHttpTest {
    private fun head(vararg lines: String): PartyParsed = PartyHttp.parseHead(lines.joinToString("\r\n"))

    private fun ok(vararg lines: String): PartyHead {
        val parsed = head(*lines)
        assertTrue("expected a request, got $parsed", parsed is PartyParsed.Ok)
        return (parsed as PartyParsed.Ok).head
    }

    private fun status(vararg lines: String): Int {
        val parsed = head(*lines)
        assertTrue("expected a refusal, got $parsed", parsed is PartyParsed.Bad)
        return (parsed as PartyParsed.Bad).status
    }

    @Test fun aGetRequestIsRead() {
        val request = ok("GET /api/state HTTP/1.1", "Host: 192.168.1.4:8765", "Cookie: spotui_party=abc")
        assertEquals("GET", request.method)
        assertEquals("/api/state", request.path)
        assertEquals("192.168.1.4:8765", request.headers["host"])
        assertEquals(0, request.contentLength)
        assertFalse(request.chunked)
    }

    @Test fun theQueryStringIsDecoded() {
        val request = ok("GET /api/search?q=big+thunder%20road&limit=5 HTTP/1.1")
        assertEquals("/api/search", request.path)
        assertEquals("big thunder road", request.query["q"])
        assertEquals("5", request.query["limit"])
    }

    @Test fun theFirstOfARepeatedParameterWins() {
        val request = ok("GET /api/add?uri=a&uri=b HTTP/1.1")
        assertEquals("a", request.query["uri"])
    }

    @Test fun aMalformedRequestLineIsRefused() {
        assertEquals(400, status("GET/ HTTP/1.1"))
        assertEquals(400, status("GET / HTTP/1.1 extra"))
        assertEquals(400, status(""))
    }

    @Test fun aMethodTheServerDoesNotHaveIsRefused() {
        assertEquals(405, status("DELETE /api/state HTTP/1.1"))
        assertEquals(405, status("PUT /api/add HTTP/1.1"))
    }

    @Test fun aLaterHttpVersionIsRefused() {
        assertEquals(505, status("GET / HTTP/2.0"))
        assertEquals(505, status("GET / HTTP/0.9"))
    }

    @Test fun aTargetMustBeAPath() {
        assertEquals(400, status("GET http://evil.example/ HTTP/1.1"))
        assertEquals(400, status("GET /a\u0007b HTTP/1.1"))
    }

    @Test fun anOversizedHeaderIsRefused() {
        assertEquals(431, status("GET / HTTP/1.1", "X-Long: " + "a".repeat(PartyHttp.MAX_LINE)))
    }

    @Test fun aHeaderWithoutAColonIsRefused() {
        assertEquals(400, status("GET / HTTP/1.1", "NoColon"))
        assertEquals(400, status("GET / HTTP/1.1", ": empty name"))
    }

    @Test fun tooManyHeadersAreRefused() {
        val lines = arrayOf("GET / HTTP/1.1") + Array(PartyHttp.MAX_HEADERS + 1) { "X-$it: v" }
        assertEquals(431, status(*lines))
    }

    @Test fun aBodyDeclaredTwiceIsRefused() {
        assertEquals(400, status("POST /api/add HTTP/1.1", "Content-Length: 3", "Transfer-Encoding: chunked"))
    }

    @Test fun aBodyBiggerThanTheCapIsRefused() {
        assertEquals(413, status("POST /api/add HTTP/1.1", "Content-Length: ${PartyHttp.MAX_BODY + 1}"))
        assertEquals(400, status("POST /api/add HTTP/1.1", "Content-Length: -4"))
        assertEquals(400, status("POST /api/add HTTP/1.1", "Content-Length: many"))
    }

    @Test fun anUnknownTransferCodingIsRefused() {
        assertEquals(415, status("POST /api/add HTTP/1.1", "Transfer-Encoding: gzip"))
    }

    @Test fun aChunkedBodyIsRead() {
        val request = ok("POST /api/add HTTP/1.1", "Transfer-Encoding: chunked")
        assertTrue(request.chunked)
        assertEquals("Wikipedia", PartyHttp.decodeChunked("4\r\nWiki\r\n5\r\npedia\r\n0\r\n\r\n"))
        assertEquals("hello world", PartyHttp.decodeChunked("B\r\nhello world\r\n0\r\n\r\n"))
    }

    @Test fun brokenChunkFramingIsRefused() {
        assertNull(PartyHttp.decodeChunked("4\r\nWiki"))
        assertNull(PartyHttp.decodeChunked("zz\r\nWiki\r\n0\r\n\r\n"))
        assertNull(PartyHttp.decodeChunked("4\r\nWikiXX0\r\n\r\n"))
        assertNull(PartyHttp.decodeChunked(""))
    }

    @Test fun aChunkedBodyPastTheCapIsRefused() {
        val big = "10000\r\n" + "a".repeat(0)
        assertNull(PartyHttp.decodeChunked(big))
    }

    @Test fun aFormBodyIsDecoded() {
        val form = PartyHttp.parseForm("code=123456&name=Sam+Garcia&uri=spotify%3Atrack%3Aabc")
        assertEquals("123456", form["code"])
        assertEquals("Sam Garcia", form["name"])
        assertEquals("spotify:track:abc", form["uri"])
        assertTrue(PartyHttp.parseForm("").isEmpty())
        assertEquals("", PartyHttp.parseForm("flag").getValue("flag"))
    }

    @Test fun oneCookieIsFoundAmongOthers() {
        assertEquals("abc", PartyHttp.cookie("a=1; spotui_party=abc; b=2", "spotui_party"))
        assertNull(PartyHttp.cookie("a=1; b=2", "spotui_party"))
        assertNull(PartyHttp.cookie(null, "spotui_party"))
    }
}
