package com.ajstudio.pomodecklauncher.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentsTest {
    private val now = at(29, 22)
    private val roles = RoleModel(mapOf("feed" to "social", "notes" to "productivity"), essentials = setOf("dialer"))
    private fun ctx(store: UsageStore, ghosts: Int = 0) =
        AgentContext(store, now, UTC, roles, labels = { it.replaceFirstChar(Char::uppercase) }, ghostCount = ghosts)

    @Test fun `checking habit fires and suggests haunting`() = runTest {
        val store = InMemoryStore()
        for (d in 27..29) for (i in 0 until 20) store.use("feed", at(d, 8) + i * 20 * MIN, 30_000)
        val out = CheckingHabitAgent().run(ctx(store))
        assertEquals(1, out.size)
        assertEquals(SuggestedAction.Haunt("feed"), out[0].action)
        assertTrue(out[0].text.startsWith("You check Feed about 20 times a day"))
    }

    @Test fun `checking habit ignores essential apps and light use`() = runTest {
        val store = InMemoryStore()
        for (d in 27..29) for (i in 0 until 20) store.use("dialer", at(d, 8) + i * 20 * MIN, 30_000)
        for (d in 27..29) for (i in 0 until 5) store.use("feed", at(d, 8) + i * 20 * MIN, 30_000)
        assertTrue(CheckingHabitAgent().run(ctx(store)).isEmpty())
    }

    @Test fun `already haunted app gets no haunt suggestion`() = runTest {
        val store = InMemoryStore()
        for (d in 27..29) for (i in 0 until 20) store.use("feed", at(d, 8) + i * 20 * MIN, 30_000)
        store.setHaunted("feed", true)
        assertEquals(null, CheckingHabitAgent().run(ctx(store)).single().action)
    }

    @Test fun `late night agent reports average minutes`() = runTest {
        val store = InMemoryStore()
        for (d in 23..29) store.use("feed", at(d - 1, 23, 30), HOUR)
        val out = LateNightAgent().run(ctx(store))
        assertTrue(out.single().text.contains("60 minutes a night"))
    }

    @Test fun `haunt effect counts changed minds`() = runTest {
        val store = InMemoryStore()
        listOf(false, false, true, false).forEachIndexed { i, opened -> store.addDodge(Dodge("feed", at(29, 9 + i), opened)) }
        assertTrue(HauntEffectAgent().run(ctx(store)).single().text.contains("3 of 4 times"))
    }

    @Test fun `orchestrator survives a failing agent, ranks, and applies cooldown`() = runTest {
        val store = InMemoryStore()
        val boom = object : Agent { override val id = "boom"; override suspend fun run(ctx: AgentContext): List<Insight> = error("x") }
        val low = object : Agent { override val id = "low"; override suspend fun run(ctx: AgentContext) =
            listOf(Insight(InsightKind.GHOSTS_WAITING, null, 0.2, "low")) }
        val high = object : Agent { override val id = "high"; override suspend fun run(ctx: AgentContext) =
            listOf(Insight(InsightKind.LATE_NIGHT, null, 0.9, "high"), Insight(InsightKind.LATE_NIGHT, null, 0.5, "dup")) }
        val orch = Orchestrator(listOf(boom, low, high))

        val first = orch.run(ctx(store))
        assertEquals(listOf("boom"), first.failed)
        assertEquals(listOf("high", "low"), first.insights.map { it.text })

        // Same insights again an hour later: inside the cooldown, so nothing new.
        val again = orch.run(AgentContext(store, now + HOUR, UTC, roles, { it }))
        assertTrue(again.insights.isEmpty())
    }

    @Test fun `orchestrator uses phrasing when it works and keeps own text when it fails`() = runTest {
        val a = object : Agent { override val id = "a"; override suspend fun run(ctx: AgentContext) =
            listOf(Insight(InsightKind.LATE_NIGHT, null, 0.9, "plain"), Insight(InsightKind.GHOSTS_WAITING, null, 0.5, "keep")) }
        val out = Orchestrator(listOf(a)).run(ctx(InMemoryStore())) { i ->
            if (i.text == "plain") "nicer" else error("model unavailable")
        }
        assertEquals(listOf("nicer", "keep"), out.insights.map { it.text })
    }

    @Test fun `ghosts agent needs at least three ghosts`() = runTest {
        assertTrue(GhostsAgent().run(ctx(InMemoryStore(), ghosts = 2)).isEmpty())
        assertEquals(SuggestedAction.ShowGhosts, GhostsAgent().run(ctx(InMemoryStore(), ghosts = 5)).single().action)
    }
}
