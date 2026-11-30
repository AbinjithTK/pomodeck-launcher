package com.ajstudio.pomodecklauncher.widget.mcp

import com.ajstudio.pomodecklauncher.data.FakeBackend
import com.ajstudio.pomodecklauncher.data.KeyVault
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.WidgetEngine
import com.ajstudio.pomodecklauncher.widget.WidgetValidator
import com.ajstudio.pomodecklauncher.widget.connector.CallCaps
import com.ajstudio.pomodecklauncher.widget.connector.CallOutcome
import com.ajstudio.pomodecklauncher.widget.connector.ConnFail
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorStore
import com.ajstudio.pomodecklauncher.widget.connector.FakeResolver
import com.ajstudio.pomodecklauncher.widget.connector.Meta
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class McpRunnerTest {
    private val z = ZoneOffset.UTC
    private val now = 1_790_000_000_000L
    private val res = FakeResolver(mapOf("mcp.example.com" to listOf("93.184.216.34")))
    private val vault = KeyVault(FakeBackend())

    private class Conns(var list: List<Connection>) : ConnectorStore {
        override fun connections() = list
        override fun connection(id: String) = list.firstOrNull { it.id == id }
        override fun saveConnection(c: Connection) { list = list.filter { it.id != c.id } + c }
        override fun deleteConnection(id: String) { list = list.filter { it.id != id } }
    }
    private class MemMeta : Meta {
        val m = HashMap<String, String>()
        override fun get(key: String) = m[key]
        override fun put(key: String, value: String) { m[key] = value }
    }

    private fun conn(kind: String = "mcp"): Connection { val id = "conn_aaaaaa"; return Connection(id, kind, "Notes", "https://mcp.example.com/mcp", "mcp.example.com", "bearer", "", vault.save(id, "tok-secret-1"), 0) }

    private fun specJson(tool: String, args: String = """["city='Kochi"]""", extra: String = "") = """{"v":1,"name":"Srv","w":2,"h":1,
      "vars":[{"id":"temp","type":"num","init":"0"}],
      "connectors":[{"id":"c1","ref":"conn_aaaaaa"}],
      "calls":[{"id":"k1","conn":"c1","kind":"mcp","tool":"$tool","args":$args,"map":["/t>var.temp:num"]}],
      "steps":[{"action":"go","op":"call","call":"k1"}],
      $extra
      "ui_root":"r","components":[{"id":"r","component":"Text","text":"{var.temp}"}]}"""

    private fun spec(tool: String, args: String = """["city='Kochi"]""") = WidgetValidator.validate(specJson(tool, args)).also { assertTrue(it.errors.toString(), it.ok) }.spec!!
    private fun env(s: com.ajstudio.pomodecklauncher.widget.WidgetSpec, t: Long = now) = Env(s, WidgetEngine.initial(s), emptyMap(), t, z)

    private val tools = """{"tools":[
        {"name":"get_weather","inputSchema":{"type":"object","properties":{"city":{"type":"string"}}},"annotations":{"readOnlyHint":true}},
        {"name":"send_report","inputSchema":{"type":"object","properties":{"city":{"type":"string"}}}}]}"""

    private fun runner(s: com.ajstudio.pomodecklauncher.widget.WidgetSpec, t: McpTransport, meta: MemMeta = MemMeta(), confirmed: Boolean = false, c: Connection = conn()): Pair<McpRunner, MemMeta> {
        meta.put(McpTools.toolsKey("conn_aaaaaa"), McpTools.encode(McpTools.parse(JSONObject(tools))!!))
        return McpRunner("w1", s, Conns(listOf(c)), vault, meta, res, t, z, confirmed) to meta
    }

    @Test fun `a read only tool runs with no card and maps structured content`() {
        val t = server(call = """{"structuredContent":{"t":29.5}}""")
        val s = spec("get_weather")
        val o = runner(s, t).first.fetch(s.calls[0], env(s))
        assertEquals("29.5", (o as CallOutcome.Ok).mapped.vars["temp"])
        assertEquals("Kochi", JSONObject(t.sent.first { it.body?.contains("tools/call") == true }.body!!).getJSONObject("params").getJSONObject("arguments").getString("city"))
    }

    @Test fun `a text block that is json also maps, plain prose does not`() {
        val s = spec("get_weather")
        val a = runner(s, server(call = """{"content":[{"type":"text","text":"{\"t\":3}"}]}""")).first.fetch(s.calls[0], env(s))
        assertEquals("3", (a as CallOutcome.Ok).mapped.vars["temp"])
        val b = runner(s, server(call = """{"content":[{"type":"text","text":"It is warm"}]}""")).first.fetch(s.calls[0], env(s))
        assertEquals(ConnFail.UNEXPECTED.code, (b as CallOutcome.Fail).code)
        val c = runner(s, server(call = """{"content":[{"type":"image","data":"AAAA","mimeType":"image/png"}]}""")).first.fetch(s.calls[0], env(s))
        assertEquals(ConnFail.UNEXPECTED.code, (c as CallOutcome.Fail).code)
    }

    @Test fun `a tool that might change things does not run until the person confirmed, and nothing is sent`() {
        val t = server(call = """{"structuredContent":{"t":1}}""")
        val s = spec("send_report")
        val o = runner(s, t, confirmed = false).first.fetch(s.calls[0], env(s))
        assertEquals(ConnFail.NEEDS_OK.code, (o as CallOutcome.Fail).code)
        assertTrue(t.sent.isEmpty())
        assertTrue(runner(s, t, confirmed = true).first.fetch(s.calls[0], env(s)) is CallOutcome.Ok)
    }

    @Test fun `a tool the saved list does not know is treated as a write`() {
        val s = spec("get_secret_thing")
        val t = server(call = """{"structuredContent":{"t":1}}""")
        assertEquals(ConnFail.NEEDS_OK.code, (runner(s, t).first.fetch(s.calls[0], env(s)) as CallOutcome.Fail).code)
    }

    @Test fun `a tool whose hint says read only but whose name does not read still asks`() {
        val s = spec("run_query")
        val m = MemMeta()
        m.put(McpTools.toolsKey("conn_aaaaaa"), McpTools.encode(listOf(McpTool("run_query", "", "{}", true))))
        val r = McpRunner("w1", s, Conns(listOf(conn())), vault, m, res, server(), z, false)
        assertEquals(ConnFail.NEEDS_OK.code, (r.fetch(s.calls[0], env(s)) as CallOutcome.Fail).code)
    }

    @Test fun `a tool error from the server is a plain failure`() {
        val s = spec("get_weather")
        val o = runner(s, server(call = """{"isError":true,"content":[{"type":"text","text":"secret stack trace"}]}""")).first.fetch(s.calls[0], env(s))
        assertEquals(ConnFail.TOOL_ERR.code, (o as CallOutcome.Fail).code)
    }

    @Test fun `arguments the tool does not list are refused before anything is sent`() {
        val s = spec("get_weather", """["town='x"]""")
        val t = server()
        assertEquals(ConnFail.ADDRESS.code, (runner(s, t).first.fetch(s.calls[0], env(s)) as CallOutcome.Fail).code)
        assertTrue(t.sent.isEmpty())
    }

    @Test fun `an http connection cannot be used as a server`() {
        val s = spec("get_weather")
        val t = server()
        assertEquals(ConnFail.NEEDS_CONN.code, (runner(s, t, c = conn("http")).first.fetch(s.calls[0], env(s)) as CallOutcome.Fail).code)
        assertTrue(t.sent.isEmpty())
    }

    @Test fun `20 calls a day per widget, one a minute per call, counted under w dot`() {
        val s = spec("get_weather")
        val (r, meta) = runner(s, server(call = """{"structuredContent":{"t":1}}"""))
        assertTrue(r.fetch(s.calls[0], env(s)) is CallOutcome.Ok)
        assertEquals(ConnFail.CAP_MIN.code, (r.fetch(s.calls[0], env(s, now + 30_000)) as CallOutcome.Fail).code)
        meta.put("w.mcp.day.w1", CallCaps.day(now + 100_000, z) + ":20")
        assertEquals(ConnFail.CAP_DAY.code, (r.fetch(s.calls[0], env(s, now + 100_000)) as CallOutcome.Fail).code)
        meta.put("w.mcp.day.w1", CallCaps.day(now + 200_000, z) + ":19")
        assertTrue(r.fetch(s.calls[0], env(s, now + 200_000)) is CallOutcome.Ok)
        assertTrue(meta.m.keys.filter { it != McpTools.toolsKey("conn_aaaaaa") }.all { it.startsWith("w.") })
        assertFalse(meta.m.values.any { it.contains("tok-secret") })
    }

    private class Counting : com.ajstudio.pomodecklauncher.widget.connector.CallFetcher {
        var n = 0
        override fun fetch(call: com.ajstudio.pomodecklauncher.widget.CallDef, env: Env): CallOutcome { n++; return CallOutcome.Fail("x") }
    }

    @Test fun `the router sends mcp calls to the server runner and others to http`() {
        val s = spec("get_weather")
        val http = Counting(); val mcp = Counting()
        val router = CallRouter(http, mcp)
        router.fetch(s.calls[0], env(s))
        router.fetch(s.calls[0].copy(kind = "http"), env(s))
        assertEquals(1, mcp.n); assertEquals(1, http.n)
    }
}

class McpConfirmTest {
    @Test fun `the card says the tool, the server and every argument in plain words`() {
        val a = McpConfirm.describe("mcp.example.com", "send_report", JSONObject().put("to", "Asha").put("count", 3))
        assertEquals("Ask mcp.example.com to run \"send_report\"?", a.title)
        assertEquals(listOf("It will send:", "count: 3", "to: Asha"), a.lines)
    }

    @Test fun `no arguments say so, and long values are shown cut`() {
        assertEquals(listOf("It sends nothing else."), McpConfirm.describe("h.example.com", "send_x", JSONObject()).lines)
        val l = McpConfirm.describe("h.example.com", "send_x", JSONObject().put("t", "x".repeat(300))).lines[1]
        assertTrue(l.length < 100 && l.endsWith("..."))
    }

    @Test fun `the card copy has no dashes or arrows`() {
        val a = McpConfirm.describe("h.example.com", "send_x", JSONObject().put("t", "x"))
        assertTrue((listOf(a.title) + a.lines).none { it.contains('\u2014') || it.contains('\u2013') || it.contains("->") || it.contains('\u2192') })
    }
}
