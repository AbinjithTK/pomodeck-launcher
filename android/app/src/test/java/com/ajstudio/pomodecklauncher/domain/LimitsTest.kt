package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.chat.AppLimit
import com.ajstudio.pomodecklauncher.chat.Cards
import com.ajstudio.pomodecklauncher.chat.CardJson
import com.ajstudio.pomodecklauncher.chat.LimitStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LimitsTest {
    private class Limits(var list: List<AppLimit>) : LimitStore {
        override fun limits() = list
        override fun setLimit(pkg: String, minutes: Int, enabled: Boolean) { list = list.filter { it.pkg != pkg } + AppLimit(pkg, minutes, enabled) }
        override fun removeLimit(pkg: String) { list = list.filter { it.pkg != pkg } }
    }

    private val maps = "com.maps"
    private fun gate(l: AppLimit?, access: Boolean, usedMin: Int) =
        LimitGate.decide(l, access) { usedMin * MIN }

    @Test fun underLimitAllows() = assertEquals(LimitGate.Result.Allow, gate(AppLimit(maps, 30, true), true, 29))
    @Test fun overLimitPauses() = assertEquals(LimitGate.Result.Pause(31, 30), gate(AppLimit(maps, 30, true), true, 31))
    @Test fun exactlyAtLimitPauses() = assertEquals(LimitGate.Result.Pause(30, 30), gate(AppLimit(maps, 30, true), true, 30))
    @Test fun disabledAllows() = assertEquals(LimitGate.Result.Allow, gate(AppLimit(maps, 30, false), true, 99))
    @Test fun noLimitAllows() = assertEquals(LimitGate.Result.Allow, gate(null, true, 99))
    @Test fun noUsageAccessAllows() = assertEquals(LimitGate.Result.Allow, gate(AppLimit(maps, 30, true), false, 99))

    @Test fun usageIsNotReadWhenItCannotMatter() {
        var reads = 0
        LimitGate.decide(AppLimit(maps, 30, false), true) { reads++; 0L }
        LimitGate.decide(AppLimit(maps, 30, true), false) { reads++; 0L }
        assertEquals(0, reads)
    }

    @Test fun checkPicksTheRightPackage() {
        val s = Limits(listOf(AppLimit(maps, 1, true), AppLimit("com.mail", 500, true)))
        val used = mapOf(maps to 5 * MIN, "com.mail" to 5 * MIN)
        assertTrue(LimitGate.check(s, true, { used[it] ?: 0 }, maps) is LimitGate.Result.Pause)
        assertEquals(LimitGate.Result.Allow, LimitGate.check(s, true, { used[it] ?: 0 }, "com.mail"))
        assertEquals(LimitGate.Result.Allow, LimitGate.check(s, true, { used[it] ?: 0 }, "com.other"))
    }

    @Test fun checkNeverThrows() {
        val broken = object : LimitStore {
            override fun limits(): List<AppLimit> = error("db gone")
            override fun setLimit(pkg: String, minutes: Int, enabled: Boolean) {}
            override fun removeLimit(pkg: String) {}
        }
        assertEquals(LimitGate.Result.Allow, LimitGate.check(broken, true, { 0 }, maps))
        val s = Limits(listOf(AppLimit(maps, 1, true)))
        assertEquals(LimitGate.Result.Allow, LimitGate.check(s, true, { error("stats gone") }, maps))
    }

    @Test fun pauseFactLineHasTheRealNumbers() {
        val l = FactLines.of(LineKind.PAUSE, mapOf("label" to "Maps", "min" to "31", "limit" to "30"))!!
        assertTrue(l.contains("31 min of Maps") && l.contains("30") && !l.contains("?"))
    }

    // --- notifications ---

    @Test fun oneNoticePerAppPerDay() {
        val store = InMemoryStore()
        val limits = listOf(AppLimit(maps, 10, true), AppLimit("com.mail", 10, true), AppLimit("com.off", 10, false), AppLimit("com.under", 10, true))
        val used = mapOf(maps to 12 * MIN, "com.mail" to 40 * MIN, "com.off" to 99 * MIN, "com.under" to 3 * MIN)
        val first = LimitNotice.due(limits, used, store, 100)
        assertEquals(setOf(maps, "com.mail"), first.map { it.pkg }.toSet())
        assertEquals(12, first.first { it.pkg == maps }.usedMin)
        first.forEach { LimitNotice.markSent(store, it.pkg, 100) }
        assertTrue(LimitNotice.due(limits, used, store, 100).isEmpty())
        assertEquals(2, LimitNotice.due(limits, used, store, 101).size)
    }

    @Test fun noticeTextNamesTheAppButPublicTextDoesNot() {
        assertTrue(LimitCopy.noteText("Maps", 12, 10).contains("Maps"))
        assertEquals("Pomo check-in", LimitCopy.PUBLIC_NOTE)
    }

    // --- insight math ---

    @Test fun insightTodayAndWeekFromEvents() {
        val store = InMemoryStore()
        val now = at(20, 15)
        store.use(maps, at(20, 9), 30 * MIN)            // today
        store.use(maps, at(20, 13), 15 * MIN)           // today
        store.use(maps, at(18, 10), 20 * MIN)           // two days ago
        store.use(maps, at(10, 10), 60 * MIN)           // outside the 7 days
        store.use("com.mail", at(14, 10), 5 * MIN)      // 6 days ago, first day of the window
        store.use("com.old", at(13, 10), 50 * MIN)      // just outside
        val use = UsageInsight.build(Sessionizer.build(store.events(at(1, 0), now), now), now, UTC)
        assertEquals(listOf(maps, "com.mail"), use.map { it.pkg })
        val m = use.first()
        assertEquals(45 * MIN, m.todayMs)
        assertEquals(65 * MIN, m.weekMs)
        assertEquals(7, m.dayMs.size)
        assertEquals(20 * MIN, m.dayMs[4])
        assertEquals(5 * MIN, use[1].dayMs[0])
    }

    // --- the chat card ---

    @Test fun firstLimitWithoutAccessOffersUsageAccess() {
        val withAsk = CardJson.parse(Cards.limitSet("Maps", maps, 30, true, null, needsAccess = true))!!
        assertTrue(withAsk.nodes.values.any { it.component == CardJson.BUTTON && it.props.getJSONObject("action").getString("name") == Cards.OPEN_ACCESS })
        val without = CardJson.parse(Cards.limitSet("Maps", maps, 30, true, null))!!
        assertTrue(without.nodes.values.none { it.component == CardJson.BUTTON })
    }

    @Test fun screenTimeCardLinksToInsight() {
        val s = CardJson.parse(Cards.usage(emptyList(), emptyList(), null))!!
        assertTrue(s.nodes.values.any { it.component == CardJson.BUTTON && it.props.getJSONObject("action").getString("name") == Cards.OPEN_INSIGHT })
    }
}
