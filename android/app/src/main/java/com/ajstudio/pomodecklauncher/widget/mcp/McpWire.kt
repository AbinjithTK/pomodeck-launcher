package com.ajstudio.pomodecklauncher.widget.mcp

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * JSON-RPC framing for the streamable HTTP transport (protocol 2025-06-18). Pure: no network here.
 * A reply is a plain JSON body or an event stream; either way we read only the message that answers our own id.
 */
object McpWire {
    const val PROTOCOL = "2025-06-18"

    sealed class Reply {
        class Result(val result: JSONObject) : Reply()
        /** Only the code. The server's own text is never kept or shown. */
        class Error(val code: Int) : Reply()
        data object Bad : Reply()
    }

    fun request(id: Int, method: String, params: JSONObject? = null): String =
        JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", method).apply { if (params != null) put("params", params) }.toString()

    fun notification(method: String): String = JSONObject().put("jsonrpc", "2.0").put("method", method).toString()

    fun initialize(id: Int): String = request(
        id, "initialize",
        JSONObject().put("protocolVersion", PROTOCOL).put("capabilities", JSONObject())
            .put("clientInfo", JSONObject().put("name", "PomoDeckLauncher").put("version", "1.5")),
    )

    /** One JSON message. [Reply.Bad] when it is not ours: wrong id, not JSON-RPC 2.0, or neither result nor error. */
    fun parse(text: String, id: Int): Reply {
        val o = try { JSONObject(text) } catch (_: Exception) { return Reply.Bad }
        if (o.optString("jsonrpc") != "2.0" || !o.has("id") || o.opt("id") != id) return Reply.Bad
        o.optJSONObject("error")?.let { return Reply.Error(it.optInt("code", 0)) }
        return o.optJSONObject("result")?.let { Reply.Result(it) } ?: Reply.Bad
    }

    /**
     * Reads the reply to [id] from a body. Null when more than [cap] bytes arrive first (a lying or endless server).
     * An event stream is read line by line and closed at the first message that answers [id].
     */
    fun readReply(body: InputStream, contentType: String?, id: Int, cap: Int): Reply? {
        val type = contentType?.lowercase().orEmpty()
        return when {
            "text/event-stream" in type -> readEvents(body, id, cap)
            "json" in type -> readCapped(body, cap)?.let { parse(it, id) }
            else -> Reply.Bad
        }
    }

    private fun readCapped(s: InputStream, cap: Int): String? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (true) {
            val n = s.read(buf)
            if (n < 0) break
            if (out.size() + n > cap) return null
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun readEvents(s: InputStream, id: Int, cap: Int): Reply? {
        var total = 0
        val line = ByteArrayOutputStream()
        val data = StringBuilder()
        fun flush(): Reply? {
            if (data.isEmpty()) return null
            val r = parse(data.toString(), id)
            data.setLength(0)
            return if (r == Reply.Bad) null else r
        }
        while (true) {
            val b = s.read()
            if (b < 0) break
            if (++total > cap) return null
            if (b != '\n'.code) { line.write(b); continue }
            val text = line.toString(Charsets.UTF_8.name()).trimEnd('\r')
            line.reset()
            when {
                text.isEmpty() -> flush()?.let { return it }
                text.startsWith("data:") -> data.append(text.substring(5).removePrefix(" "))
            }
        }
        return flush() ?: Reply.Bad
    }
}
