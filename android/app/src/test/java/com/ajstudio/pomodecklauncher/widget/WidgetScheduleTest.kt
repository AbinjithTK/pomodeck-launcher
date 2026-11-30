package com.ajstudio.pomodecklauncher.widget

import com.ajstudio.pomodecklauncher.widget.connector.CallCaps
import com.ajstudio.pomodecklauncher.widget.connector.ConnFail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class WidgetScheduleTest {
    private val z = ZoneOffset.UTC
    private fun at(h: Int, m: Int, d: Int = 21) = ZonedDateTime.of(2026, 9, d, h, m, 0, 0, z).toInstant().toEpochMilli()
    private fun s(every: Int = 30, daily: String? = null, action: String = "load") = Schedule(every, daily, action)

    @Test fun `an every-minutes schedule is due once its time has passed, never before`() {
        assertTrue(WidgetSchedule.due(s(30), null, at(9, 0), z))
        assertFalse(WidgetSchedule.due(s(30), at(9, 0), at(9, 29), z))
        assertTrue(WidgetSchedule.due(s(30), at(9, 0), at(9, 30), z))
        assertTrue(WidgetSchedule.due(s(30), at(9, 0), at(9, 31), z))
    }

    @Test fun `a daily time is due after it passes and only once a day`() {
        val d = s(every = 24 * 60, daily = "07:30")
        assertFalse(WidgetSchedule.due(d, at(7, 31, 20), at(7, 0), z)) // yesterday's run held, 24h not up, and 07:30 has not come
        assertTrue(WidgetSchedule.due(d.copy(everyMin = 600), at(6, 0), at(7, 30), z)) // 07:30 passed since the last run
        assertFalse(WidgetSchedule.due(d.copy(everyMin = 600), at(7, 31), at(9, 0), z)) // already ran after 07:30
        assertTrue(WidgetSchedule.due(d.copy(everyMin = 600), at(7, 31, 20), at(7, 31), z)) // ran yesterday, 07:30 passed today
    }

    @Test fun `the background period is never under 15 minutes and follows the fastest schedule that needs the network`() {
        fun spec(vararg sc: Schedule, calls: Boolean = true) = WidgetValidator.validate(MiniSpec.json(sc.toList(), calls)).spec!!
        assertEquals(30, WidgetSchedule.periodMinutes(spec(s(30))))
        assertEquals(15, WidgetSchedule.periodMinutes(spec(s(15), s(60))))
        assertEquals(60, WidgetSchedule.periodMinutes(spec(s(60, "07:30"))))
        assertNull(WidgetSchedule.periodMinutes(spec(s(30), calls = false)))
        assertEquals(15, WidgetSchedule.clampPeriod(5))
    }

    @Test fun `the action to run is the first due schedule that holds a call`() {
        val spec = WidgetValidator.validate(MiniSpec.json(listOf(s(30)), true)).spec!!
        assertEquals("load", WidgetSchedule.dueAction(spec, null, at(9, 0), z))
        assertNull(WidgetSchedule.dueAction(spec, at(9, 0), at(9, 10), z))
        assertTrue(WidgetSchedule.hasCall(spec, "load")); assertFalse(WidgetSchedule.hasCall(spec, "nope"))
    }

    // --- caps ---

    @Test fun `caps allow up to 200 a widget, 1000 in all and one a minute per call`() {
        val now = at(9, 0)
        assertNull(CallCaps.check(0, 0, null, now))
        assertNull(CallCaps.check(199, 999, now - 61_000, now))
        assertEquals(ConnFail.CAP_DAY, CallCaps.check(200, 0, null, now))
        assertEquals(ConnFail.CAP_DAY, CallCaps.check(0, 1000, null, now))
        assertEquals(ConnFail.CAP_MIN, CallCaps.check(1, 1, now - 59_000, now))
        assertNull(CallCaps.check(1, 1, now - 60_000, now))
    }

    @Test fun `the day counter rolls over on its own and keeps one key per widget`() {
        assertEquals(0, CallCaps.count(null, "20260921")); assertEquals(0, CallCaps.count("garbage", "20260921"))
        var raw = CallCaps.bump(null, "20260921"); raw = CallCaps.bump(raw, "20260921")
        assertEquals("20260921:2", raw); assertEquals(2, CallCaps.count(raw, "20260921"))
        assertEquals(0, CallCaps.count(raw, "20260922")); assertEquals("20260922:1", CallCaps.bump(raw, "20260922"))
        assertEquals("20260921", CallCaps.day(at(23, 59), z)); assertEquals("20260922", CallCaps.day(at(0, 0, 22), z))
    }
}

/** A tiny spec with an optional call and schedules, for schedule math. */
object MiniSpec {
    fun json(sc: List<Schedule>, calls: Boolean): String {
        val schedules = sc.joinToString(",") { """{"every_min":${it.everyMin}${it.dailyAt?.let { d -> ""","daily_at":"$d"""" } ?: ""},"action":"${it.action}"}""" }
        val callPart = if (calls) """"connectors":[{"id":"c","ref":"conn_ab12cd"}],
          "calls":[{"id":"get","conn":"c","kind":"http","method":"GET","path":"/v1/x","map":["/a>var.v:num"]}],""" else ""
        val step = if (calls) """{"action":"load","op":"call","call":"get"}""" else """{"action":"load","op":"set_var","target":"v","n":"'1"}"""
        return """{"v":1,"name":"W","w":2,"h":2,"vars":[{"id":"v","type":"num","init":"0"}],$callPart
          "steps":[$step],"schedules":[$schedules],
          "ui_root":"n0","components":[{"id":"n0","component":"Column","children":["n1","n2"]},{"id":"n1","component":"Stat","label":"V","text":"{var.v}"},{"id":"n2","component":"Button","label":"Refresh","action":"load"}]}"""
    }
}
