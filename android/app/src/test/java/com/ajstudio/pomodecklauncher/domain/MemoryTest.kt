package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.ai.Pomo
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryTest {
    private fun store() = InMemoryMemoryStore().also {
        it.setGoal("Pass the physics exam on Tuesday", 1)
        it.add(MemKind.NOTE, "Mum's birthday gift is a blue scarf", 2)
        it.add(MemKind.FACT, "Studies best after 8 PM", 3)
    }

    @Test fun `goal is replaced not stacked and blank clears it`() {
        val s = store()
        s.setGoal("Run 5k", 9)
        assertEquals("Run 5k", s.goal())
        assertEquals(1, s.all().count { it.kind == MemKind.GOAL })
        s.setGoal("  ", 10)
        assertEquals("", s.goal())
    }

    @Test fun `forget removes matching told items and not learned ones`() {
        val s = store()
        s.bump("insight:LATE_NIGHT", 1.0, 5)
        assertEquals(1, s.forget("scarf"))
        assertEquals(0, s.forget("scarf"))
        assertEquals(1, s.forget("my goal"))
        assertEquals("", s.goal())
        assertEquals(0, s.forget("LATE_NIGHT"))
        assertTrue(s.all().any { it.kind == MemKind.WORKS })
        assertEquals(0, s.forget("   "))
    }

    @Test fun `clearAll wipes everything`() {
        val s = store(); s.bump("x", 1.0, 1); s.clearAll()
        assertTrue(s.all().isEmpty())
    }

    @Test fun `old prefs import once as goal and notes`() {
        val s = InMemoryMemoryStore()
        MemoryMigration.import(s, "Learn Kotlin", listOf("buy milk" to 100L, " " to 0L), 500)
        assertEquals("Learn Kotlin", s.goal())
        assertEquals(listOf("buy milk"), s.all().filter { it.kind == MemKind.NOTE }.map { it.text })
        assertEquals(100L, s.all().first { it.kind == MemKind.NOTE }.created)
        s.setGoal("New goal", 600)
        MemoryMigration.import(s, "Old goal", emptyList(), 700)
        assertEquals("New goal", s.goal()) // an existing goal is never overwritten
    }

    @Test fun `weights move with accept and dismiss and stay in range`() {
        val s = InMemoryMemoryStore()
        repeat(9) { Learning.record(s, Learning.insightKey(InsightKind.LATE_NIGHT), true, it.toLong()) }
        repeat(2) { Learning.record(s, Learning.insightKey(InsightKind.GHOSTS_WAITING), false, it.toLong()) }
        val w = Learning.weights(s)
        assertEquals(MemoryStore.LIMIT, w(InsightKind.LATE_NIGHT), 0.0)
        assertEquals(-2.0, w(InsightKind.GHOSTS_WAITING), 0.0)
        assertEquals(0.0, w(InsightKind.CHECKING_HABIT), 0.0)
        assertEquals(0.0, Learning.weights(null)(InsightKind.LATE_NIGHT), 0.0)
    }

    @Test fun `orchestrator ranks by learned weights`() = runTest {
        val mem = InMemoryMemoryStore()
        repeat(3) { Learning.record(mem, Learning.insightKey(InsightKind.GHOSTS_WAITING), true, 1) }
        repeat(3) { Learning.record(mem, Learning.insightKey(InsightKind.LATE_NIGHT), false, 1) }
        val a = object : Agent { override val id = "a"; override suspend fun run(ctx: AgentContext) = listOf(
            Insight(InsightKind.LATE_NIGHT, null, 0.6, "late"), Insight(InsightKind.GHOSTS_WAITING, null, 0.4, "ghosts")) }
        val ctx = AgentContext(InMemoryStore(), at(29, 22), UTC, RoleModel(emptyMap()), { it }, memory = mem)
        assertEquals(listOf("ghosts", "late"), Orchestrator(listOf(a)).run(ctx).insights.map { it.text })
        val plain = AgentContext(InMemoryStore(), at(29, 22), UTC, RoleModel(emptyMap()), { it })
        assertEquals(listOf("late", "ghosts"), Orchestrator(listOf(a)).run(plain).insights.map { it.text })
    }

    @Test fun `cloud recall holds goal text only`() {
        val s = store(); s.bump("insight:LATE_NIGHT", 3.0, 1)
        val out = Recall.pick(s.all(), "scarf exam birthday", Route.CLOUD_POSSIBLE)
        assertTrue(out.contains("physics exam"))
        assertFalse(out.contains("scarf")); assertFalse(out.contains("8 PM")); assertFalse(out.contains("insight"))
        assertEquals("", Recall.pick(s.all().filter { it.kind != MemKind.GOAL }, "x", Route.CLOUD_POSSIBLE))
    }

    @Test fun `cloud prompts built by Pomo never carry notes or facts`() {
        val s = store()
        val line = CloudPromptBuilder.build(CloudContext(LineKind.GREETING, "evening", "weekday", Recall.pick(s.all(), "evening", Route.CLOUD_POSSIBLE))).text
        val ask = Pomo.askPrompt("what about the scarf?", Recall.pick(s.all(), "what about the scarf?", Route.CLOUD_POSSIBLE))
        for (p in listOf(line, ask)) { assertTrue(p.contains("physics exam")); assertFalse(p.contains("blue scarf")); assertFalse(p.contains("8 PM")) }
    }

    @Test fun `on-device recall may use notes and facts but not learned weights`() {
        val s = store(); s.bump("insight:LATE_NIGHT", 3.0, 1)
        val out = Recall.pick(s.all(), "scarf", Route.ON_DEVICE_ONLY)
        assertTrue(out.contains("blue scarf")); assertTrue(out.contains("physics exam")); assertFalse(out.contains("insight"))
        assertTrue(out.indexOf("scarf") < out.indexOf("8 PM")) // relevant first
    }

    @Test fun `recall stays under the cap with eight long memories`() {
        val s = InMemoryMemoryStore()
        s.setGoal("g".repeat(300), 1)
        repeat(8) { s.add(MemKind.NOTE, "n$it " + "x".repeat(300), 2L + it) }
        for (route in Route.entries) {
            val out = Recall.pick(s.all(), "anything", route)
            assertTrue("${out.length}", out.length <= Recall.CAP)
            assertTrue(out.startsWith("What Pomo remembers:"))
        }
        val prompt = Pomo.askPrompt("hi", Recall.pick(s.all(), "hi", Route.ON_DEVICE_ONLY))
        assertTrue(prompt.length < 2_000) // well under 2,500 tokens
    }

    @Test fun `empty memory gives empty recall and the no-goal line`() {
        val out = Recall.pick(emptyList(), "hi", Route.ON_DEVICE_ONLY)
        assertEquals("", out)
        assertTrue(CloudPromptBuilder.build(CloudContext(LineKind.GREETING, "morning", "weekday", out)).text.contains("has not set a goal"))
    }
}