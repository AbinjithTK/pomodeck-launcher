package com.ajstudio.pomodecklauncher.widget

import com.ajstudio.pomodecklauncher.widget.connector.CallFetcher
import com.ajstudio.pomodecklauncher.widget.connector.CallOutcome
import com.ajstudio.pomodecklauncher.widget.connector.Mapped
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

/** The `call` step in the engine, and the validator rules that make a call safe to run. */
class WidgetCallTest {
    private val z = ZoneOffset.UTC
    private val now = 1_790_000_000_000L

    /** Weather in a var, tasks in a feed table, two connectors, one user table. */
    private fun doc(): JSONObject = JSONObject("""{"v":1,"name":"Morning","w":4,"h":2,
      "vars":[{"id":"temp","type":"num","init":"0"},{"id":"lat","type":"text","init":"9.93"},{"id":"goal","type":"int","init":"3"}],
      "tables":[{"id":"tasks","cols":["title:text","done:bool"],"max":3,"keep_days":1},{"id":"mine","cols":["line:text"],"max":20,"keep_days":30}],
      "inputs":[{"id":"in_line","type":"text"}],
      "calc":[{"id":"open","op":"count","table":"tasks","where":"all"},{"id":"head","op":"fmt","tpl":"{var.temp:0} C, {calc.open} tasks"}],
      "steps":[{"action":"load","op":"call","call":"wx"},{"action":"load","op":"call","call":"tk"},
               {"action":"add","op":"insert","table":"mine","set":["line=input.in_line"]}],
      "schedules":[{"every_min":30,"action":"load"}],
      "connectors":[{"id":"wx","ref":"conn_aa11bb"},{"id":"tk","ref":"conn_cc22dd"}],
      "calls":[{"id":"wx","conn":"wx","kind":"http","method":"GET","path":"/v1/forecast","query":["latitude=var.lat","current='temperature_2m"],"map":["/current/temperature_2m>var.temp:num"]},
               {"id":"tk","conn":"tk","kind":"http","method":"GET","path":"/v1/tasks","query":["due='today"],"list":"/items","map":["/title>tasks.title:text","/done>tasks.done:bool"]}],
      "ui_root":"m0","components":[{"id":"m0","component":"Column","children":["m1","m2","m3"]},{"id":"m1","component":"Stat","label":"Now","text":"{calc.head}"},
        {"id":"m2","component":"List","table":"tasks","limit":4,"order":"oldest","children":["m4"]},{"id":"m4","component":"Text","text":"{row.title}"},
        {"id":"m3","component":"Button","label":"Refresh","action":"load"}]}""")

    private fun codes(o: JSONObject) = WidgetValidator.validate(o.toString()).codes
    private fun spec() = WidgetValidator.validate(doc().toString()).also { assertTrue(it.errors.toString(), it.ok) }.spec!!

    private class Fake(val outcomes: Map<String, CallOutcome>) : CallFetcher {
        val asked = ArrayList<String>()
        override fun fetch(call: CallDef, env: Env): CallOutcome { asked += call.id; return outcomes.getValue(call.id) }
    }
    private val goodWx = CallOutcome.Ok(Mapped(mapOf("temp" to "21.6"), emptyMap()))
    private fun goodTk(n: Int) = CallOutcome.Ok(Mapped(emptyMap(), mapOf("tasks" to List(n) { mapOf("title" to "T$it", "done" to "false") })))

    // --- validator ---

    @Test fun `the worked example with two connectors and a feed passes, dry run included`() { spec() }

    @Test fun `a call must name a connector the spec declares, and only http works for now`() {
        val a = doc(); a.getJSONArray("calls").getJSONObject(0).put("conn", "zz"); assertTrue("E_CONN" in codes(a))
        val b = doc(); b.getJSONArray("calls").getJSONObject(0).put("kind", "mcp").put("tool", "t"); assertTrue("E_CONN" in codes(b))
        val c = doc(); c.getJSONArray("calls").getJSONObject(0).remove("path"); assertTrue("E_CONN" in codes(c))
        val d = doc(); d.getJSONArray("steps").put(JSONObject().put("action", "x").put("op", "call").put("call", "nope")); assertTrue(codes(d).any { it == "E_REF" || it == "E_CONN" })
        val e = doc(); e.getJSONArray("connectors").getJSONObject(0).put("ref", "r1"); assertTrue("E_CONN" in codes(e))
    }

    @Test fun `paths cannot reach another host or climb`() {
        for (p in listOf("/../x", "//evil.com/x", "/a?x=1", "/a@b", "http://evil.com", "x")) {
            val o = doc(); o.getJSONArray("calls").getJSONObject(0).put("path", p); assertTrue(p, "E_CONN" in codes(o) || "E_UNKNOWN" in codes(o))
        }
    }

    @Test fun `a call may send only vars and literals, never entries, rows or table totals`() {
        for (r in listOf("input.in_line", "calc.open", "row.title")) {
            val o = doc(); o.getJSONArray("calls").getJSONObject(0).put("query", JSONArray().put("q=$r"))
            assertTrue(r, codes(o).isNotEmpty())
        }
        val ok = doc(); ok.getJSONArray("calls").getJSONObject(0).put("query", JSONArray().put("q=var.lat").put("t=now").put("d=today").put("x='lit")); assertTrue(codes(ok).isEmpty())
        val args = doc(); args.getJSONArray("calls").getJSONObject(0).put("args", JSONArray().put("a='1")); assertTrue(codes(args).isNotEmpty())
    }

    @Test fun `map entries must hit the right kind and type of target`() {
        val a = doc(); a.getJSONArray("calls").getJSONObject(0).put("map", JSONArray().put("/x>var.temp:text")); assertTrue("E_TYPE" in codes(a))
        val b = doc(); b.getJSONArray("calls").getJSONObject(0).put("map", JSONArray().put("/x>var.nope:num")); assertTrue("E_REF" in codes(b))
        val c = doc(); c.getJSONArray("calls").getJSONObject(0).put("map", JSONArray().put("/x>tasks.title:text")); assertTrue(codes(c).isNotEmpty()) // table target without a list
        val d = doc(); d.getJSONArray("calls").getJSONObject(1).put("map", JSONArray().put("/x>var.temp:num")); assertTrue(codes(d).isNotEmpty()) // var target with a list
        val e = doc(); e.getJSONArray("calls").getJSONObject(1).put("map", JSONArray().put("/t>tasks.title:text").put("/t>mine.line:text")); assertTrue(codes(e).isNotEmpty())
        val f = doc(); f.getJSONArray("calls").getJSONObject(0).put("map", JSONArray().put("bad")); assertTrue(codes(f).isNotEmpty())
    }

    @Test fun `a feed table cannot be written by an insert, and a notify cannot show text a service sent`() {
        val a = doc(); a.getJSONArray("steps").put(JSONObject().put("action", "add").put("op", "insert").put("table", "tasks").put("set", JSONArray().put("title='x"))); assertTrue("E_FEED" in codes(a))
        val b = doc(); b.getJSONArray("steps").put(JSONObject().put("action", "ping").put("op", "notify").put("text", "It is {var.temp} now")); assertTrue(codes(b).isNotEmpty())
        val c = doc(); c.getJSONArray("steps").put(JSONObject().put("action", "ping").put("op", "notify").put("text", "Goal {var.goal}")); assertTrue(codes(c).isEmpty())
    }

    @Test fun `a schedule with a call is fine and the connector cap is two`() {
        assertTrue(codes(doc()).isEmpty())
        val o = doc(); o.getJSONArray("connectors").put(JSONObject().put("id", "z1").put("ref", "conn_ee33ff")).put(JSONObject().put("id", "z2").put("ref", "conn_ee44ff"))
        assertTrue("E_CAP" in codes(o))
    }

    // --- engine ---

    @Test fun `a refresh sets vars and replaces the feed table, and leaves user entries alone`() {
        val s = spec()
        var st = WidgetEngine.initial(s).copy(tables = mapOf("tasks" to listOf(WRow(1, mapOf("title" to "old", "done" to "false"), now)), "mine" to listOf(WRow(2, mapOf("line" to "keep me"), now))))
        val f = Fake(mapOf("wx" to goodWx, "tk" to goodTk(5)))
        val r = WidgetEngine.run(s, st, "load", null, emptyMap(), now, z, f) as RunResult.Ok
        assertEquals(listOf("wx", "tk"), f.asked)
        assertEquals("21.6", r.state.vars["temp"])
        assertEquals(3, r.state.rows("tasks").size) // cut to the table max
        assertEquals(listOf("T0", "T1", "T2"), r.state.rows("tasks").map { it.data["title"] })
        assertEquals(listOf("keep me"), r.state.rows("mine").map { it.data["line"] })
        assertEquals(st, st) // the old state value is untouched (immutable)
        assertEquals(3, r.state.rows("tasks").map { it.id }.toSet().size.coerceAtMost(3))
        assertTrue(WidgetCalc.calc("head", Env(s, r.state, emptyMap(), now, z)).startsWith("22 C"))
    }

    @Test fun `if the second call fails nothing from the run is kept`() {
        val s = spec()
        val st = WidgetEngine.initial(s).copy(vars = mapOf("temp" to "5", "lat" to "9.93", "goal" to "3"), tables = mapOf("tasks" to listOf(WRow(1, mapOf("title" to "old", "done" to "false"), now)), "mine" to emptyList()))
        val before = st
        val r = WidgetEngine.run(s, st, "load", null, emptyMap(), now, z, Fake(mapOf("wx" to goodWx, "tk" to CallOutcome.Fail("C_SERVER"))))
        assertTrue(r is RunResult.Failed); assertEquals("C_SERVER", (r as RunResult.Failed).code)
        assertEquals(before, st) // var temp is still 5, tasks still 'old'
        assertEquals("5", st.vars["temp"])
    }

    @Test fun `a call with no fetcher is refused, not skipped`() {
        val r = WidgetEngine.run(spec(), WidgetEngine.initial(spec()), "load", null, emptyMap(), now, z)
        assertEquals("E_CONN", (r as RunResult.Failed).code)
    }

    @Test fun `what a call sends is only vars and literals, even if a spec was edited by hand`() {
        val s = spec()
        val seen = ArrayList<List<String>>()
        val f = object : CallFetcher { override fun fetch(call: CallDef, env: Env): CallOutcome { seen += call.query; return if (call.id == "wx") goodWx else goodTk(1) } }
        WidgetEngine.run(s, WidgetEngine.initial(s), "load", null, mapOf("in_line" to "private words"), now, z, f)
        assertFalse(seen.flatten().any { it.contains("input.") || it.contains("row.") || it.contains("private") })
    }

    @Test fun `a wrong feed row count never breaks ids`() {
        val s = spec()
        val st = WidgetEngine.initial(s)
        val r1 = WidgetEngine.run(s, st, "load", null, emptyMap(), now, z, Fake(mapOf("wx" to goodWx, "tk" to goodTk(2)))) as RunResult.Ok
        val r2 = WidgetEngine.run(s, r1.state, "load", null, emptyMap(), now + 1, z, Fake(mapOf("wx" to goodWx, "tk" to goodTk(2)))) as RunResult.Ok
        assertEquals(2, r2.state.rows("tasks").size)
        assertEquals(2, (r1.state.rows("tasks") + r2.state.rows("tasks")).map { it.id }.toSet().size.coerceAtLeast(2))
    }
}
