package com.ajstudio.pomodecklauncher.widget.connector

import java.net.URI

/**
 * Every rule about where a widget may talk. Pure. A connection is one public https host; a call path may not leave it,
 * and a name that points at a private address is refused each time a call is made, not only when the connection is saved.
 */
object ConnectorGuard {
    class Base(val host: String, val path: String)

    private val HOST_LABEL = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$")
    private val PATH_OK = Regex("^/[A-Za-z0-9._~!$&'()*+,;=:/-]*$")
    private val HEADER_NAME = Regex("^[A-Za-z][A-Za-z0-9-]{0,39}$")
    private val QUERY_NAME = Regex("^[A-Za-z][A-Za-z0-9_.-]{0,39}$")
    private val RESERVED_HEADERS = setOf(
        "host", "cookie", "set-cookie", "content-length", "content-type", "transfer-encoding", "connection", "upgrade", "user-agent",
        "accept", "accept-encoding", "authorization", "proxy-authorization", "origin", "referer", "te", "expect", "forwarded", "x-forwarded-for",
    )
    private val PRIVATE_SUFFIXES = listOf(".local", ".internal", ".lan", ".localhost", ".home", ".corp", ".intranet", ".private")
    const val MAX_PATH = 120

    /** The base address of a connection. Null when it is refused. Only host and an optional path are kept. */
    fun parseBase(raw: String): Base? {
        val text = raw.trim()
        if (text.isEmpty() || text.length > 200 || text.any { it.isWhitespace() || it.isISOControl() }) return null
        val u = try { URI(text) } catch (_: Exception) { return null }
        if (u.scheme?.lowercase() != "https" || u.rawUserInfo != null || u.rawQuery != null || u.rawFragment != null) return null
        if (u.port != -1 && u.port != 443) return null
        val host = (u.host ?: return null).lowercase().trimEnd('.')
        if (!hostOk(host)) return null
        val path = (u.rawPath ?: "").trimEnd('/')
        if (path.isNotEmpty() && !pathOk(path)) return null
        return Base(host, path)
    }

    /** A real name: no IP literal, no one-word intranet name, no private suffix. DNS is checked later, per call. */
    fun hostOk(host: String): Boolean {
        if (host.length > 253 || host == "localhost" || '.' !in host) return false
        if (PRIVATE_SUFFIXES.any { host.endsWith(it) }) return false
        val labels = host.split('.')
        if (!labels.all { HOST_LABEL.matches(it) }) return false
        if (labels.last().all { it.isDigit() }) return false // an IPv4 literal (or a name that ends in a number)
        return true
    }

    /** A call path stays on the host: starts with one slash, plain characters, no `..`, no `//`, no query, no `%`, no `@`. */
    fun pathOk(path: String): Boolean {
        if (path.length > MAX_PATH || !PATH_OK.matches(path)) return false
        if (path.startsWith("//") || path.contains("..") || path.contains("//") || path.contains("://") || path.contains('@')) return false
        return true
    }

    /** Where the key goes. A header name that could change the request itself (host, cookie, length) is refused. */
    fun authNameOk(auth: String, name: String): Boolean = when (auth) {
        "none", "bearer" -> true
        "header" -> HEADER_NAME.matches(name) && name.lowercase() !in RESERVED_HEADERS
        "query" -> QUERY_NAME.matches(name)
        else -> false
    }

    fun queryNameOk(name: String) = QUERY_NAME.matches(name)

    /** True only when every address the name resolved to is public. No address at all is refused. */
    fun resolvedOk(addrs: List<ByteArray>) = addrs.isNotEmpty() && addrs.all { isPublicAddress(it) }

    /** Private, loopback, link local, carrier NAT, test, multicast and reserved ranges, plus the IPv6 forms that embed an IPv4. */
    fun isPublicAddress(a: ByteArray): Boolean = when (a.size) {
        4 -> v4(a.map { it.toInt() and 0xFF })
        16 -> v6(a.map { it.toInt() and 0xFF })
        else -> false
    }

    private fun v4(b: List<Int>): Boolean {
        val (p, q, r) = Triple(b[0], b[1], b[2])
        return when {
            p == 0 || p == 10 || p == 127 -> false
            p == 100 && q in 64..127 -> false
            p == 169 && q == 254 -> false
            p == 172 && q in 16..31 -> false
            p == 192 && q == 0 && (r == 0 || r == 2) -> false
            p == 192 && q == 168 -> false
            p == 198 && (q == 18 || q == 19) -> false
            p == 198 && q == 51 && r == 100 -> false
            p == 203 && q == 0 && r == 113 -> false
            p >= 224 -> false
            else -> true
        }
    }

    private fun v6(b: List<Int>): Boolean {
        val firstTenZero = b.take(10).all { it == 0 }
        if (firstTenZero && b[10] == 0xFF && b[11] == 0xFF) return v4(b.drop(12)) // ::ffff:a.b.c.d
        if (b.take(12).all { it == 0 }) return false // ::, ::1 and ::a.b.c.d
        if (b[0] == 0x00 && b[1] == 0x64 && b[2] == 0xFF && b[3] == 0x9B && b.subList(4, 12).all { it == 0 }) return false // 64:ff9b::/96
        if ((b[0] and 0xFE) == 0xFC) return false // fc00::/7
        if (b[0] == 0xFE && (b[1] and 0xC0) == 0x80) return false // fe80::/10
        if (b[0] == 0xFE && (b[1] and 0xC0) == 0xC0) return false // fec0::/10 (old site local)
        if (b[0] == 0xFF) return false // multicast
        if (b[0] == 0x20 && b[1] == 0x01 && b[2] == 0x0D && b[3] == 0xB8) return false // documentation
        if (b[0] == 0x20 && b[1] == 0x02) return false // 6to4 embeds an IPv4
        return true
    }
}
