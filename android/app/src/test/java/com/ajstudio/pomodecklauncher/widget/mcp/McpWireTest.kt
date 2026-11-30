package com.ajstudio.pomodecklauncher.widget.mcp

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class McpWireTest {
    @Test fun `a request is json rpc 2 with an id, a method and params`() {
        val o = JSONObject(McpWire.request(7, "tools/call", JSONObject().put("name", "get_x")))
        assertEquals("2.0", o.getString("jsonrpc")); assertEquals(7, o.getInt("id")); assertEquals("tools/call", o.getString("method"))
        assertEquals("get_x", o.getJSONObject("params").getString("name"))
    }

    @Test fun `a notification has no id`() {
        val o = JSONObject(McpWire.notification("notifications/initialized"))
        assertFalse(o.has("id")); assertEquals("notifications/initialized", o.getString("method"))
    }

    @Test fun `the initialize request names the protocol and no capabilities`() {
        val o = JSONObject(McpWire.initialize(1))
        assertEquals(McpWire.PROTOCOL, o.getJSONObject("params").getString("protocolVersion"))
        assertEquals(0, o.getJSONObject("params").getJSONObject("capabilities").length())
    }

    @Test fun `a result reply is read`() {
        val r = McpWire.parse("""{"jsonrpc":"2.0","id":2,"result":{"tools":[]}}""", 2)
        assertTrue(r is McpWire.Reply.Result)
    }

    @Test fun `an error reply keeps only its code, never the server text`() {
        val r = McpWire.parse("""{"jsonrpc":"2.0","id":2,"error":{"code":-32602,"message":"secret detail"}}""", 2)
        assertEquals(-32602, (r as McpWire.Reply.Error).code)
    }

    @Test fun `a reply with another id, bad json or no result is bad`() {
        assertEquals(McpWire.Reply.Bad, McpWire.parse("""{"jsonrpc":"2.0","id":3,"result":{}}""", 2))
        assertEquals(McpWire.Reply.Bad, McpWire.parse("not json", 2))
        assertEquals(McpWire.Reply.Bad, McpWire.parse("""{"jsonrpc":"2.0","id":2}""", 2))
        assertEquals(McpWire.Reply.Bad, McpWire.parse("""{"jsonrpc":"1.0","id":2,"result":{}}""", 2))
    }

    private fun read(body: String, type: String, id: Int = 2, cap: Int = 1000) = McpWire.readReply(ByteArrayInputStream(body.toByteArray()), type, id, cap)

    @Test fun `a plain json body is read`() {
        assertTrue(read("""{"jsonrpc":"2.0","id":2,"result":{}}""", "application/json; charset=utf-8") is McpWire.Reply.Result)
    }

    @Test fun `an event stream is read until the matching reply, skipping notes about progress and other ids`() {
        val sse = "event: message\ndata: {\"jsonrpc\":\"2.0\",\"method\":\"notifications/progress\",\"params\":{}}\n\n" +
            "data: {\"jsonrpc\":\"2.0\",\"id\":9,\"result\":{}}\n\n" +
            "event: message\ndata: {\"jsonrpc\":\"2.0\",\"id\":2,\"result\":{\"ok\":true}}\n\n" +
            "data: {\"jsonrpc\":\"2.0\",\"id\":2,\"result\":{\"ok\":false}}\n\n"
        val r = read(sse, "text/event-stream") as McpWire.Reply.Result
        assertTrue(r.result.getBoolean("ok"))
    }

    @Test fun `an event stream with no matching reply is bad`() {
        assertEquals(McpWire.Reply.Bad, read("data: {\"jsonrpc\":\"2.0\",\"method\":\"x\"}\n\n", "text/event-stream"))
    }

    @Test fun `an endless or oversized body is cut at the cap and reads as null`() {
        assertNull(read("""{"jsonrpc":"2.0","id":2,"result":{"x":"${"a".repeat(2000)}"}}""", "application/json", cap = 500))
        assertNull(McpWire.readReply(object : java.io.InputStream() { override fun read() = 'a'.code }, "text/event-stream", 2, 4096))
    }

    @Test fun `other content types are bad`() {
        assertEquals(McpWire.Reply.Bad, read("""{"jsonrpc":"2.0","id":2,"result":{}}""", "text/html"))
    }
}
