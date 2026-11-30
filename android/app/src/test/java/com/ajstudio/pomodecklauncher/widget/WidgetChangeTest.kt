package com.ajstudio.pomodecklauncher.widget

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetChangeTest {
    private val tracker = Templates.build(TemplateId.TRACKER)
    private val spec = WidgetValidator.validate(tracker).spec!!
    private fun patch(text: String, s: WidgetSpec = spec) = (WidgetChange.parse(text, s) as? WidgetChange.Plan.Patch)?.let { JSONObject(it.json).getJSONArray("ops").getJSONObject(0) }

    @Test fun `bigger grows the shorter side and stops at 4 by 4`() {
        val o = patch("make it bigger")!!   // tracker is 2 by 3: the shorter side is the width
        assertEquals("set_size", o.getString("op")); assertEquals(3, o.getInt("w")); assertEquals(3, o.getInt("h"))
        val big = spec.copy(w = 4, h = 4)
        assertEquals(WidgetChange.BIGGEST, (WidgetChange.parse("bigger", big) as WidgetChange.Plan.Say).text)
    }

    @Test fun `steps never go below 1 or above 4`() {
        assertEquals(3, patch("wider")!!.getInt("w")); assertEquals(4, patch("taller")!!.getInt("h"))
        val one = spec.copy(w = 1, h = 1)
        assertTrue(WidgetChange.parse("smaller", one) is WidgetChange.Plan.Say)
        assertTrue(WidgetChange.parse("narrower", one) is WidgetChange.Plan.Say)
    }

    @Test fun `two by three and rename`() {
        val s = patch("make it 3x2")!!; assertEquals(3, s.getInt("w")); assertEquals(2, s.getInt("h"))
        assertEquals("Meal Log", patch("Call it Meal Log")!!.getString("name"))
    }

    @Test fun `goal changes only when exactly one value matches`() {
        val o = patch("change the goal to 2500")!!
        assertEquals("set_var_init", o.getString("op")); assertEquals("goal", o.getString("id")); assertEquals("2500", o.getString("init"))
        val two = WidgetValidator.validate(JSONObject(tracker).also { j ->
            j.getJSONArray("vars").put(JSONObject().put("id", "goal2").put("type", "int").put("init", "5"))
        }.toString()).spec!!
        assertNull(WidgetChange.parse("change the goal to 2500", two))
        assertNull(WidgetChange.parse("change the colour to 5", spec))
    }

    @Test fun `remove needs exactly one match`() {
        val o = patch("remove the progress")!!
        assertEquals("remove_component", o.getString("op")); assertEquals("n2", o.getString("id"))
        assertNull(WidgetChange.parse("remove the text", spec))        // two Text pieces in the row template or none: never guess
        assertNull(WidgetChange.parse("remove the banana", spec))
    }

    @Test fun `undo and unknown words`() {
        assertTrue(WidgetChange.parse("undo that", spec) is WidgetChange.Plan.Back)
        assertNull(WidgetChange.parse("add a weekly total", spec))
        assertTrue(WidgetChange.looksLikeChange("add a weekly total"))
        assertFalse(WidgetChange.looksLikeChange("what time is it"))
    }

    // --- lane C ---
    private fun reply(vararg texts: String): suspend (String) -> ModelReply { var i = 0; return { ModelReply(texts[minOf(i++, texts.lastIndex)]) } }
    private val good = """{"v":1,"ops":[{"op":"add_calc","calc":{"id":"wk","op":"sum","table":"entries","col":"amount","where":"week"}},{"op":"add_component","parent":"root","comp":{"id":"wk_stat","component":"Stat","label":"This week","text":"{calc.wk} kcal"}}]}"""

    @Test fun `a good patch applies, a fenced one too`() = runBlocking {
        assertTrue(WidgetChange.run("add a weekly total", tracker, reply(good)) is WidgetChange.Out.Ok)
        assertTrue(WidgetChange.run("add a weekly total", tracker, reply("```json\n$good\n```")) is WidgetChange.Out.Ok)
    }

    @Test fun `one repair, then invalid`() = runBlocking {
        val bad = """{"v":1,"ops":[{"op":"add_calc","calc":{"id":"total","op":"count","table":"entries"}}]}"""
        assertTrue(WidgetChange.run("x", tracker, reply(bad, good)) is WidgetChange.Out.Ok)
        val bad2 = """{"v":1,"ops":[{"op":"rename","name":""}]}"""
        assertEquals(WidgetChange.Out.Invalid, WidgetChange.run("x", tracker, reply(bad, bad2)))
        var calls = 0
        WidgetChange.run("x", tracker, { calls++; ModelReply(bad) })
        assertEquals("same error twice stops early", 2, calls)
    }

    @Test fun `empty ops means cannot, a failure passes through`() = runBlocking {
        assertEquals(WidgetChange.Out.Cannot, WidgetChange.run("x", tracker, reply("""{"v":1,"ops":[]}""")))
        val f = WidgetChange.run("x", tracker, { ModelReply("", BuildFail.TIMEOUT) }) as WidgetChange.Out.Failed
        assertEquals(BuildFail.TIMEOUT, f.why)
    }

    @Test fun `the change prompt holds the request and the layout and nothing from the entries`() {
        val canary = "CANARY-ENTRY-9931"
        val state = WState(mapOf("goal" to "2000"), mapOf("entries" to listOf(WRow(1, mapOf("name" to canary, "amount" to "5"), 1))))
        val p = WidgetPrompts.change("add a weekly total \u0007", tracker)
        assertTrue(p.contains("add a weekly total")); assertTrue(p.contains("\"entries\"")); assertFalse(p.contains(canary)); assertFalse(p.contains("\u0007"))
        assertTrue(state.rows("entries").isNotEmpty())
        assertTrue(p.toByteArray().size < 12 * 1024)
    }
}

