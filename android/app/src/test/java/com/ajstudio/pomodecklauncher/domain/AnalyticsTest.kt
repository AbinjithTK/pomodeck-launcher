package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnalyticsTest {
    @Test fun `session across midnight is split, open counts on the start day`() {
        val d = Analytics.daily(listOf(Session("a", at(28, 23, 30), at(29, 0, 30))), UTC)
        assertEquals(2, d.size)
        assertEquals(AppDay(LocalDate.of(2026, 11, 28), "a", 30 * MIN, 1, 0), d[0])
        assertEquals(AppDay(LocalDate.of(2026, 11, 29), "a", 30 * MIN, 0, 0), d[1])
    }

    @Test fun `opens under a minute are checks`() {
        val d = Analytics.daily(listOf(
            Session("a", at(29, 9), at(29, 9, 0, 20)),
            Session("a", at(29, 10), at(29, 10, 5)),
        ), UTC).single()
        assertEquals(2, d.opens)
        assertEquals(1, d.checks)
    }

    @Test fun `hourly splits at hour boundaries and filters apps`() {
        val h = Analytics.hourly(listOf(
            Session("a", at(29, 9, 50), at(29, 10, 20)),
            Session("b", at(29, 9, 0), at(29, 9, 30)),
        ), UTC) { it == "a" }
        assertEquals(10 * MIN, h[9])
        assertEquals(20 * MIN, h[10])
        assertEquals(30 * MIN, h.sum())
    }

    @Test fun `bursts find rapid repeated opens`() {
        val s = (0 until 5).map { Session("a", at(29, 9, it * 2), at(29, 9, it * 2, 10)) } +
            Session("a", at(29, 15), at(29, 15, 1))
        assertEquals(listOf("a" to 5), Analytics.bursts(s))
    }

    @Test fun `late night wraps past midnight`() {
        val s = listOf(Session("a", at(28, 23, 30), at(29, 0, 30)), Session("a", at(29, 12), at(29, 13)))
        assertEquals(HOUR, Analytics.lateNightMs(s, UTC, 23, 6))
    }

    @Test fun `role model prefers user choice over category`() {
        val r = RoleModel(mapOf("v" to "video", "n" to "productivity"), mapOf("v" to AppRole.FOCUS), setOf("p"))
        assertEquals(AppRole.FOCUS, r.role("v"))
        assertEquals(AppRole.FOCUS, r.role("n"))
        assertEquals(AppRole.ESSENTIAL, r.role("p"))
        assertTrue(r.role("x") == AppRole.NEUTRAL)
    }
}
