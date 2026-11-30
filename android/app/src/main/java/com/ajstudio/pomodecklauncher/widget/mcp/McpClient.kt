package com.ajstudio.pomodecklauncher.widget.mcp

import com.ajstudio.pomodecklauncher.widget.connector.ConnFail
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorGuard
import com.ajstudio.pomodecklauncher.widget.connector.PublicOnlyFactory
import com.ajstudio.pomodecklauncher.widget.connector.PrivateAddressException
import com.ajstudio.pomodecklauncher.widget.connector.Resolver
import org.json.JSONObject
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** One request to the server. [method] is POST or DELETE. */
class McpReq(val method: String, val url: String, val headers: Map<String, String>, val body: String?)

/** [signIn] is true when a 401 came with sign in discovery data (a login we do not do in this version). */
class McpResp(val status: Int, val contentType: String?, val sessionId: String?, val body: InputStream, val signIn: Boolean = false)

interface McpTransport { @Throws(IOException::class) fun send(req: McpReq): McpResp }

sealed class McpResult<out T> {
    class Ok<T>(val value: T) : McpResult<T>()
    class Fail(val why: ConnFail) : McpResult<Nothing>()
}

/**
 * A small MCP client over streamable HTTP with a static bearer token. One session per use: initialize, initialized, one request, then
 * a DELETE. Every request goes to the connection's one https host and is checked like an http call: the name must resolve only to public
 * addresses and the real socket is checked again by the transport. No stream is kept open, nothing is pushed to us, no redirects.
 * Server text (errors, tool text) is never shown. The token is only ever in the Authorization header.
 */
class McpClient(
    private val conn: Connection,
    private val secret: String?,
    private val resolver: Resolver,
    private val transport: McpTransport,
) {
    private class Stop(val why: ConnFail) : Exception(null, null, false, false)

    fun listTools(): McpResult<List<McpTool>> = run("tools/list", null) { r ->
        McpTools.parse(r) ?: throw Stop(ConnFail.UNEXPECTED)
    }

    /** The tool's own result object (`content`, `structuredContent`, `isError`). A server error code is [ConnFail.TOOL_ERR]. */
    fun callTool(name: String, args: JSONObject): McpResult<JSONObject> =
        run("tools/call", JSONObject().put("name", name).put("arguments", args)) { it }

    private fun <T> run(method: String, params: JSONObject?, read: (JSONObject) -> T): McpResult<T> = try {
        val url = endpoint() ?: throw Stop(ConnFail.ADDRESS)
        if (conn.auth != "none" && conn.auth != "bearer") throw Stop(ConnFail.ADDRESS)
        if (conn.auth == "bearer" && (secret.isNullOrEmpty() || secret.length > 2000 || secret.any { it.isISOControl() })) throw Stop(ConnFail.KEY)
        McpResult.Ok(session(url, method, params, read, retry = true))
    } catch (s: Stop) {
        McpResult.Fail(s.why)
    }

    private fun endpoint(): String? {
        val base = ConnectorGuard.parseBase(conn.baseUrl) ?: return null
        if (base.host != conn.host) return null
        return "https://" + base.host + base.path.ifEmpty { "/" }
    }

    private class Restart : Exception(null, null, false, false)

    private fun <T> session(url: String, method: String, params: JSONObject?, read: (JSONObject) -> T, retry: Boolean): T {
        var sid: String? = null
        try {
            val init = post(url, null, McpWire.initialize(1), 1)
            sid = init.second
            val r = init.first as? McpWire.Reply.Result ?: throw Stop(ConnFail.UNEXPECTED)
            if (r.result.optString("protocolVersion").isEmpty()) throw Stop(ConnFail.UNEXPECTED)
            post(url, sid, McpWire.notification("notifications/initialized"), null)
            val reply = post(url, sid, McpWire.request(2, method, params), 2, sessionExpiredRestarts = retry && sid != null).first
            return when (reply) {
                is McpWire.Reply.Result -> read(reply.result)
                is McpWire.Reply.Error -> throw Stop(ConnFail.TOOL_ERR)
                McpWire.Reply.Bad -> throw Stop(ConnFail.UNEXPECTED)
            }
        } catch (_: Restart) {
            return session(url, method, params, read, retry = false)
        } finally {
            if (sid != null) runCatching { send(McpReq("DELETE", url, headers(sid), null))?.body?.close() }
        }
    }

    private fun headers(sid: String?): Map<String, String> {
        val h = linkedMapOf("Accept" to "application/json, text/event-stream", "MCP-Protocol-Version" to McpWire.PROTOCOL, "User-Agent" to "PomoDeckLauncher/1.5")
        if (conn.auth == "bearer" && secret != null) h["Authorization"] = "Bearer $secret"
        if (sid != null) h["Mcp-Session-Id"] = sid
        return h
    }

    private fun send(req: McpReq): McpResp? {
        val addrs = try { resolver.resolve(conn.host) } catch (_: IOException) { throw Stop(ConnFail.NO_NET) }
        if (addrs.isEmpty()) throw Stop(ConnFail.NO_NET)
        if (!ConnectorGuard.resolvedOk(addrs)) throw Stop(ConnFail.PRIVATE)
        return try { transport.send(req) } catch (e: Exception) { throw Stop(classify(e)) }
    }

    /** Sends one JSON-RPC message. With [id] set, reads the reply to it; without, expects only a 2xx. Returns the reply and the session id. */
    private fun post(url: String, sid: String?, body: String, id: Int?, sessionExpiredRestarts: Boolean = false): Pair<McpWire.Reply, String?> {
        val h = headers(sid).toMutableMap().also { it["Content-Type"] = "application/json" }
        val res = send(McpReq("POST", url, h, body)) ?: throw Stop(ConnFail.UNEXPECTED)
        res.body.use { b ->
            val s = res.status
            when {
                s == 404 && sessionExpiredRestarts -> throw Restart()
                s in 300..399 -> throw Stop(ConnFail.UNEXPECTED)
                s == 401 && res.signIn -> throw Stop(ConnFail.SIGN_IN)
                s == 401 || s == 403 -> throw Stop(ConnFail.AUTH)
                s == 429 -> throw Stop(ConnFail.RATE)
                s >= 500 -> throw Stop(ConnFail.SERVER)
                s !in 200..299 -> throw Stop(ConnFail.UNEXPECTED)
            }
            val newSid = res.sessionId?.takeIf { it.length in 1..200 && it.all { c -> c.code in 0x21..0x7E } }
            if (id == null) return McpWire.Reply.Bad to (newSid ?: sid)
            val reply = try { McpWire.readReply(b, res.contentType, id, MAX_BYTES) } catch (e: Exception) { throw Stop(classify(e)) }
            return (reply ?: throw Stop(ConnFail.UNEXPECTED)) to (newSid ?: sid)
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

    companion object { const val MAX_BYTES = 256 * 1024 }
}

/** The phone's own client: `HttpURLConnection`, https only, no redirects, no cache, 10 s timeouts, and the same socket check as http calls. */
class HttpUrlMcpTransport : McpTransport {
    override fun send(req: McpReq): McpResp {
        val c = URL(req.url).openConnection() as HttpsURLConnection
        c.instanceFollowRedirects = false
        c.useCaches = false
        c.connectTimeout = TIMEOUT_MS
        c.readTimeout = TIMEOUT_MS
        c.requestMethod = req.method
        c.sslSocketFactory = PublicOnlyFactory(HttpsURLConnection.getDefaultSSLSocketFactory())
        for ((k, v) in req.headers) c.setRequestProperty(k, v)
        try {
            if (req.body != null) { c.doOutput = true; c.outputStream.use { it.write(req.body.toByteArray(Charsets.UTF_8)) } }
            val code = c.responseCode
            val sid = c.getHeaderField("Mcp-Session-Id")
            val signIn = code == 401 && c.getHeaderField("WWW-Authenticate")?.contains("resource_metadata", ignoreCase = true) == true
            if (code !in 200..299 || code == 202 || code == 204) { c.disconnect(); return McpResp(code, c.contentType, sid, "".byteInputStream(), signIn) }
            return McpResp(code, c.contentType, sid, object : FilterInputStream(c.inputStream) { override fun close() { try { super.close() } finally { c.disconnect() } } }, signIn)
        } catch (e: Exception) { c.disconnect(); throw e }
    }

    private companion object { const val TIMEOUT_MS = 10_000 }
}
