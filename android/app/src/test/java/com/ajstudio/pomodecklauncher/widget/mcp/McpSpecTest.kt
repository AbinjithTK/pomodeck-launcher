package com.ajstudio.pomodecklauncher.widget.mcp

import com.ajstudio.pomodecklauncher.data.FakeBackend
import com.ajstudio.pomodecklauncher.data.KeyVault
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.WidgetEngine
import com.ajstudio.pomodecklauncher.widget.WidgetPrompts
import com.ajstudio.pomodecklauncher.widget.WidgetValidator
import com.ajstudio.pomodecklauncher.widget.connector.ConnShapes
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorStore
import com.ajstudio.pomodecklauncher.widget.connector.Meta
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

private class MetaMap : Meta {
    val m = HashMap<String, String>()
    override fun get(key: String) = m[key]
    override fun put(key: String, value: String) { m[key] = value }
}

private class ConnList(var list: List<Connection>) : ConnectorStore {
    override fun connections() = list
    override fun connection(id: String) = list.firstOrNull { it.id == id }
    override fun saveConnection(c: Connection) { list = list.filter { it.id != c.id } + c }
    override fun deleteConnection(id: String) { list = list.filter { it.id != id } }
}

class McpSpecTest {
    private fun spec(call: String, steps: String = """[{"action":"go","op":"call","call":"k1"}]""", sched: String = "") = """{"v":1,"name":"Srv","w":2,"h":1,
      "vars":[{"id":"temp","type":"num","init":"0"},{"id":"nm","type":"text","init":""}],
      "connectors":[{"id":"c1","ref":"conn_aaaaaa"}],
      "calls":[$call],
      "steps":$steps,$sched
      "ui_root":"r","components":[{"id":"r","component":"Text","text":"{var.temp}"}]}"""

    private fun mcp(extra: String = "") = """{"id":"k1","conn":"c1","kind":"mcp","tool":"get_weather","args":["city='Kochi","n=var.nm"],"map":["/t>var.temp:num"]$extra}"""
    private fun codes(json: String) = WidgetValidator.validate(json).codes

    @Test fun `a good server call is a valid spec and runs in the dry run`() {
        val v = WidgetValidator.validate(spec(mcp()))
        assertTrue(v.errors.toString(), v.ok)
    }

    @Test fun `a tool name must be plain`() {
        assertTrue("E_CONN" in codes(spec(mcp().replace("get_weather", "get weather;rm"))))
        assertTrue("E_CONN" in codes(spec("""{"id":"k1","conn":"c1","kind":"mcp","args":[],"map":["/t>var.temp:num"]}""")))
    }

    @Test fun `args may only be vars and literals, with known vars`() {
        assertTrue("E_CONN" in codes(spec(mcp().replace("n=var.nm", "n=calc.x"))))
        assertTrue("E_CONN" in codes(spec(mcp().replace("n=var.nm", "n=input.x"))))
        assertTrue("E_REF" in codes(spec(mcp().replace("n=var.nm", "n=var.nope"))))
        assertTrue("E_CONN" in codes(spec(mcp().replace("city='Kochi", "city"))))
    }

    @Test fun `a server call takes no path, method or query`() {
        assertTrue("E_CONN" in codes(spec(mcp(""","path":"/x""""))))
        assertTrue("E_CONN" in codes(spec(mcp(""","query":["a='b"]"""))))
        assertTrue("E_CONN" in codes(spec(mcp(""","method":"GET""""))))
    }

    @Test fun `an unknown kind is refused and an unknown connector too`() {
        assertTrue("E_CONN" in codes(spec(mcp().replace("\"mcp\"", "\"grpc\""))))
        assertTrue("E_CONN" in codes(spec(mcp().replace("\"conn\":\"c1\"", "\"conn\":\"zz\""))))
    }

    @Test fun `a tool whose name does not read cannot be on a schedule, a reading one can`() {
        val sched = """"schedules":[{"every_min":30,"action":"go"}],"""
        assertTrue("E_SCHEDULE" in codes(spec(mcp().replace("get_weather", "send_report"), sched = sched)))
        assertTrue("E_SCHEDULE" in codes(spec(mcp().replace("get_weather", "run_it"), sched = sched)))
        assertFalse("E_SCHEDULE" in codes(spec(mcp(), sched = sched)))
    }

    @Test fun `the confirm card is made only for a tool that is not read only, with the exact arguments`() {
        val s = WidgetValidator.validate(spec(mcp().replace("get_weather", "send_report"))).spec!!
        val conn = Connection("conn_aaaaaa", "mcp", "N", "https://mcp.example.com/mcp", "mcp.example.com", "none", "", "", 0)
        val meta = MetaMap()
        val env = Env(s, WidgetEngine.initial(s).let { it.copy(vars = it.vars + ("nm" to "Asha")) }, emptyMap(), 1_790_000_000_000L, ZoneOffset.UTC)
        val pending = McpConfirm.pending(s, "go", env, ConnList(listOf(conn)), meta)
        assertEquals(1, pending.size)
        assertEquals(listOf("It will send:", "city: Kochi", "n: Asha"), pending[0].lines)
        // a read only tool in the saved list needs no card
        val r = WidgetValidator.validate(spec(mcp())).spec!!
        meta.put(McpTools.toolsKey("conn_aaaaaa"), McpTools.encode(listOf(McpTool("get_weather", "", "{}", true))))
        assertTrue(McpConfirm.pending(r, "go", env, ConnList(listOf(conn)), meta).isEmpty())
    }
}

class ConnPromptTest {
    private val key = "sk-live-TOPSECRET-123"
    private val fetched = """{"current":{"temperature":31.5,"city":"PRIVATEVALUE-Kochi","ok":true},"hourly":[{"time":"2026-11-30T10:00","t":30.1}],"token":"ZZTOKENVALUEZZ"}"""
    private val vault = KeyVault(FakeBackend())
    private fun http(): Connection { val id = "conn_ab12cd"; return Connection(id, "http", "My Bank Weather", "https://api.example.com/v1", "api.example.com", "bearer", "", vault.save(id, key), 0) }
    private fun server(): Connection { val id = "conn_cd34ef"; return Connection(id, "mcp", "Work Notes", "https://mcp.example.com/mcp", "mcp.example.com", "bearer", "", vault.save(id, "tok-MCP-SECRET"), 0) }

    private fun meta(): MetaMap {
        val m = MetaMap()
        ConnShapes.record(m, "conn_ab12cd", "/forecast", JSONObject(fetched))
        m.put(McpTools.toolsKey("conn_cd34ef"), McpTools.encode(listOf(
            McpTool("get_notes", "List the notes", """{"type":"object","properties":{"tag":{"type":"string"}}}""", true, on = true),
            McpTool("send_note", "Send a note", "{}", false, on = false),
        )))
        return m
    }

    private fun prompt(): String {
        val shapes = ConnShapes.forPrompt(listOf(http(), server()), meta())
        return WidgetPrompts.build("show the weather", 2, 2, shapes)
    }

    @Test fun `the build request names the connection, host, tested path and field names and types`() {
        val p = prompt()
        assertTrue("ref conn_ab12cd" in p && "api.example.com" in p && "/forecast" in p)
        assertTrue("/current/temperature:num" in p && "/current/city:text" in p && "/hourly:list" in p && "/hourly[]/time:text" in p)
    }

    @Test fun `the build request has no key, no label, no sealed text and no fetched value`() {
        val p = prompt()
        for (secret in listOf(key, "tok-MCP-SECRET", "PRIVATEVALUE", "31.5", "30.1", "2026-11-30T10:00", "My Bank Weather", "Work Notes", http().secretEnc, server().secretEnc, "ZZTOKENVALUEZZ"))
            assertFalse("leaked: $secret", secret in p)
        val r = WidgetPrompts.repair("show the weather", 2, 2, "{}", emptyList(), ConnShapes.forPrompt(listOf(http(), server()), meta()))
        for (secret in listOf(key, "tok-MCP-SECRET", "PRIVATEVALUE", "31.5", http().secretEnc)) assertFalse("leaked in repair: $secret", secret in r)
    }

    @Test fun `only ticked tools go, with name, description and input schema`() {
        val p = prompt()
        assertTrue("tool get_notes: List the notes" in p && "\"tag\"" in p)
        assertFalse("send_note" in p)
    }

    @Test fun `a connection with no tested path, or a server with nothing ticked, is not offered`() {
        assertTrue(ConnShapes.forPrompt(listOf(http(), server()), MetaMap()).isEmpty())
    }

    @Test fun `with no connections the request is the old one and says no calls`() {
        val p = WidgetPrompts.build("count steps", 2, 2)
        assertTrue("No connectors and no calls" in p && "Never use call or notify" in p && "Connections the person saved" !in p)
        assertEquals(p, WidgetPrompts.build("count steps", 2, 2, emptyList()))
    }

    @Test fun `with connections the rules allow calls and still forbid keys and hosts in the spec`() {
        val p = prompt()
        assertFalse("No connectors and no calls" in p)
        assertTrue("Never write a web address, key, token, host, header" in p && "Never use notify" in p && "kind\":\"mcp" in p)
    }

    @Test fun `field names are plain words only, cut to 30, at most three levels, and no values are read`() {
        val deep = JSONObject("""{"a":{"b":{"c":{"d":1}}},"bad key!":1,"n":null,"x":"v"}""")
        val f = ConnShapes.fieldsOf(deep).map { it.first }
        assertEquals(listOf("/x"), f)
        val wide = JSONObject().also { o -> for (i in 1..60) o.put("k$i", i) }
        assertEquals(ConnShapes.MAX_FIELDS, ConnShapes.fieldsOf(wide).size)
    }

    @Test fun `a path that is not allowed is not recorded`() {
        val m = MetaMap()
        ConnShapes.record(m, "conn_ab12cd", "/../x", JSONObject("{}"))
        assertTrue(m.m.isEmpty())
        for (i in 1..6) ConnShapes.record(m, "conn_ab12cd", "/p$i", JSONObject("{}"))
        assertEquals(ConnShapes.MAX_PATHS, ConnShapes.forPrompt(listOf(http()), m)[0].paths.size)
        assertEquals("/p6", ConnShapes.forPrompt(listOf(http()), m)[0].paths[0])
    }

    @Test fun `the prompt copy has no dashes or arrows in the lines added for connections`() {
        val p = prompt()
        val add = p.substring(p.indexOf("Connections the person saved"))
        assertTrue(add.none { it == '\u2014' || it == '\u2013' || it == '\u2192' })
    }
}
