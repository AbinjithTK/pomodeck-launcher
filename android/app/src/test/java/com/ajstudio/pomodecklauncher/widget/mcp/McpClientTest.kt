package com.ajstudio.pomodecklauncher.widget.mcp

import com.ajstudio.pomodecklauncher.widget.connector.ConnFail
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.FakeResolver
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

/** A server in memory. [handle] gets each request and answers; every request is kept in [sent]. */
class FakeMcp(val handle: (McpReq, JSONObject?) -> McpResp) : McpTransport {
    val sent = ArrayList<McpReq>()
    override fun send(req: McpReq): McpResp { sent += req; return handle(req, req.body?.let { JSONObject(it) }) }
    fun methods() = sent.map { it.method + " " + (it.body?.let { b -> JSONObject(b).optString("method") } ?: "") }.map { it.trim() }
}

fun mcpJson(body: String, sid: String? = null, status: Int = 200, type: String? = "application/json") = McpResp(status, type, sid, ByteArrayInputStream(body.toByteArray()))
fun mcpEmpty(status: Int) = McpResp(status, null, null, ByteArrayInputStream(ByteArray(0)))
fun rpc(id: Int, result: String) = """{"jsonrpc":"2.0","id":$id,"result":$result}"""
const val INIT_OK = """{"protocolVersion":"2025-06-18","capabilities":{},"serverInfo":{"name":"t"}}"""

/** A normal server: [tools] answers tools/list, [call] answers tools/call. */
fun server(sid: String? = "sess-1", tools: String = """{"tools":[]}""", call: String = """{"content":[]}""") = FakeMcp { req, o ->
    when {
        req.method == "DELETE" -> mcpEmpty(200)
        o?.optString("method") == "initialize" -> mcpJson(rpc(1, INIT_OK), sid)
        o?.optString("method") == "notifications/initialized" -> mcpEmpty(202)
        o?.optString("method") == "tools/list" -> mcpJson(rpc(2, tools))
        o?.optString("method") == "tools/call" -> mcpJson(rpc(2, call))
        else -> mcpEmpty(400)
    }
}

class McpClientTest {
    private val res = FakeResolver(mapOf("mcp.example.com" to listOf("93.184.216.34"), "evil.example.com" to listOf("10.0.0.7")))
    private fun conn(auth: String = "bearer", host: String = "mcp.example.com", base: String = "https://mcp.example.com/mcp") =
        Connection("conn_aaaaaa", "mcp", "Notes", base, host, auth, "", "x", 0)
    private fun client(t: McpTransport, c: Connection = conn(), secret: String? = "tok-secret-1") = McpClient(c, secret, res, t)

    @Test fun `a session is initialize, initialized, the request, then a delete`() {
        val t = server(tools = """{"tools":[{"name":"get_a"}]}""")
        val r = client(t).listTools() as McpResult.Ok
        assertEquals(listOf("get_a"), r.value.map { it.name })
        assertEquals(listOf("POST initialize", "POST notifications/initialized", "POST tools/list", "DELETE"), t.methods())
    }

    @Test fun `the session id is kept and sent on every later request`() {
        val t = server(sid = "sess-9")
        client(t).listTools()
        assertNull(t.sent[0].headers["Mcp-Session-Id"])
        assertTrue(t.sent.drop(1).all { it.headers["Mcp-Session-Id"] == "sess-9" })
    }

    @Test fun `every request names the protocol, accepts both reply types and goes to the one address`() {
        val t = server()
        client(t).listTools()
        assertTrue(t.sent.all { it.headers["MCP-Protocol-Version"] == "2025-06-18" && it.url == "https://mcp.example.com/mcp" })
        assertTrue(t.sent.first().headers["Accept"]!!.contains("text/event-stream") && t.sent.first().headers["Accept"]!!.contains("application/json"))
    }

    @Test fun `the token is only in the authorization header`() {
        val t = server()
        client(t).listTools()
        assertTrue(t.sent.all { it.headers["Authorization"] == "Bearer tok-secret-1" })
        assertFalse(t.sent.any { it.url.contains("tok-secret") || (it.body ?: "").contains("tok-secret") })
    }

    @Test fun `a server with no token sends no authorization`() {
        val t = server()
        client(t, conn(auth = "none"), null).listTools()
        assertTrue(t.sent.none { it.headers.containsKey("Authorization") })
    }

    @Test fun `a missing token, or a key placed anywhere but the bearer header, is refused before anything is sent`() {
        val t = server()
        assertEquals(ConnFail.KEY, (client(t, secret = null).listTools() as McpResult.Fail).why)
        assertEquals(ConnFail.KEY, (client(t, secret = "a\nb").listTools() as McpResult.Fail).why)
        assertEquals(ConnFail.ADDRESS, (client(t, conn(auth = "query")).listTools() as McpResult.Fail).why)
        assertTrue(t.sent.isEmpty())
    }

    @Test fun `a name that points somewhere private is not called`() {
        val t = server()
        val c = conn(host = "evil.example.com", base = "https://evil.example.com/mcp")
        assertEquals(ConnFail.PRIVATE, (client(t, c).listTools() as McpResult.Fail).why)
        assertTrue(t.sent.isEmpty())
    }

    @Test fun `an unknown name is no connection and a base that is not the host is refused`() {
        val t = server()
        assertEquals(ConnFail.NO_NET, (client(t, conn(host = "gone.example.com", base = "https://gone.example.com")).listTools() as McpResult.Fail).why)
        assertEquals(ConnFail.ADDRESS, (client(t, conn(base = "http://mcp.example.com/mcp")).listTools() as McpResult.Fail).why)
        assertTrue(t.sent.isEmpty())
    }

    @Test fun `a reply as an event stream is read`() {
        val t = FakeMcp { req, o ->
            when {
                req.method == "DELETE" -> mcpEmpty(200)
                o?.optString("method") == "initialize" -> mcpJson(rpc(1, INIT_OK), "s")
                o?.optString("method") == "notifications/initialized" -> mcpEmpty(202)
                else -> mcpJson("event: message\ndata: " + rpc(2, """{"tools":[{"name":"list_x"}]}""") + "\n\n", null, 200, "text/event-stream")
            }
        }
        assertEquals(listOf("list_x"), ((client(t).listTools()) as McpResult.Ok).value.map { it.name })
    }

    @Test fun `a 404 on a live session starts over once, a second 404 is the end`() {
        var first = true
        val t = FakeMcp { req, o ->
            when {
                req.method == "DELETE" -> mcpEmpty(200)
                o?.optString("method") == "initialize" -> mcpJson(rpc(1, INIT_OK), "s${if (first) 1 else 2}")
                o?.optString("method") == "notifications/initialized" -> mcpEmpty(202)
                first -> { first = false; mcpEmpty(404) }
                else -> mcpJson(rpc(2, """{"tools":[{"name":"get_a"}]}"""))
            }
        }
        assertEquals(1, (client(t).listTools() as McpResult.Ok).value.size)
        assertEquals(2, t.methods().count { it == "POST initialize" })
        val always404 = FakeMcp { req, o -> if (req.method == "DELETE") mcpEmpty(200) else if (o?.optString("method") == "initialize") mcpJson(rpc(1, INIT_OK), "s") else if (o?.optString("method") == "notifications/initialized") mcpEmpty(202) else mcpEmpty(404) }
        assertEquals(ConnFail.UNEXPECTED, (client(always404).listTools() as McpResult.Fail).why)
        assertEquals(2, always404.methods().count { it == "POST initialize" })
    }

    @Test fun `status codes become plain classes`() {
        fun at(status: Int, signIn: Boolean = false) = client(FakeMcp { _, _ -> McpResp(status, null, null, ByteArrayInputStream(ByteArray(0)), signIn) }).listTools()
        assertEquals(ConnFail.AUTH, (at(401) as McpResult.Fail).why)
        assertEquals(ConnFail.SIGN_IN, (at(401, signIn = true) as McpResult.Fail).why)
        assertEquals(ConnFail.AUTH, (at(403) as McpResult.Fail).why)
        assertEquals(ConnFail.RATE, (at(429) as McpResult.Fail).why)
        assertEquals(ConnFail.SERVER, (at(503) as McpResult.Fail).why)
        assertEquals(ConnFail.UNEXPECTED, (at(302) as McpResult.Fail).why)
        assertEquals(ConnFail.UNEXPECTED, (at(418) as McpResult.Fail).why)
    }

    @Test fun `a tool error code is a tool error, with no server text kept`() {
        val t = FakeMcp { req, o ->
            when {
                req.method == "DELETE" -> mcpEmpty(200)
                o?.optString("method") == "initialize" -> mcpJson(rpc(1, INIT_OK), "s")
                o?.optString("method") == "notifications/initialized" -> mcpEmpty(202)
                else -> mcpJson("""{"jsonrpc":"2.0","id":2,"error":{"code":-32602,"message":"password is hunter2"}}""")
            }
        }
        val r = client(t).callTool("get_a", JSONObject()) as McpResult.Fail
        assertEquals(ConnFail.TOOL_ERR, r.why)
    }

    @Test fun `a network failure is no connection and a refused private socket is private`() {
        assertEquals(ConnFail.NO_NET, (client(object : McpTransport { override fun send(req: McpReq): McpResp = throw IOException("x") }).listTools() as McpResult.Fail).why)
        assertEquals(ConnFail.PRIVATE, (client(object : McpTransport { override fun send(req: McpReq): McpResp = throw IOException(com.ajstudio.pomodecklauncher.widget.connector.PrivateAddressException()) }).listTools() as McpResult.Fail).why)
        assertEquals(ConnFail.SLOW, (client(object : McpTransport { override fun send(req: McpReq): McpResp = throw java.net.SocketTimeoutException() }).listTools() as McpResult.Fail).why)
    }

    @Test fun `an initialize reply with no protocol version is not a server`() {
        val t = FakeMcp { req, o -> if (req.method == "DELETE") mcpEmpty(200) else mcpJson(rpc(1, "{}"), "s") }
        assertEquals(ConnFail.UNEXPECTED, (client(t).listTools() as McpResult.Fail).why)
    }

    @Test fun `a call sends the tool name and the arguments`() {
        val t = server(call = """{"structuredContent":{"t":4}}""")
        val r = client(t).callTool("get_weather", JSONObject().put("city", "Kochi")) as McpResult.Ok
        assertEquals(4, r.value.getJSONObject("structuredContent").getInt("t"))
        val p = JSONObject(t.sent.first { it.body?.contains("tools/call") == true }.body!!).getJSONObject("params")
        assertEquals("get_weather", p.getString("name")); assertEquals("Kochi", p.getJSONObject("arguments").getString("city"))
    }
}
