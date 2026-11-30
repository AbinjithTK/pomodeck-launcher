package com.ajstudio.pomodecklauncher.widget.mcp

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class McpToolsTest {
    private val list = """{"tools":[
        {"name":"get_weather","description":"Read the weather","inputSchema":{"type":"object","properties":{"city":{"type":"string"}}},"annotations":{"readOnlyHint":true}},
        {"name":"send_message","description":"Send a message","inputSchema":{"type":"object","properties":{"text":{"type":"string"}}}},
        {"name":"bad name!","description":"x","inputSchema":{}},
        {"name":"list_notes","inputSchema":{"type":"object"},"annotations":{"readOnlyHint":"true"}}
    ],"nextCursor":"abc"}"""

    @Test fun `tools list is parsed, bad names are dropped and the hint must be a real true`() {
        val t = McpTools.parse(JSONObject(list))!!
        assertEquals(listOf("get_weather", "send_message", "list_notes"), t.map { it.name })
        assertTrue(t[0].readOnlyHint); assertFalse(t[1].readOnlyHint); assertFalse("the text 'true' is not a hint", t[2].readOnlyHint)
        assertEquals("Read the weather", t[0].description)
        assertTrue(JSONObject(t[0].schema).getJSONObject("properties").has("city"))
    }

    @Test fun `a short output schema is kept so the model knows where the answer sits, a long one is dropped`() {
        val ok = McpTools.parse(JSONObject("""{"tools":[{"name":"get_a","outputSchema":{"type":"object","properties":{"result":{"type":"string"}}}}]}"""))!![0]
        assertTrue(ok.output.contains("result"))
        assertEquals(ok.output, McpTools.decode(McpTools.encode(listOf(ok)))[0].output)
        val big = JSONObject().put("tools", org.json.JSONArray().put(JSONObject().put("name", "get_b").put("outputSchema", JSONObject().put("blob", "z".repeat(3000)))))
        assertEquals("", McpTools.parse(big)!![0].output)
    }

    @Test fun `a reply with no tools list is null`() {
        assertNull(McpTools.parse(JSONObject("""{"x":1}""")))
    }

    @Test fun `at most 50 tools, short descriptions without control marks, and an oversized schema is replaced`() {
        val many = (1..80).joinToString(",") { """{"name":"t$it","description":"d"}""" }
        assertEquals(50, McpTools.parse(JSONObject("""{"tools":[$many]}"""))!!.size)
        val d = "a\u202Eb\nc" + "x".repeat(500)
        val t = McpTools.parse(JSONObject(JSONObject().put("tools", org.json.JSONArray().put(JSONObject().put("name", "get_a").put("description", d)
            .put("inputSchema", JSONObject().put("blob", "y".repeat(5000))))).toString()))!![0]
        assertTrue(t.description.length <= 200); assertFalse(t.description.any { it == '\u202E' || it == '\n' })
        assertTrue(t.schema.length <= McpTools.MAX_SCHEMA)
        assertNotNull(JSONObject(t.schema))
    }

    @Test fun `saved tools round trip, including which ones are on`() {
        val t = McpTools.parse(JSONObject(list))!!.mapIndexed { i, x -> McpTool(x.name, x.description, x.schema, x.readOnlyHint, on = i == 0) }
        val back = McpTools.decode(McpTools.encode(t))
        assertEquals(t.map { it.name }, back.map { it.name }); assertEquals(listOf(true, false, false), back.map { it.on })
        assertEquals(t[0].schema, back[0].schema); assertTrue(McpTools.decode(null).isEmpty()); assertTrue(McpTools.decode("junk").isEmpty())
    }

    @Test fun `only a hint of true and a reading name make a tool read only`() {
        fun tool(n: String, h: Boolean) = McpTool(n, "", "{}", h)
        assertTrue(McpPolicy.readOnly(tool("get_weather", true)))
        assertTrue(McpPolicy.readOnly(tool("searchNotes", true)))
        assertFalse("hint missing", McpPolicy.readOnly(tool("get_weather", false)))
        assertFalse("name does not read", McpPolicy.readOnly(tool("run_report", true)))
        assertFalse(McpPolicy.readOnly(tool("get_and_delete", true)))
        assertFalse(McpPolicy.readOnly(tool("getAndDelete", true)))
        assertFalse(McpPolicy.readOnly(tool("list_then_send", true)))
        assertFalse(McpPolicy.readOnly(tool("sync_all", true)))
        assertFalse("unknown tool", McpPolicy.readOnly(null))
    }

    @Test fun `anything that is not read only asks first`() {
        assertTrue(McpPolicy.needsConfirm(McpTool("send_message", "", "{}", false)))
        assertTrue(McpPolicy.needsConfirm(null))
        assertFalse(McpPolicy.needsConfirm(McpTool("get_weather", "", "{}", true)))
    }

    @Test fun `a name that looks like a read can be scheduled, one that does not cannot`() {
        assertTrue(McpPolicy.nameLooksRead("fetch_rates")); assertFalse(McpPolicy.nameLooksRead("create_note")); assertFalse(McpPolicy.nameLooksRead("post_x"))
    }
}
