package com.ajstudio.pomodecklauncher.widget.connector

import com.ajstudio.pomodecklauncher.widget.CallDef
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.Ref
import com.ajstudio.pomodecklauncher.widget.WidgetCalc
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocketFactory

/** One outgoing request, fully built by the phone. */
class Req(val url: String, val headers: Map<String, String>)

class RawResponse(val status: Int, val contentType: String?, val body: InputStream)

interface HttpTransport { @Throws(IOException::class) fun get(req: Req): RawResponse }

interface Resolver { @Throws(IOException::class) fun resolve(host: String): List<ByteArray> }

/** Thrown by the socket check when a connected address is private. Carries no text. */
class PrivateAddressException : IOException("private")

sealed class Fetch {
    class Json(val root: Any) : Fetch()
    class Fail(val why: ConnFail) : Fetch()
}

/** Builds the request for one call. The host is always the connection's; the widget can only add a path and vars or literals. */
object CallRequest {
    private const val AGENT = "PomoDeckLauncher/1.5"
    private const val MAX_QUERY = 6

    /** Null when the call is refused: a bad path or name, a value that is not a var or a literal, or a key that is not safe to send. */
    fun build(conn: Connection, call: CallDef, env: Env?, secret: String?): Req? {
        val base = ConnectorGuard.parseBase(conn.baseUrl) ?: return null
        if (base.host != conn.host) return null
        val path = call.path ?: return null
        if (!ConnectorGuard.pathOk(path) || call.query.size > MAX_QUERY) return null
        if (!ConnectorGuard.authNameOk(conn.auth, conn.authName)) return null
        val q = ArrayList<String>()
        for (e in call.query) {
            val i = e.indexOf('=')
            if (i <= 0) return null
            val name = e.substring(0, i)
            if (!ConnectorGuard.queryNameOk(name)) return null
            // Only vars, literals, now and today may leave the phone. Entries, rows and totals never do.
            val ref = Ref.parse(e.substring(i + 1)) ?: return null
            if (ref !is Ref.Var && ref !is Ref.Lit && ref !is Ref.Now && ref !is Ref.Today) return null
            if (env == null) return null
            q += enc(name) + "=" + enc(WidgetCalc.read(ref, env).take(200))
        }
        val headers = linkedMapOf("Accept" to "application/json", "User-Agent" to AGENT)
        if (conn.auth != "none") {
            val key = secret ?: return null
            if (key.isEmpty() || key.length > 2000 || key.any { it.isISOControl() }) return null
            when (conn.auth) {
                "bearer" -> headers["Authorization"] = "Bearer $key"
                "header" -> headers[conn.authName] = key
                "query" -> q += enc(conn.authName) + "=" + enc(key)
            }
        }
        val url = "https://" + conn.host + base.path + path + (if (q.isEmpty()) "" else "?" + q.joinToString("&"))
        // A last look at what will really be sent.
        val u = try { URI(url) } catch (_: Exception) { return null }
        if (u.scheme != "https" || u.host != conn.host || u.rawUserInfo != null || u.port != -1) return null
        return Req(url, headers)
    }

    private fun enc(s: String): String {
        val sb = StringBuilder()
        for (b in s.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt() and 0xFF
            if ((c in 'A'.code..'Z'.code) || (c in 'a'.code..'z'.code) || (c in '0'.code..'9'.code) || c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code) sb.append(c.toChar())
            else sb.append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 15])
        }
        return sb.toString()
    }
}

/**
 * Sends one request and returns parsed JSON, or the plain class of what went wrong. Order of checks: the url is the connection's host
 * over https, the name resolves only to public addresses, the answer is a 2xx JSON of at most 256 KB. Redirects are never followed.
 */
object ConnectorHttp {
    const val MAX_BYTES = 256 * 1024

    fun fetch(req: Req, host: String, resolver: Resolver, transport: HttpTransport): Fetch {
        val u = try { URI(req.url) } catch (_: Exception) { return Fetch.Fail(ConnFail.ADDRESS) }
        if (u.scheme != "https" || u.rawUserInfo != null || (u.port != -1 && u.port != 443) || u.host?.lowercase() != host.lowercase()) return Fetch.Fail(ConnFail.ADDRESS)
        val addrs = try { resolver.resolve(host) } catch (_: IOException) { return Fetch.Fail(ConnFail.NO_NET) }
        if (addrs.isEmpty()) return Fetch.Fail(ConnFail.NO_NET)
        if (!ConnectorGuard.resolvedOk(addrs)) return Fetch.Fail(ConnFail.PRIVATE)
        val res = try { transport.get(req) } catch (e: Exception) { return Fetch.Fail(classify(e)) }
        res.body.use { body ->
            val s = res.status
            when {
                s in 300..399 -> return Fetch.Fail(ConnFail.UNEXPECTED)
                s == 401 || s == 403 -> return Fetch.Fail(ConnFail.AUTH)
                s == 429 -> return Fetch.Fail(ConnFail.RATE)
                s >= 500 -> return Fetch.Fail(ConnFail.SERVER)
                s !in 200..299 -> return Fetch.Fail(ConnFail.UNEXPECTED)
            }
            if (res.contentType?.contains("json", ignoreCase = true) != true) return Fetch.Fail(ConnFail.UNEXPECTED)
            val text: String? = try { readCapped(body) } catch (e: Exception) { return Fetch.Fail(classify(e)) }
            val root = if (text == null) null else parse(text)
            return if (root == null) Fetch.Fail(ConnFail.UNEXPECTED) else Fetch.Json(root)
        }
    }

    private fun classify(e: Throwable): ConnFail {
        var t: Throwable? = e
        var depth = 0
        while (t != null && depth++ < 6) {
            if (t is PrivateAddressException) return ConnFail.PRIVATE
            if (t is SocketTimeoutException) return ConnFail.SLOW
            t = t.cause
        }
        return if (e is IOException) ConnFail.NO_NET else ConnFail.UNEXPECTED
    }

    /** Reads at most [MAX_BYTES] of what arrives (after any decompression), so a lying or endless answer is cut. Null when over. */
    private fun readCapped(s: InputStream): String? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = s.read(buf)
            if (n < 0) break
            if (out.size() + n > MAX_BYTES) return null
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun parse(text: String): Any? = try {
        when (text.trimStart().firstOrNull()) { '{' -> JSONObject(text); '[' -> JSONArray(text); else -> null }
    } catch (_: Exception) { null }
}

/** Real DNS. Called every time, so an address that changed to a private one is caught. */
object SystemResolver : Resolver {
    override fun resolve(host: String): List<ByteArray> = try { InetAddress.getAllByName(host).map { it.address } } catch (e: UnknownHostException) { throw e }
}

/**
 * The phone's own HTTP client: `HttpURLConnection` (no extra library), https only, no redirects, no cache, 10 s to connect and 10 s to read,
 * and no cookies. The socket check below looks at the address the phone really connected to, so a name that changes between the check and
 * the connection cannot get through.
 */
class HttpUrlTransport : HttpTransport {
    override fun get(req: Req): RawResponse {
        val c = URL(req.url).openConnection() as HttpsURLConnection
        c.instanceFollowRedirects = false
        c.useCaches = false
        c.connectTimeout = TIMEOUT_MS
        c.readTimeout = TIMEOUT_MS
        c.requestMethod = "GET"
        c.sslSocketFactory = PublicOnlyFactory(HttpsURLConnection.getDefaultSSLSocketFactory())
        for ((k, v) in req.headers) c.setRequestProperty(k, v)
        try {
            val code = c.responseCode
            val type = c.contentType
            if (code !in 200..299) { c.disconnect(); return RawResponse(code, type, "".byteInputStream()) }
            return RawResponse(code, type, object : FilterInputStream(c.inputStream) { override fun close() { try { super.close() } finally { c.disconnect() } } })
        } catch (e: Exception) { c.disconnect(); throw e }
    }

    private companion object { const val TIMEOUT_MS = 10_000 }
}

/** Wraps the system TLS factory and refuses a socket whose peer address is not public. */
internal class PublicOnlyFactory(private val d: SSLSocketFactory) : SSLSocketFactory() {
    private fun <T : Socket> checked(s: T): T {
        val a = s.inetAddress
        if (a == null || !ConnectorGuard.isPublicAddress(a.address)) { runCatching { s.close() }; throw PrivateAddressException() }
        return s
    }
    override fun getDefaultCipherSuites(): Array<String> = d.defaultCipherSuites
    override fun getSupportedCipherSuites(): Array<String> = d.supportedCipherSuites
    override fun createSocket(s: Socket, host: String, port: Int, autoClose: Boolean): Socket { checked(s); return d.createSocket(s, host, port, autoClose) }
    override fun createSocket(host: String, port: Int): Socket = checked(d.createSocket(host, port))
    override fun createSocket(host: String, port: Int, local: InetAddress, localPort: Int): Socket = checked(d.createSocket(host, port, local, localPort))
    override fun createSocket(host: InetAddress, port: Int): Socket = checked(d.createSocket(host, port))
    override fun createSocket(host: InetAddress, port: Int, local: InetAddress, localPort: Int): Socket = checked(d.createSocket(host, port, local, localPort))
}
