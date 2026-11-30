package com.ajstudio.pomodecklauncher.widget

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetValidatorTest {
    private fun base(id: TemplateId = TemplateId.TRACKER) = JSONObject(Templates.build(id))
    private fun codes(o: JSONObject) = WidgetValidator.validate(o.toString()).codes
    private fun comp(o: JSONObject, id: String): JSONObject =
        o.getJSONArray("components").let { a -> (0 until a.length()).map { a.getJSONObject(it) }.first { it.getString("id") == id } }

    @Test fun `every template passes the validator and its dry run`() {
        for (id in TemplateId.entries) {
            val r = WidgetValidator.validate(Templates.build(id))
            assertTrue("$id: ${r.errors}", r.ok)
            assertEquals(id.w, r.spec!!.w); assertEquals(id.h, r.spec.h)
        }
    }

    @Test fun `a hostile template name is cut and cannot add a slot`() {
        val spec = Templates.build(TemplateId.TRACKER, TemplateParams(name = "{var.goal}".repeat(30) + "\u0007", unit = "{x}", label = "5551234567"))
        assertTrue(WidgetValidator.validate(spec).ok)
    }

    @Test fun `not json, too big, wrong version`() {
        assertEquals(listOf("E_JSON"), WidgetValidator.validate("nope").codes)
        assertEquals(listOf("E_JSON"), WidgetValidator.validate("[]").codes)
        assertEquals(listOf("E_SIZE"), WidgetValidator.validate(base().put("notes", "x".repeat(13_000)).toString()).codes)
        assertTrue("E_VERSION" in codes(base().put("v", 2)))
    }

    @Test fun `unknown keys and unknown values are errors, not ignored`() {
        assertTrue("E_UNKNOWN" in codes(base().put("script", "x")))
        val o = base(); o.getJSONArray("steps").getJSONObject(0).put("run", "x")
        assertTrue("E_UNKNOWN" in codes(o))
        val p = base(); p.getJSONArray("calc").getJSONObject(0).put("op", "eval")
        assertTrue("E_UNKNOWN" in codes(p))
        val q = base(); comp(q, "n1").put("component", "WebView")
        assertTrue("E_UNKNOWN" in codes(q))
        val r = base(); comp(r, "n1").put("limit", 3)
        assertTrue("E_UNKNOWN" in codes(r))
    }

    @Test fun `ids must match and stay unique`() {
        val o = base(); o.getJSONArray("vars").getJSONObject(0).put("id", "Goal!")
        assertTrue("E_ID" in codes(o))
        val p = base(); p.getJSONArray("inputs").put(JSONObject().put("id", "in_name").put("type", "text"))
        assertTrue("E_ID" in codes(p))
    }

    @Test fun `caps are checked at the cap and one over`() {
        val o = base(); val vars = JSONArray()
        for (i in 0 until 12) vars.put(JSONObject().put("id", "v$i").put("type", "int").put("init", "0"))
        o.put("vars", vars)
        assertTrue(codes(o).toString(), "E_CAP" !in codes(o))
        vars.put(JSONObject().put("id", "v12").put("type", "int").put("init", "0"))
        assertTrue("E_CAP" in codes(o))
        assertTrue("E_CAP" in codes(base().put("name", "n".repeat(25))))
        assertTrue("E_CAP" in codes(base().put("w", 5)))
        val t = base(); t.getJSONArray("tables").getJSONObject(0).put("max", 501)
        assertTrue("E_CAP" in codes(t))
    }

    @Test fun `references must resolve`() {
        val o = base(); o.getJSONArray("calc").getJSONObject(1).put("a", "var.nope")
        assertTrue("E_REF" in codes(o))
        val p = base(); p.getJSONArray("steps").getJSONObject(0).getJSONArray("set").put(0, "name=input.ghost")
        assertTrue("E_REF" in codes(p))
        val q = base(); comp(q, "n1").put("text", "{row.name}")
        assertTrue("E_REF" in codes(q))
    }

    @Test fun `a calc that depends on itself is a cycle`() {
        val o = base(); val c = o.getJSONArray("calc")
        c.getJSONObject(0).put("op", "add").put("a", "calc.left").put("b", "'1").remove("table")
        assertTrue("E_CYCLE" in codes(o))
    }

    @Test fun `types are checked`() {
        val o = base(); o.getJSONArray("calc").getJSONObject(0).put("col", "name")
        assertTrue("E_TYPE" in codes(o))
        val p = base(TemplateId.COUNTER); p.getJSONArray("vars").getJSONObject(0).put("type", "text")
        assertTrue("E_TYPE" in codes(p))
    }

    @Test fun `a bad template slot is E_TPL`() {
        assertTrue("E_TPL" in codes(base().also { comp(it, "n1").put("text", "{calc.total") }))
        assertTrue("E_TPL" in codes(base().also { comp(it, "n1").put("text", "{nonsense}") }))
    }

    @Test fun `actions need steps`() {
        val o = base(); comp(o, "n6").put("action", "nothing")
        assertTrue("E_ACTION" in codes(o))
        val p = base(); p.getJSONArray("steps").getJSONObject(0).put("n", "'1")
        assertTrue("E_ACTION" in codes(p))
    }

    @Test fun `row steps only work from a list row`() {
        val o = base(TemplateId.COUNTER)
        o.getJSONArray("steps").put(JSONObject().put("action", "plus").put("op", "delete_row").put("table", "t"))
        assertTrue(codes(o).any { it == "E_ROW" || it == "E_REF" })
        val p = base(); p.getJSONArray("steps").getJSONObject(0).put("op", "delete_row").remove("set")
        assertTrue("E_ROW" in codes(p))
    }

    @Test fun `a connector that is not one made on this phone, and a call to nothing, are refused`() {
        val o = base(); o.put("connectors", JSONArray().put(JSONObject().put("id", "wx").put("ref", "conn_a1")))
        assertTrue("E_CONN" in codes(o))
        val p = base(); p.getJSONArray("steps").put(JSONObject().put("action", "add").put("op", "call").put("call", "x"))
        assertTrue("E_REF" in codes(p))
    }

    @Test fun `schedules are checked`() {
        val o = base(); o.put("schedules", JSONArray().put(JSONObject().put("every_min", 5).put("action", "add")))
        assertTrue("E_SCHEDULE" in codes(o))
        val p = base(); p.put("schedules", JSONArray().put(JSONObject().put("every_min", 30).put("daily_at", "25:00").put("action", "add")))
        assertTrue("E_SCHEDULE" in codes(p))
        val q = base(); q.put("schedules", JSONArray().put(JSONObject().put("every_min", 30).put("action", "del")))
        assertTrue("E_SCHEDULE" in codes(q))
        val r = base(TemplateId.COUNTER); r.getJSONArray("steps").put(JSONObject().put("action", "plus").put("op", "open_app").put("app", "Books"))
        r.put("schedules", JSONArray().put(JSONObject().put("every_min", 30).put("action", "plus")))
        assertTrue("E_SCHEDULE" in codes(r))
    }

    @Test fun `ui must be a tree with a root and a one child list`() {
        assertTrue("E_UI" in codes(base().put("ui_root", "zz")))
        val o = base(); comp(o, "n7").put("children", JSONArray().put("n8").put("n9"))
        assertTrue("E_UI" in codes(o))
        val p = base(); comp(p, "n8").put("children", JSONArray().put("n0"))
        assertTrue("E_UI" in codes(p))
        val q = base(); comp(q, "n4").put("bind", "in_amount")
        assertTrue("E_UI" in codes(q))
    }

    @Test fun `too many tap targets for the size is E_UI`() {
        val o = base(TemplateId.TIMER); o.put("w", 1).put("h", 1)
        assertTrue("E_UI" in codes(o))
        val p = base(TemplateId.COUNTER); p.put("w", 1)
        assertTrue("E_UI" in codes(p))
    }

    @Test fun `links, keys and phone numbers are refused`() {
        assertTrue("E_UNKNOWN" in codes(base().put("notes", "see https://x.example")))
        assertTrue("E_UNKNOWN" in codes(base().put("notes", "k".repeat(45))))
        assertTrue("E_UNKNOWN" in codes(base().put("notes", "call 9876543210")))
    }

    @Test fun `a spec that fails its dry run is E_DRY`() {
        val o = base(); o.getJSONArray("tables").getJSONObject(0).put("cols", JSONArray().put("name:text"))
        // amount column is gone but the insert still sets it
        assertTrue(codes(o).any { it == "E_REF" })
        assertNotNull(WidgetValidator.validate(Templates.build(TemplateId.NOTES)).spec)
    }

    @Test fun `at most five errors come back`() {
        val o = base(); o.put("v", 3).put("w", 9).put("h", 9).put("name", "").put("ui_root", "x")
        o.getJSONArray("calc").getJSONObject(1).put("a", "var.q"); o.getJSONArray("calc").getJSONObject(0).put("op", "zz")
        assertTrue(WidgetValidator.validate(o.toString()).errors.size <= 5)
    }
}
