package com.ajstudio.pomodecklauncher.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class WidgetEngineTest {
    private val z = ZoneOffset.UTC
    private val t0 = 1_790_000_000_000L // a Saturday, 2026-09-21 in UTC is not needed; only relative days matter
    private val tracker = WidgetValidator.validate(Templates.build(TemplateId.TRACKER)).spec!!
    private val counter = WidgetValidator.validate(Templates.build(TemplateId.COUNTER)).spec!!

    private fun ok(r: RunResult) = r as RunResult.Ok
    private fun add(spec: WidgetSpec, s: WState, name: String, amt: String, now: Long) =
        ok(WidgetEngine.run(spec, s, "add", null, mapOf("in_name" to name, "in_amount" to amt), now, z))
    private fun env(spec: WidgetSpec, s: WState, now: Long) = Env(spec, s, emptyMap(), now, z)

    @Test fun `calorie flow adds, totals, and deletes`() {
        var s = WidgetEngine.initial(tracker)
        val a = add(tracker, s, "Eggs", "200", t0); s = a.state
        assertEquals(listOf("in_name", "in_amount"), a.clearInputs)
        s = add(tracker, s, "Rice", "450", t0 + 1000).state
        assertEquals("650", WidgetCalc.calc("total", env(tracker, s, t0 + 2000)))
        assertEquals("1350", WidgetCalc.calc("left", env(tracker, s, t0 + 2000)))
        assertEquals("1350 kcal left", WidgetCalc.calc("line", env(tracker, s, t0 + 2000)))
        val id = s.rows("entries").first().id
        s = ok(WidgetEngine.run(tracker, s, "del", id, now = t0, zone = z)).state
        assertEquals(listOf("Rice"), s.rows("entries").map { it.data["name"] })
    }

    @Test fun `today resets on its own at midnight`() {
        var s = add(tracker, WidgetEngine.initial(tracker), "Eggs", "200", t0).state
        assertEquals("200", WidgetCalc.calc("total", env(tracker, s, t0 + 60_000)))
        assertEquals("0", WidgetCalc.calc("total", env(tracker, s, t0 + 2 * 86_400_000L)))
        assertEquals(1, s.rows("entries").size) // the entry is still there, only the day changed
    }

    @Test fun `an add with every field blank is a quiet no-op`() {
        val s = WidgetEngine.initial(tracker)
        val r = ok(WidgetEngine.run(tracker, s, "add", null, mapOf("in_name" to " ", "in_amount" to ""), t0, z))
        assertFalse(r.changed); assertEquals(s, r.state)
    }

    @Test fun `a failed run leaves the old state exactly as it was`() {
        var s = add(tracker, WidgetEngine.initial(tracker), "Eggs", "200", t0).state
        val before = s
        // a run with no steps for the action fails and returns no state at all
        assertTrue(WidgetEngine.run(tracker, s, "ghost", null, emptyMap(), t0, z) is RunResult.Failed)
        // a delete with no row fails after earlier steps would have run: nothing is returned to save
        val bad = WidgetEngine.run(tracker, s, "del", null, emptyMap(), t0, z)
        assertTrue(bad is RunResult.Failed)
        assertEquals(before, s)
    }

    @Test fun `counter plus, minus, reset`() {
        var s = WidgetEngine.initial(counter)
        repeat(3) { s = ok(WidgetEngine.run(counter, s, "plus", null, now = t0, zone = z)).state }
        s = ok(WidgetEngine.run(counter, s, "minus", null, now = t0, zone = z)).state
        assertEquals("2", s.vars["count"])
        s = ok(WidgetEngine.run(counter, s, "reset", null, now = t0, zone = z)).state
        assertEquals("0", s.vars["count"])
    }

    @Test fun `max trims the oldest on insert and keep_days prunes old rows`() {
        val small = WidgetValidator.validate(Templates.build(TemplateId.NOTES)).spec!!.let { it.copy(tables = it.tables.map { t -> t.copy(max = 3) }) }
        var s = WidgetEngine.initial(small)
        for (i in 1..5) s = ok(WidgetEngine.run(small, s, "add", null, mapOf("in_note" to "n$i"), t0 + i, z)).state
        assertEquals(listOf("n3", "n4", "n5"), s.rows("notes").sortedBy { it.at }.map { it.data["line"] })
        val later = t0 + 400 * 86_400_000L
        assertEquals(0, WidgetEngine.prune(small, s, later).rows("notes").size)
    }

    @Test fun `row actions only run with a row`() {
        val s = add(tracker, WidgetEngine.initial(tracker), "Eggs", "200", t0).state
        assertTrue(WidgetEngine.run(tracker, s, "del", s.rows("entries").first().id, now = t0, zone = z) is RunResult.Ok)
    }

    @Test fun `a run over twelve steps is refused`() {
        val many = counter.copy(steps = List(13) { counter.steps[0] })
        assertTrue(WidgetEngine.run(many, WidgetEngine.initial(many), "plus", null, now = t0, zone = z) is RunResult.Failed)
    }

    @Test fun `calc rules for empty sets and zero division`() {
        val s = WidgetEngine.initial(tracker)
        val spec = tracker.copy(calc = tracker.calc + listOf(
            CalcDef("avg1", "avg", "entries", "amount", "all"), CalcDef("z", "div", a = "'5", b = "'0"), CalcDef("p", "pct", a = "'1", b = "'4"),
            CalcDef("g", "if_gt", a = "'3", b = "'2", then = "'yes", otherwise = "'no"), CalcDef("c", "count", "entries", where = "all"),
        ))
        val e = env(spec, s, t0)
        assertEquals("0", WidgetCalc.calc("avg1", e)); assertEquals("0", WidgetCalc.calc("z", e)); assertEquals("25", WidgetCalc.calc("p", e))
        assertEquals("yes", WidgetCalc.calc("g", e)); assertEquals("0", WidgetCalc.calc("c", e))
    }

    @Test fun `week starts on Monday and last7 counts seven local days`() {
        // 2026-11-04 is a Wednesday
        val wed = java.time.LocalDate.of(2026, 11, 4).atTime(12, 0).toInstant(z).toEpochMilli()
        fun day(d: Int) = java.time.LocalDate.of(2026, 11, d).atTime(10, 0).toInstant(z).toEpochMilli()
        val rows = listOf(2, 3, 4).map { WRow(it.toLong(), mapOf("amount" to "1"), day(it)) } + WRow(9, mapOf("amount" to "1"), day(1))
        val e = Env(tracker, WState(tables = mapOf("entries" to rows)), emptyMap(), wed, z)
        assertEquals(3, WidgetCalc.filter(rows, "week", e).size) // Mon 2, Tue 3, Wed 4; Sunday 1 is last week
        assertEquals(4, WidgetCalc.filter(rows, "last7", e).size) // Oct 29 to Nov 4 holds all four
        assertEquals(1, WidgetCalc.filter(rows, "today", e).size)
    }

    @Test fun `fmt shows decimals and never the word null`() {
        val e = env(tracker, WidgetEngine.initial(tracker), t0)
        assertEquals("2000.00 and 0", WidgetCalc.fmt("{var.goal:2} and {calc.total}", e))
        assertFalse(WidgetCalc.fmt("{input.in_name}|{var.goal}", e).contains("null"))
    }

    @Test fun `edit by request keeps entries only when the shape matches`() {
        val withExtra = tracker.copy(tables = tracker.tables.map { it.copy(cols = it.cols + Col("note", VType.TEXT)) })
        val changed = tracker.copy(tables = tracker.tables.map { it.copy(cols = it.cols.map { c -> if (c.id == "amount") c.copy(type = VType.TEXT) else c }) })
        assertTrue(WidgetEngine.sameShape(tracker, withExtra))
        assertFalse(WidgetEngine.sameShape(tracker, changed))
    }
}
