package com.ajstudio.pomodecklauncher.widget.connector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class ConnectorGuardTest {
    private fun ip(s: String) = InetAddress.getByName(s).address

    @Test fun `only public https addresses with one host are accepted`() {
        val ok = ConnectorGuard.parseBase("https://api.example.com")!!
        assertEquals("api.example.com", ok.host); assertEquals("", ok.path)
        assertEquals("/v1", ConnectorGuard.parseBase("https://API.Example.com/v1/")!!.path)
        assertEquals("api.example.com", ConnectorGuard.parseBase("https://api.example.com:443/x")!!.host)
        for (bad in listOf(
            "http://api.example.com", "ftp://api.example.com", "api.example.com", "https://", "https://user@api.example.com", "https://user:pw@api.example.com",
            "https://api.example.com:8443", "https://api.example.com?x=1", "https://api.example.com/#frag", "https://api.example.com/a?b", "https://localhost",
            "https://127.0.0.1", "https://10.0.0.5", "https://[::1]", "https://printer.local", "https://db.internal", "https://box.lan", "https://intranet",
            "https://a_b.example.com", "https://exa mple.com", "https://api.example.com/..", "https://api.example.com/a/../b", "https://api.example.com//x", "",
        )) assertNull(bad, ConnectorGuard.parseBase(bad))
    }

    @Test fun `address table, every private range is refused`() {
        val refused = listOf(
            "0.0.0.0", "0.1.2.3", "10.0.0.1", "10.255.255.255", "100.64.0.1", "100.127.255.255", "127.0.0.1", "127.9.9.9", "169.254.169.254", "169.254.0.1",
            "172.16.0.1", "172.31.255.255", "192.0.0.5", "192.0.2.1", "192.168.1.1", "198.18.0.1", "198.19.255.255", "198.51.100.1", "203.0.113.9", "224.0.0.1", "240.0.0.1", "255.255.255.255",
            "::", "::1", "fc00::1", "fd12:3456::1", "fe80::1", "ff02::1", "::ffff:10.0.0.1", "::ffff:127.0.0.1", "::ffff:192.168.0.9", "64:ff9b::a00:1", "2001:db8::1", "::10.0.0.1",
        )
        for (a in refused) assertFalse(a, ConnectorGuard.isPublicAddress(ip(a)))
        val allowed = listOf("8.8.8.8", "1.1.1.1", "93.184.216.34", "172.15.0.1", "172.32.0.1", "100.63.255.255", "100.128.0.1", "198.17.0.1", "2606:4700:4700::1111", "2a00:1450:4009::200e")
        for (a in allowed) assertTrue(a, ConnectorGuard.isPublicAddress(ip(a)))
    }

    @Test fun `a name that resolves to anything private is refused, and no answer is refused`() {
        assertTrue(ConnectorGuard.resolvedOk(listOf(ip("8.8.8.8"), ip("2606:4700:4700::1111"))))
        assertFalse(ConnectorGuard.resolvedOk(listOf(ip("8.8.8.8"), ip("10.0.0.1"))))
        assertFalse(ConnectorGuard.resolvedOk(emptyList()))
    }

    @Test fun `call paths cannot leave the host`() {
        for (p in listOf("/v1/forecast", "/", "/a/b-c_d.json", "/items:today")) assertTrue(p, ConnectorGuard.pathOk(p))
        for (p in listOf("", "v1", "/../x", "/a/..", "//evil.com", "/a://b", "/a@b", "/a?x=1", "/a#b", "/a b", "/a%2e%2e/b", "/a\\b", "/" + "x".repeat(200)))
            assertFalse(p, ConnectorGuard.pathOk(p))
    }

    @Test fun `key placement names are plain and cannot change the request`() {
        assertTrue(ConnectorGuard.authNameOk("header", "X-Api-Key")); assertTrue(ConnectorGuard.authNameOk("query", "api_key"))
        assertTrue(ConnectorGuard.authNameOk("bearer", "")); assertTrue(ConnectorGuard.authNameOk("none", ""))
        for (h in listOf("Host", "cookie", "Content-Length", "Authorization", "User-Agent", "X Key", "X-Key\r\nX: y", "")) assertFalse(h, ConnectorGuard.authNameOk("header", h))
        assertFalse(ConnectorGuard.authNameOk("query", "a b")); assertFalse(ConnectorGuard.authNameOk("query", "a&b=c"))
        assertFalse(ConnectorGuard.authNameOk("magic", "x"))
        assertNotNull(ConnectorGuard.parseBase("https://a.b"))
    }
}
