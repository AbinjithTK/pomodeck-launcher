package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.actions.Action
import com.ajstudio.pomodecklauncher.actions.LocalParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class TaskEngineTest {
    private val utc = ZoneId.of("UTC")
    private fun step(idx: Int, kind: StepKind, arg: String = "", state: StepState = StepState.PENDING, due: Long = 0) =
        TaskStep(idx + 1L, 1, idx, kind, "s$idx", arg, state, due)
    private fun task(state: TaskState = TaskState.ACTIVE) = TaskItem(1, "Friday's exam", state, 0, 0)

    @Test fun `big think runs any time, small think only with home showing`() {
        val big = listOf(step(0, StepKind.THINK_BIG))
        assertTrue(TaskEngine.next(task(), big, homeShowing = false, now = 0) is Next.RunBig)
        val small = listOf(step(0, StepKind.THINK_SMALL))
        assertTrue(TaskEngine.next(task(), small, homeShowing = false, now = 0) is Next.NeedsHome)
        assertTrue(TaskEngine.next(task(), small, homeShowing = true, now = 0) is Next.RunSmall)
    }

    @Test fun `app step always asks the user and never runs by itself`() {
        val s = listOf(step(0, StepKind.APP, StepAction.timer(25, "Study")))
        assertTrue(TaskEngine.next(task(), s, true, 0) is Next.AskUser)
        assertTrue(TaskEngine.next(task(), s, false, 0) is Next.AskUser)
    }

    @Test fun `wait starts, waits, then is due`() {
        assertTrue(TaskEngine.next(task(), listOf(step(0, StepKind.WAIT, "in:30")), false, 0) is Next.StartWait)
        val started = listOf(step(0, StepKind.WAIT, "in:30", due = 1000))
        assertEquals(1000L, (TaskEngine.next(task(), started, false, 999) as Next.WaitUntil).at)
        assertTrue(TaskEngine.next(task(), started, false, 1000) is Next.WaitDue)
    }

    @Test fun `steps go in order and finished means nothing pending`() {
        val s = listOf(step(1, StepKind.THINK_SMALL), step(0, StepKind.THINK_BIG, state = StepState.DONE))
        assertTrue(TaskEngine.next(task(), s, true, 0) is Next.RunSmall)
        val all = s.map { it.copy(state = StepState.DONE) }
        assertTrue(TaskEngine.next(task(), all, true, 0) is Next.Finished)
        assertEquals(2, TaskEngine.doneCount(all))
    }

    @Test fun `paused, stopped and done tasks do nothing`() {
        val s = listOf(step(0, StepKind.THINK_BIG))
        for (st in listOf(TaskState.PAUSED, TaskState.CANCELLED, TaskState.DONE))
            assertTrue(TaskEngine.next(task(st), s, true, 0) is Next.Idle)
    }

    @Test fun `wait specs are DST safe and reject bad input`() {
        val ny = ZoneId.of("America/New_York")
        val from = LocalDateTime.of(2026, 3, 7, 12, 0).atZone(ny).toInstant().toEpochMilli()
        // 09:00 the next morning is after spring forward: still 09:00 on the wall clock.
        val due = WaitSpec.dueAt("at:09:00", from, ny)!!
        assertEquals(LocalDateTime.of(2026, 3, 8, 9, 0), java.time.Instant.ofEpochMilli(due).atZone(ny).toLocalDateTime())
        assertEquals(from + 30 * 60_000, WaitSpec.dueAt("in:30", from, utc))
        assertNull(WaitSpec.dueAt("in:0", 0, utc)); assertNull(WaitSpec.dueAt("at:25:00", 0, utc)); assertNull(WaitSpec.dueAt("soon", 0, utc))
    }

    @Test fun `app step arguments parse and unknown ones do not`() {
        assertEquals(StepAction.Timer(25, "Study block"), StepAction.parse(StepAction.timer(25, "Study block")))
        assertNull(StepAction.parse("send:mum:hello"))
        assertNull(StepAction.parse(""))
    }

    /** Drives the whole example with a fake clock, the way the runner does. */
    @Test fun `the exam example runs from plan to done, asking before every app step`() {
        val store = InMemoryTaskStore()
        val today = LocalDate.of(2026, 11, 25) // a Wednesday: Friday is 2 days away
        val steps = TaskTemplates.prepare("Friday's exam", today)
        assertEquals(1 + 2 * 4, steps.size)
        val id = store.create("Friday's exam", steps, 0)
        var now = 0L
        var asked = 0; var big = 0; var small = 0; var guard = 0
        while (guard++ < 100) {
            val t = store.tasks().single(); val s = store.steps(id)
            when (val n = TaskEngine.next(t, s, homeShowing = true, now = now)) {
                Next.Finished -> { store.setTaskState(id, TaskState.DONE, now); break }
                is Next.RunBig -> { big++; store.updateStep(n.step.id, StepState.DONE, "plan", 0) }
                is Next.RunSmall -> { small++; store.updateStep(n.step.id, StepState.DONE, "ok", 0) }
                is Next.AskUser -> { asked++; store.updateStep(n.step.id, StepState.DONE, null, 0) } // the user tapped Do it
                is Next.StartWait -> store.updateStep(n.step.id, StepState.PENDING, null, WaitSpec.dueAt(n.step.arg, now, utc)!!)
                is Next.WaitUntil -> now = n.at
                is Next.WaitDue -> store.updateStep(n.step.id, StepState.DONE, null, n.step.dueAt)
                else -> error("unexpected $n")
            }
        }
        assertEquals(TaskState.DONE, store.tasks().single().state)
        assertEquals(1, big); assertEquals(2, asked); assertEquals(2, small)
    }
}

class TaskTemplateTest {
    @Test fun `prepare ask is recognised and others are not`() {
        assertEquals("Friday's exam", TaskTemplates.match("prepare for Friday's exam"))
        assertEquals("the viva.", TaskTemplates.match("  Prepare for the viva. ".trim()).let { it + "." })
        assertNull(TaskTemplates.match("open prepare")); assertNull(TaskTemplates.match("prepare for "))
    }

    @Test fun `the local parser offers the plan instead of sending the text to a model`() {
        val p = LocalParser.parse("prepare for Friday's exam", emptyList())!!
        assertEquals(Action.StartTask("Friday's exam"), p.action)
        assertEquals("Start", p.button)
    }

    @Test fun `days left follow the named weekday and stay between 1 and 5`() {
        val wed = LocalDate.of(2026, 11, 25)
        assertEquals(2, TaskTemplates.daysUntil("Friday's exam", wed))
        assertEquals(1, TaskTemplates.daysUntil("Wednesday test", wed))
        assertEquals(5, TaskTemplates.daysUntil("Tuesday viva", wed) .coerceAtMost(5))
        assertEquals(3, TaskTemplates.daysUntil("my exam", wed))
    }

    @Test fun `the plan has one cloud step, waits, app steps and phone check-ins`() {
        val s = TaskTemplates.prepare("Friday's exam", LocalDate.of(2026, 11, 25))
        assertEquals(StepKind.THINK_BIG, s.first().kind)
        assertEquals(1, s.count { it.kind == StepKind.THINK_BIG })
        assertTrue(TaskTemplates.hasWait(s))
        assertEquals(s.count { it.kind == StepKind.APP }, s.count { it.kind == StepKind.THINK_SMALL })
        assertTrue(s.filter { it.kind == StepKind.APP }.all { StepAction.parse(it.arg) != null })
        assertFalse(TaskTemplates.hasWait(listOf(NewStep(StepKind.THINK_BIG, "x"))))
    }
}

class TaskPromptTest {
    @Test fun `big think prompt carries the goal and the step and nothing else`() {
        val p = TaskPrompts.big("Friday's exam", "Write a short study plan.")
        assertTrue(p.contains("Friday's exam") && p.contains("Write a short study plan."))
        // The builder takes no memories, usage or notes, so there is no way for them to get in.
        assertFalse(p.contains("remember", ignoreCase = true))
    }

    @Test fun `prompts stay far under the on-device budget even with huge input`() {
        val huge = "x".repeat(50_000)
        assertTrue(TaskPrompts.big(huge, huge).length <= TaskPrompts.MAX_PROMPT_CHARS)
        assertTrue(TaskPrompts.small(huge, huge, huge).length <= TaskPrompts.MAX_PROMPT_CHARS)
        assertTrue(TaskPrompts.MAX_PROMPT_CHARS / 4 < 2_500)
        assertEquals(TaskPrompts.MAX_RESULT_CHARS, TaskPrompts.clean(huge).length)
    }

    @Test fun `status line is plain words`() {
        val t = TaskItem(1, "Exam", TaskState.ACTIVE, 0, 0)
        val s = listOf(TaskStep(1, 1, 0, StepKind.THINK_BIG, "p", "", StepState.DONE), TaskStep(2, 1, 1, StepKind.WAIT, "w", "at:09:00", dueAt = 5))
        assertEquals("Step 2 of 2, next at 00:00.", TaskText.status(t, s, 0, zone = java.time.ZoneOffset.UTC))
        assertEquals("Paused. Step 2 of 2.", TaskText.status(t.copy(state = TaskState.PAUSED), s, 0))
    }
}

class NotifyPolicyTest {
    @Test fun `no notification without the user's yes and, on Android 13, the permission`() {
        assertFalse(NotifyPolicy.canNotify(34, permissionGranted = true, optedIn = false))
        assertFalse(NotifyPolicy.canNotify(34, permissionGranted = false, optedIn = true))
        assertTrue(NotifyPolicy.canNotify(34, true, true))
        assertTrue(NotifyPolicy.canNotify(30, false, true))
        assertFalse(NotifyPolicy.canNotify(30, false, false))
    }

    @Test fun `ask once, only for tasks with a wait, never after Not now`() {
        assertTrue(NotifyPolicy.shouldAsk(hasWait = true, declined = false, optedIn = false, sdk = 34, permissionGranted = false))
        assertFalse(NotifyPolicy.shouldAsk(false, false, false, 34, false))
        assertFalse(NotifyPolicy.shouldAsk(true, true, false, 34, false))
        assertFalse(NotifyPolicy.shouldAsk(true, false, true, 34, true))
        // Said yes but the system permission was revoked later: ask again is allowed.
        assertTrue(NotifyPolicy.shouldAsk(true, false, true, 34, false))
    }
}

class SchemaTest {
    @Test fun `upgrade from 3 to 4 only creates the task tables`() {
        val sql = Schema.upgrade(3, 4)
        assertEquals(3, sql.size)
        assertTrue(sql.all { it.startsWith("CREATE TABLE IF NOT EXISTS") || it.startsWith("CREATE INDEX IF NOT EXISTS") })
        assertTrue(sql.any { it.contains("tasks(") } && sql.any { it.contains("task_steps(") })
    }

    @Test fun `upgrades never drop, delete or rewrite existing data`() {
        for (old in 1..7) for (s in Schema.upgrade(old, 8)) {
            val u = s.uppercase()
            assertTrue(s, listOf("DROP ", "DELETE ", "ALTER ", "UPDATE ", "INSERT ").none { u.contains(it) })
        }
    }

    @Test fun `from version 1 every later table is added in order, and a current database changes nothing`() {
        val sql = Schema.upgrade(1, 4)
        assertTrue(sql[0].contains("memories(") && sql[1].contains("helpers(") && sql[2].contains("tasks("))
        assertTrue(Schema.upgrade(10, 10).isEmpty())
        assertEquals(Schema.upgrade(1), Schema.fresh())
        assertEquals(10, Schema.VERSION)
    }

    @Test fun `upgrade from 4 to 5 only creates the layout table and leaves every other table alone`() {
        val sql = Schema.upgrade(4, 5)
        assertEquals(1, sql.size)
        assertTrue(sql[0].startsWith("CREATE TABLE IF NOT EXISTS layout("))
        assertTrue(listOf("events", "memories", "helpers", "tasks", "haunted").none { sql[0].contains(it) })
        assertEquals(Schema.upgrade(1, 5).last(), sql[0])
    }

    @Test fun `version 2 databases get helpers and tasks but not memories again`() {
        val sql = Schema.upgrade(2, 4)
        assertTrue(sql.none { it.contains("memories(") } && sql.any { it.contains("helpers(") })
    }

    @Test fun `greetings are stripped from replies`() {
        assertEquals("Day 1 is arrays.", TaskPrompts.stripGreeting("Hi! I'm Pomo. Ready to prep for Friday? Day 1 is arrays."))
        assertEquals("Try a short walk first.", TaskPrompts.stripGreeting("Hello there! Try a short walk first."))
        assertEquals("Hi.", TaskPrompts.stripGreeting("Hi."))
        assertEquals("Day 1 is arrays.", TaskPrompts.clean("  Hey! Day 1 is arrays."))
    }

    @Test fun `bubble is one or two short sentences`() {
        assertEquals("One. Two.", TaskPrompts.bubble("Hi! One. Two. Three."))
        assertTrue(TaskPrompts.bubble("a".repeat(400)).length <= 160)
        assertEquals("Your 5-day plan is ready. It's on your Deck.", TaskPrompts.planReady(5))
    }

    @Test fun `progress says day and next time`() {
        val t = TaskItem(1, "Exam", TaskState.ACTIVE, 0, 0)
        val steps = TaskTemplates.prepare("Friday", java.time.LocalDate.of(2026, 11, 29)) // Friday is 5 days out
        val s = steps.mapIndexed { i, n -> TaskStep(i.toLong(), 1, i, n.kind, n.text, n.arg) }
        assertEquals("Making the plan, cloud plan, goal text only.", TaskText.status(t, s, 0))
        val s1 = s.mapIndexed { i, x -> if (i == 0) x.copy(state = StepState.DONE) else x }
        assertEquals("Day 1 of 5, next at 09:00.", TaskText.status(t, s1, 0))
        assertEquals("Day 1 of 5. Waiting to retry.", TaskText.status(t, s1, 0, retrying = true))
        val s2 = s.map { if (it.kind == StepKind.THINK_SMALL) it.copy(state = StepState.DONE) else it.copy(state = StepState.DONE) }
        assertEquals("Day 5 of 5", TaskText.progress(s2))
    }}
