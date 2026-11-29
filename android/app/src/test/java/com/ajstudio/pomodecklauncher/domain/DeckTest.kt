package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

class HelpersTest {
    private val utc = ZoneId.of("UTC")
    private fun ms(z: ZoneId, y: Int, mo: Int, d: Int, h: Int, mi: Int = 0) =
        LocalDateTime.of(y, mo, d, h, mi).atZone(z).toInstant().toEpochMilli()

    private fun helper(hour: Int = 22, minute: Int = 0, days: Set<DayOfWeek> = Days.WEEKDAYS, action: HelperAction = HelperAction.SAY,
                       text: String = "goodnight", last: Long = 0, enabled: Boolean = true, pkg: String? = null) =
        Helper(1, hour, minute, days, action, text, pkg, enabled, last, 0)

    @Test fun `next fire is later today when the time is still ahead`() {
        // 2026-11-23 is a Monday.
        assertEquals(ms(utc, 2026, 11, 23, 22), Helpers.nextFire(helper(), ms(utc, 2026, 11, 23, 9), utc))
    }

    @Test fun `next fire rolls to the next allowed day`() {
        // Friday 23:00 is past 22:00, so the next weekday fire is Monday.
        assertEquals(ms(utc, 2026, 11, 30, 22), Helpers.nextFire(helper(), ms(utc, 2026, 11, 27, 23), utc))
        // Weekend only, asked on a Monday: Saturday.
        assertEquals(ms(utc, 2026, 11, 28, 22), Helpers.nextFire(helper(days = Days.WEEKEND), ms(utc, 2026, 11, 23, 9), utc))
    }

    @Test fun `exactly at the fire time moves to the next one and no days means never`() {
        assertEquals(ms(utc, 2026, 11, 24, 22), Helpers.nextFire(helper(), ms(utc, 2026, 11, 23, 22), utc))
        assertNull(Helpers.nextFire(helper(days = emptySet()), 0, utc))
    }

    @Test fun `spring forward lands just after the gap and stays on that day`() {
        val ny = ZoneId.of("America/New_York")
        // 2026-03-08 02:30 does not exist in New York.
        val h = helper(hour = 2, minute = 30, days = Days.ALL)
        val t = Helpers.nextFire(h, ms(ny, 2026, 3, 8, 0, 10), ny)!!
        assertEquals(LocalDateTime.of(2026, 3, 8, 3, 30), java.time.Instant.ofEpochMilli(t).atZone(ny).toLocalDateTime())
        // The day after is a normal 02:30.
        val n = Helpers.nextFire(h, t, ny)!!
        assertEquals(LocalDateTime.of(2026, 3, 9, 2, 30), java.time.Instant.ofEpochMilli(n).atZone(ny).toLocalDateTime())
    }

    @Test fun `fall back fires once at the first 1 30`() {
        val ny = ZoneId.of("America/New_York")
        val h = helper(hour = 1, minute = 30, days = Days.ALL)
        val first = Helpers.nextFire(h, ms(ny, 2026, 11, 1, 0, 0), ny)!!
        val second = Helpers.nextFire(h, first, ny)!!
        assertEquals(LocalDateTime.of(2026, 11, 2, 1, 30), java.time.Instant.ofEpochMilli(second).atZone(ny).toLocalDateTime())
    }

    @Test fun `a new helper does not fire for a time before it was made`() {
        val made = ms(utc, 2026, 11, 23, 23)
        assertTrue(Helpers.check(listOf(helper(last = made)), made + 60_000, utc).fire.isEmpty())
    }

    @Test fun `due after the time passes, once`() {
        val made = ms(utc, 2026, 11, 23, 9)
        val h = helper(last = made)
        val at = ms(utc, 2026, 11, 23, 22, 5)
        assertEquals(1, Helpers.check(listOf(h), at, utc).fire.size)
        // After marking it fired, the same time does not fire again.
        assertTrue(Helpers.check(listOf(h.copy(lastFired = at)), at + 1000, utc).fire.isEmpty())
    }

    @Test fun `a fire time missed by more than six hours is skipped quietly`() {
        val h = helper(last = ms(utc, 2026, 11, 23, 9))
        val due = Helpers.check(listOf(h), ms(utc, 2026, 11, 24, 15), utc)
        assertTrue(due.fire.isEmpty()); assertEquals(1, due.skip.size)
    }

    @Test fun `disabled helpers never fire and are not scheduled`() {
        val h = helper(last = 0, enabled = false)
        assertTrue(Helpers.check(listOf(h), ms(utc, 2026, 11, 23, 23), utc).fire.isEmpty())
        assertNull(Helpers.nextWake(listOf(h), 0, utc))
    }

    @Test fun `next wake is the soonest enabled helper`() {
        val a = helper(hour = 22); val b = helper(hour = 8).copy(id = 2)
        assertEquals(ms(utc, 2026, 11, 24, 8), Helpers.nextWake(listOf(a, b), ms(utc, 2026, 11, 23, 22, 30), utc))
    }

    @Test fun `rule reads as one sentence`() {
        assertEquals("At 22:00 on weekdays, Pomo will say \u201Cgoodnight\u201D.", Helpers.sentence(helper()))
        assertEquals("At 07:05 every day, Pomo will ask if Shopping can rest.",
            Helpers.sentence(helper(7, 5, Days.ALL, HelperAction.ASK_REST, "Shopping", pkg = "x.y")))
        assertEquals("on Mon, Wed", Days.label(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY)))
        assertEquals("on weekends", Days.label(Days.WEEKEND))
    }

    @Test fun `days survive the database mask`() {
        for (d in listOf(Days.ALL, Days.WEEKDAYS, Days.WEEKEND, setOf(DayOfWeek.SUNDAY), emptySet()))
            assertEquals(d, Days.fromMask(Days.toMask(d)))
    }

    @Test fun `validity needs days, a line and for rest an app`() {
        assertTrue(Helpers.valid(helper()))
        assertFalse(Helpers.valid(helper(days = emptySet())))
        assertFalse(Helpers.valid(helper(text = " ")))
        assertFalse(Helpers.valid(helper(action = HelperAction.ASK_REST, text = "Shop", pkg = null)))
    }

    @Test fun `the action set is closed to saying, showing and asking`() {
        assertEquals(setOf("SAY", "CARD", "ASK_REST"), HelperAction.entries.map { it.name }.toSet())
    }

    @Test fun `store saves, toggles, marks and clears`() {
        val s = InMemoryHelperStore()
        val id = s.save(helper().copy(id = 0))
        s.setEnabled(id, false); s.markFired(id, 5)
        assertEquals(listOf(false to 5L), s.helpers().map { it.enabled to it.lastFired })
        s.delete(id); assertTrue(s.helpers().isEmpty())
        s.save(helper().copy(id = 0)); s.clearHelpers(); assertTrue(s.helpers().isEmpty())
    }
}

class LookTest {
    @Test fun `look round trips through its map`() {
        val l = LookPrefs(IconStyle.ORIGINAL, 5, Side.LEFT, GhostMode.LEAVE, false)
        assertEquals(l, LookPrefs.from(l.toMap()::get))
    }

    @Test fun `missing or bad values fall back to defaults`() {
        assertEquals(LookPrefs(), LookPrefs.from { null })
        assertEquals(LookPrefs(), LookPrefs.from { if (it == "look.columns") "9" else "nonsense" }.copy(halloween = true))
    }

    @Test fun `turn off haunting leaves icons, columns and side alone`() {
        val l = LookPrefs(IconStyle.ORIGINAL, 5, Side.LEFT).hauntingOff()
        assertEquals(GhostMode.LEAVE, l.ghosts); assertFalse(l.halloween)
        assertEquals(5, l.columns); assertEquals(Side.LEFT, l.side); assertEquals(IconStyle.ORIGINAL, l.icons)
    }
}

class DeckDataTest {
    private fun mem() = InMemoryMemoryStore().also {
        it.setGoal("Run 5k", 1); it.add(MemKind.FACT, "Studies after 8 PM", 2); it.add(MemKind.NOTE, "Blue scarf", 3)
        it.bump(Learning.insightKey(InsightKind.LATE_NIGHT), 2.0, 4); it.bump(Learning.HAUNT_OFFER, -1.0, 5)
    }

    @Test fun `memory groups carry plain source lines`() {
        val g = MemoryView.groups(mem().all()).associateBy { it.title }
        assertEquals(listOf("Blue scarf", "Studies after 8 PM"), g.getValue("About you").rows.map { it.text })
        assertEquals("you told me", g.getValue("Your goals").rows.single().source)
        val works = g.getValue("What works").rows
        assertTrue(works.all { it.source == "learned from your week" && !it.editable })
        assertTrue(works.any { it.text == "You like late night notes" })
        assertTrue(works.any { it.text == "You skip offers to haunt an app" })
        assertTrue(g.getValue("About you").rows.all { it.editable })
    }

    @Test fun `edit changes told items only and forget removes any item`() {
        val s = mem()
        val told = s.all().first { it.kind == MemKind.FACT }
        s.update(told.id, "  Studies after 9 PM ", 10)
        assertEquals("Studies after 9 PM", s.all().first { it.id == told.id }.text)
        val learned = s.all().first { it.kind == MemKind.WORKS }
        s.update(learned.id, "hacked", 11)
        assertEquals(learned.text, s.all().first { it.id == learned.id }.text)
        s.remove(learned.id); s.remove(told.id)
        assertEquals(3, s.all().size)
    }

    @Test fun `learn switch stops learning when off`() {
        val s = InMemoryMemoryStore()
        LearnSwitch.record(false, s, "insight:LATE_NIGHT", true, 1)
        assertTrue(s.all().isEmpty())
        LearnSwitch.record(true, s, "insight:LATE_NIGHT", true, 2)
        assertEquals(1, s.all().size)
        assertTrue(LearnSwitch.isOn { null }); assertFalse(LearnSwitch.isOn { "0" })
    }

    @Test fun `delete all wipes memories, usage, haunted, dodges, insights and helpers and counts show it`() {
        val m = mem(); val u = InMemoryStore(); val h = InMemoryHelperStore()
        u.use("a", at(1, 9), 5 * MIN); u.addDodge(Dodge("a", 5, false)); u.setHaunted("a", true)
        u.saveInsights(listOf(Insight(InsightKind.LATE_NIGHT, null, 0.5, "t")), 1)
        h.save(Helper(0, 22, 0, Days.ALL, HelperAction.SAY, "hi"))
        u.setMeta("look.columns", "5")
        val before = DataCounts.of(m, u, h)
        assertEquals(DataCounts(5, 2, 1, 1, 1, 1), before)
        val t = InMemoryTaskStore(); t.create("x", listOf(NewStep(StepKind.WAIT, "w", "in:5")), 1)
        DeleteAll.run(m, u, h, t)
        assertTrue(t.tasks().isEmpty())
        assertEquals(0, DataCounts.of(m, u, h).total)
        assertEquals("5", u.meta("look.columns"))
    }

    @Test fun `privacy says goal text only for the cloud`() {
        assertTrue(PrivacyCopy.CLOUD.contains("goal text"))
        assertEquals(6, PrivacyCopy.countLines(DataCounts(1, 2, 3, 4, 5, 6)).size)
    }

    /** Point 9 of the plan review: no em dashes, arrows or "-->" in user-facing source. */
    @Test fun `source files have no em dashes or arrows`() {
        val bad = listOf('\u2014', '\u2192', '\u2190').map { it.toString() } + "-->"
        val root = File("src/main").takeIf { it.exists() } ?: File("app/src/main")
        val hits = root.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .filter { f -> val t = f.readText(); bad.any { t.contains(it) } }.map { it.name }.toList()
        assertTrue("Found in: $hits", hits.isEmpty())
    }
}
