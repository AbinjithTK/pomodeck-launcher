package com.ajstudio.pomodecklauncher.domain

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TidyPlanTest {
    private val now = 1_800_000_000_000L
    private val day = 24L * 3600_000
    private val min = 60_000L

    private fun app(pkg: String, kind: AppKind = AppKind.VIDEO, role: AppRole = AppRole.DISTRACTION, onHome: Boolean = true,
                    dock: Boolean = false, haunted: Boolean = false, added: Long? = null, label: String = pkg) =
        TidyApp(pkg, label, kind, role, onHome, dock, haunted, added)

    private fun use(pkg: String, avgMin: Long = 70, late: Long = 0, checks: Double = 0.0, days: Int = 7, rules: Set<String> = emptySet()) =
        TidyUse(pkg, avgMin * min, avgMin * min, late * min * 7, checks, rules, days)

    private fun cfg(level: TidyLevel = TidyLevel.HAUNT, max: Int = 2, done: Int = 0, active: Int = 0, quiet: Boolean = false,
                    goals: Set<String> = emptySet()) =
        TidyConfig(level, max, goals, now, ZoneId.of("UTC"), quiet, done, active)

    private val none = TidyState(emptySet(), emptySet(), emptyMap())

    private fun plan(apps: List<TidyApp>, uses: List<TidyUse>, st: TidyState = none, c: TidyConfig = cfg()) =
        TidyPlan.plan(apps, uses.associateBy { it.pkg }, st, c)

    @Test fun `heavy video app on home is haunted`() {
        val r = plan(listOf(app("a")), listOf(use("a")))
        assertEquals(1, r.size)
        assertEquals(TidyAction.HAUNT, r[0].action)
        assertEquals(Tidy.WHY_TIME, r[0].why.rule)
    }

    @Test fun `level suggest only suggests`() {
        val r = plan(listOf(app("a")), listOf(use("a")), c = cfg(level = TidyLevel.SUGGEST))
        assertEquals(TidyAction.SUGGEST, r.single().action)
    }

    @Test fun `empty usage gives an empty plan`() {
        assertTrue(plan(listOf(app("a")), emptyList()).isEmpty())
        assertTrue(plan(emptyList(), emptyList()).isEmpty())
    }

    @Test fun `fewer than three days of data is skipped`() {
        assertTrue(plan(listOf(app("a")), listOf(use("a", days = 2))).isEmpty())
        assertEquals(1, plan(listOf(app("a")), listOf(use("a", days = 3))).size)
    }

    @Test fun `never touch set wins over a high score`() {
        val st = none.copy(never = setOf("a"))
        assertTrue(plan(listOf(app("a")), listOf(use("a", avgMin = 300)), st).isEmpty())
    }

    @Test fun `already haunted app gets no new action`() {
        val a = app("a", haunted = true)
        assertTrue(plan(listOf(a), listOf(use("a"))).isEmpty())
        assertNull(TidyPlan.nextAction(a, TidyLevel.HAUNT))
    }

    @Test fun `protected apps and launcher are never chosen`() {
        val apps = listOf(
            app("dock", dock = true), app("ess", role = AppRole.ESSENTIAL), app("foc", role = AppRole.FOCUS),
            app("msg", kind = AppKind.MESSAGES), app("work", kind = AppKind.WORK), app("tool", kind = AppKind.TOOL),
            app("com.x.launcher"), app("limited"), app("off", onHome = false),
        )
        val st = none.copy(limited = setOf("limited"))
        assertTrue(plan(apps, apps.map { use(it.pkg, avgMin = 200) }, st).isEmpty())
    }

    @Test fun `recently added to home and cooling down are skipped`() {
        val st = none.copy(coolUntil = mapOf("c" to now + 1))
        val apps = listOf(app("new", added = now - 13 * day), app("old", added = now - 15 * day), app("c"))
        val r = plan(apps, apps.map { use(it.pkg) }, st, cfg(max = 2))
        assertEquals(listOf("old"), r.map { it.pkg })
        assertTrue(plan(listOf(app("c")), listOf(use("c")), none.copy(coolUntil = mapOf("c" to now))).isNotEmpty())
    }

    @Test fun `light use is not chosen but many checks are`() {
        assertTrue(plan(listOf(app("a")), listOf(use("a", avgMin = 20))).isEmpty())
        val r = plan(listOf(app("a")), listOf(use("a", avgMin = 20, checks = 30.0, late = 20)))
        assertEquals(1, r.size)
    }

    @Test fun `daily cap and hard cap of two`() {
        val apps = listOf("a", "b", "c").map { app(it) }
        val uses = apps.map { use(it.pkg) }
        assertEquals(1, plan(apps, uses, c = cfg(max = 1)).size)
        assertEquals(2, plan(apps, uses, c = cfg(max = 5)).size)
        assertEquals(1, plan(apps, uses, c = cfg(max = 2, done = 1)).size)
        assertTrue(plan(apps, uses, c = cfg(max = 2, done = 2)).isEmpty())
        assertTrue(plan(apps, uses, c = cfg(max = 2, done = 9)).isEmpty())
    }

    @Test fun `three active tidied apps stop new ones`() {
        val apps = listOf(app("a"), app("b"))
        val uses = apps.map { use(it.pkg) }
        assertEquals(1, plan(apps, uses, c = cfg(active = 2)).size)
        assertTrue(plan(apps, uses, c = cfg(active = 3)).isEmpty())
    }

    @Test fun `quiet hours plan nothing`() {
        assertTrue(plan(listOf(app("a")), listOf(use("a")), c = cfg(quiet = true)).isEmpty())
    }

    @Test fun `ranking by score then average then package`() {
        val apps = listOf(app("b"), app("a"), app("c"))
        val uses = listOf(use("a", avgMin = 90), use("b", avgMin = 90), use("c", avgMin = 120))
        val r = plan(apps, uses, c = cfg(max = 2))
        assertEquals(listOf("c", "a"), r.map { it.pkg })
        // full tie: capped time term, same score and average, so package name decides
        val tie = plan(listOf(app("z"), app("y")), listOf(use("z", avgMin = 120), use("y", avgMin = 120)), c = cfg(max = 1))
        assertEquals("y", tie.single().pkg)
    }

    @Test fun `weaker kinds score lower and the same input gives the same output`() {
        val v = TidyPlan.score(app("v"), use("v"), emptySet())
        val s = TidyPlan.score(app("s", kind = AppKind.SHOPPING), use("s"), emptySet())
        assertTrue(v > s)
        val apps = listOf(app("a"), app("b"))
        val uses = apps.map { use(it.pkg) }
        assertEquals(plan(apps, uses), plan(apps.reversed(), uses))
    }

    @Test fun `goals raise the score and sleep doubles late night`() {
        val a = app("a")
        val u = use("a", avgMin = 40, late = 10)
        val base = TidyPlan.score(a, u, emptySet())
        assertTrue(TidyPlan.score(a, u, setOf("scroll")) > base)
        assertEquals(base, TidyPlan.score(a, u, setOf("tasks", "find")), 1e-9)
        assertTrue(TidyPlan.score(a, u, setOf("sleep")) > base)
    }

    @Test fun `why names late night when it drives the score`() {
        val r = plan(listOf(app("a")), listOf(use("a", avgMin = 20, late = 20, checks = 20.0)))
        assertEquals(Tidy.WHY_LATE, r.single().why.rule)
    }

    @Test fun `copy states only what the facts show`() {
        val time = plan(listOf(app("a", label = "Clips")), listOf(use("a", avgMin = 70))).single()
        val applied = TidyCopy.applied(time)
        assertTrue(applied.contains("I made Clips run away a little."))
        assertTrue(applied.contains("about 70 minutes a day"))
        assertTrue(applied.contains("Undo"))
        assertFalse(applied.contains("night"))
        val sug = TidyCopy.suggest(time.copy(action = TidyAction.SUGGEST))
        assertTrue(sug.contains("Want me to make Clips run away a little?"))
        assertTrue(sug.contains("a video app"))
        val late = plan(listOf(app("a", label = "Clips")), listOf(use("a", avgMin = 20, late = 20, checks = 20.0))).single()
        assertTrue(TidyCopy.applied(late).contains("20 minutes a night after bedtime"))
    }

    @Test fun `copy has no em dash arrow or banned words and handles a blank label`() {
        val c = TidyChoice("p", TidyAction.HAUNT, 1.0, TidyWhy(Tidy.WHY_CHECKS, mapOf("label" to "  ", "kind" to "OTHER", "opens" to "25")))
        for (t in listOf(TidyCopy.applied(c), TidyCopy.suggest(c), TidyCopy.forChoice(c.copy(action = TidyAction.SUGGEST)))) {
            assertFalse(t.contains("\u2014")); assertFalse(t.contains("\u2192")); assertFalse(t.contains("->"))
            assertFalse(t.contains("haunt", true)); assertFalse(t.contains("usage", true))
            assertTrue(t.contains("this app"))
            assertTrue(t.contains("about 25 times a day"))
            assertFalse(t.contains("looks like"))
        }
    }

    @Test fun `copy says nothing about a number the data lacks`() {
        val c = TidyChoice("p", TidyAction.HAUNT, 1.0, TidyWhy(Tidy.WHY_LATE, mapOf("label" to "X", "late" to "2", "min" to "0")))
        assertEquals("I made X run away a little. Undo is one tap.", TidyCopy.applied(c))
    }

    @Test fun `dry run records the plan and skips without applying`() {
        val s = InMemoryStore()
        val apps = listOf(app("a"), app("b", haunted = true))
        val uses = apps.associate { it.pkg to use(it.pkg) }
        TidyDryRun.record(s, apps, uses, none, cfg())
        assertNull(s.meta(TidyDryRun.LOG))
        s.setMeta(TidyDryRun.FLAG, "1")
        TidyDryRun.record(s, apps, uses, none, cfg())
        val log = s.meta(TidyDryRun.LOG)!!
        assertTrue(log.contains("would=haunt:a:"))
        assertTrue(log.contains("b=haunted"))
        assertEquals(1, log.lines().size)
    }

    @Test fun `dry run log keeps only the last lines`() {
        var log: String? = null
        repeat(TidyDryRun.MAX_LINES + 5) { log = TidyDryRun.append(log, "l$it") }
        val lines = log!!.lines()
        assertEquals(TidyDryRun.MAX_LINES, lines.size)
        assertEquals("l${TidyDryRun.MAX_LINES + 4}", lines.last())
        assertTrue(TidyDryRun.entry(5L, emptyList(), emptyMap()).contains("would=nothing"))
    }
}
