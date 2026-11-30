package com.ajstudio.pomodecklauncher.widget.mcp

import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.TemplateId
import com.ajstudio.pomodecklauncher.widget.Templates
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetEngine
import com.ajstudio.pomodecklauncher.widget.WidgetValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class McpArgsTest {
    private val spec = WidgetValidator.validate(Templates.build(TemplateId.COUNTER)).spec!!
    private val varId = spec.vars.first().id
    private fun env(vars: Map<String, String> = emptyMap()) = Env(spec, WState(vars = WidgetEngine.initial(spec).vars + vars), emptyMap(), 1_790_000_000_000L, ZoneOffset.UTC)
    private fun tool(schema: String) = McpTool("get_x", "", schema, true)

    @Test fun `only vars, literals, now and today may be sent`() {
        assertNotNull(McpArgs.parse(listOf("city='Kochi", "n=var.$varId", "t=now", "d=today")))
        assertNull(McpArgs.parse(listOf("a=calc.total")))
        assertNull(McpArgs.parse(listOf("a=input.name")))
        assertNull(McpArgs.parse(listOf("a=row.title")))
        assertNull(McpArgs.parse(listOf("a=junk")))
    }

    @Test fun `names are plain and there are at most six`() {
        assertNull(McpArgs.parse(listOf("1a='x"))); assertNull(McpArgs.parse(listOf("a b='x"))); assertNull(McpArgs.parse(listOf("='x"))); assertNull(McpArgs.parse(listOf("novalue")))
        assertNull(McpArgs.parse((1..7).map { "a$it='x" }))
        assertNull(McpArgs.parse(listOf("a='x", "a='y")))
        assertEquals(0, McpArgs.parse(emptyList())!!.size)
    }

    @Test fun `the arguments follow the types the tool schema names`() {
        val schema = """{"type":"object","properties":{"count":{"type":"integer"},"ratio":{"type":"number"},"on":{"type":"boolean"},"name":{"type":"string"}}}"""
        val o = McpArgs.build(listOf("count='3", "ratio='1.5", "on='true", "name='Asha"), env(), tool(schema))!!
        assertEquals(3, o.getInt("count")); assertEquals(1.5, o.getDouble("ratio"), 0.0001); assertTrue(o.getBoolean("on")); assertEquals("Asha", o.getString("name"))
    }

    @Test fun `a value that does not fit the named type is refused`() {
        val schema = """{"type":"object","properties":{"count":{"type":"integer"}}}"""
        assertNull(McpArgs.build(listOf("count='many"), env(), tool(schema)))
    }

    @Test fun `a name the tool does not list is refused when the tool lists its fields`() {
        val schema = """{"type":"object","properties":{"city":{"type":"string"}}}"""
        assertNull(McpArgs.build(listOf("town='x"), env(), tool(schema)))
        assertNotNull(McpArgs.build(listOf("town='x"), env(), tool("{}")))
    }

    @Test fun `a var is read from the widget and long values are cut`() {
        val o = McpArgs.build(listOf("v=var.$varId", "t='" + "x".repeat(500)), env(mapOf(varId to "12")), null)!!
        assertEquals("12", o.getString("v")); assertEquals(McpArgs.MAX_VALUE, o.getString("t").length)
    }
}
