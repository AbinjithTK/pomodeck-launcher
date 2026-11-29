package com.ajstudio.pomodecklauncher.domain

import java.time.ZoneId

/**
 * Local agents. Each one reads the on-phone store, finds one kind of pattern and returns
 * insights. They never call the network. Wording can be polished by an on-device model
 * through [AgentContext.phrase]; if that is missing or fails, the agent's own text is used.
 */
interface Agent {
    val id: String
    suspend fun run(ctx: AgentContext): List<Insight>
}

class AgentContext(
    val store: UsageStore,
    val now: Long,
    val zone: ZoneId,
    val roles: RoleModel,
    val labels: (String) -> String,
    /** How many apps are ghosts right now (computed by the launcher). */
    val ghostCount: Int = 0,
    val windDownHour: Int = 23,
    /** What Pomo has learned works; used only to rank insights. */
    val memory: MemoryStore? = null,
) {
    private var cache: List<Session>? = null

    /** Sessions in the last [days] days, built once per run. */
    fun sessions(days: Int = 7): List<Session> {
        val all = cache ?: Sessionizer.build(store.events(now - 14 * DAY, now), now).also { cache = it }
        val from = now - days * DAY
        return all.filter { it.end > from }
    }

    companion object { const val DAY = 24L * 60 * 60 * 1000 }
}

/** Apps opened many times a day for under a minute. */
class CheckingHabitAgent(private val minChecksPerDay: Double = 15.0) : Agent {
    override val id = "checking"
    override suspend fun run(ctx: AgentContext): List<Insight> {
        val days = Analytics.daily(ctx.sessions(3), ctx.zone)
        val byApp = days.groupBy { it.pkg }
        val haunted = ctx.store.haunted()
        return byApp.mapNotNull { (pkg, list) ->
            if (ctx.roles.role(pkg) == AppRole.ESSENTIAL) return@mapNotNull null
            val perDay = list.sumOf { it.checks } / 3.0
            if (perDay < minChecksPerDay) return@mapNotNull null
            val name = ctx.labels(pkg)
            Insight(
                kind = InsightKind.CHECKING_HABIT, pkg = pkg,
                score = (perDay / 40.0).coerceIn(0.4, 1.0),
                text = "You check $name about ${perDay.toInt()} times a day, mostly for under a minute.",
                action = if (pkg in haunted) null else SuggestedAction.Haunt(pkg),
                facts = mapOf("checksPerDay" to "%.1f".format(perDay)),
            )
        }
    }
}

/** The hour with the most distraction time. */
class PeakDistractionAgent(private val minMs: Long = 20 * 60_000L) : Agent {
    override val id = "peak"
    override suspend fun run(ctx: AgentContext): List<Insight> {
        val h = Analytics.hourly(ctx.sessions(7), ctx.zone) { ctx.roles.role(it) == AppRole.DISTRACTION }
        val hour = h.indices.maxByOrNull { h[it] } ?: return emptyList()
        val avgPerDay = h[hour] / 7
        if (avgPerDay < minMs) return emptyList()
        val label = clock(hour)
        return listOf(Insight(
            InsightKind.PEAK_DISTRACTION, null, 0.5,
            "Most of your scrolling happens around $label, about ${avgPerDay / 60_000} minutes a day.",
            facts = mapOf("hour" to "$hour", "avgMin" to "${avgPerDay / 60_000}"),
        ))
    }
}

/** Phone use after wind-down time. */
class LateNightAgent(private val minMsPerNight: Long = 30 * 60_000L) : Agent {
    override val id = "late"
    override suspend fun run(ctx: AgentContext): List<Insight> {
        val ms = Analytics.lateNightMs(ctx.sessions(7), ctx.zone, ctx.windDownHour, 6) / 7
        if (ms < minMsPerNight) return emptyList()
        return listOf(Insight(
            InsightKind.LATE_NIGHT, null, 0.7,
            "You've been on the phone about ${ms / 60_000} minutes a night after ${clock(ctx.windDownHour)}.",
            action = SuggestedAction.SetWindDown(ctx.windDownHour),
            facts = mapOf("avgMin" to "${ms / 60_000}"),
        ))
    }
}

/** Longest focus stretch this week vs last week. Only reports improvement. */
class FocusProgressAgent : Agent {
    override val id = "focus"
    override suspend fun run(ctx: AgentContext): List<Insight> {
        val all = ctx.sessions(14)
        val cut = ctx.now - 7 * AgentContext.DAY
        val thisWeek = Analytics.longestFocusMs(all.filter { it.start >= cut }, ctx.roles::role)
        val lastWeek = Analytics.longestFocusMs(all.filter { it.start < cut }, ctx.roles::role)
        if (thisWeek < 10 * 60_000L || thisWeek <= lastWeek) return emptyList()
        return listOf(Insight(
            InsightKind.FOCUS_PROGRESS, null, 0.6,
            "Your longest focus stretch this week was ${thisWeek / 60_000} minutes, up from ${lastWeek / 60_000}.",
        ))
    }
}

/** How often a haunted app's slip-away made the user change their mind. */
class HauntEffectAgent : Agent {
    override val id = "haunt"
    override suspend fun run(ctx: AgentContext): List<Insight> {
        val d = ctx.store.dodges(ctx.now - 7 * AgentContext.DAY, ctx.now)
        return d.groupBy { it.pkg }.mapNotNull { (pkg, list) ->
            if (list.size < 3) return@mapNotNull null
            val stopped = list.count { !it.openedAnyway }
            if (stopped == 0) return@mapNotNull null
            Insight(
                InsightKind.HAUNT_WORKING, pkg, 0.55,
                "Haunting ${ctx.labels(pkg)} changed your mind $stopped of ${list.size} times this week.",
                facts = mapOf("stopped" to "$stopped", "tries" to "${list.size}"),
            )
        }
    }
}

class GhostsAgent : Agent {
    override val id = "ghosts"
    override suspend fun run(ctx: AgentContext): List<Insight> {
        if (ctx.ghostCount < 3) return emptyList()
        return listOf(Insight(
            InsightKind.GHOSTS_WAITING, null, 0.35,
            "${ctx.ghostCount} apps have turned into ghosts. Long-press one to keep it or let it go.",
            action = SuggestedAction.ShowGhosts,
        ))
    }
}

/**
 * Runs every agent, survives any one failing, drops insights shown within the cooldown,
 * keeps the best per key, ranks, optionally rephrases, and saves.
 */
class Orchestrator(
    private val agents: List<Agent> = defaultAgents(),
    private val cooldownMs: Long = 3 * AgentContext.DAY,
) {
    data class Report(val insights: List<Insight>, val failed: List<String>)

    suspend fun run(ctx: AgentContext, phrase: (suspend (Insight) -> String?)? = null): Report {
        val failed = ArrayList<String>()
        val weight = Learning.weights(ctx.memory)
        val found = agents.flatMap { a ->
            try { a.run(ctx) } catch (e: Exception) { failed += a.id; emptyList() }
        }
        val fresh = found
            .filter { i -> ctx.store.lastInsightAt(i.key)?.let { ctx.now - it >= cooldownMs } ?: true }
            .groupBy { it.key }.map { (_, v) -> v.maxBy { it.score } }
            .sortedByDescending { it.score + RANK_STEP * weight(it.kind) }
        val worded = fresh.map { i ->
            val better = phrase?.let { runCatching { it(i) }.getOrNull() }
            if (better.isNullOrBlank()) i else i.copy(text = better.trim())
        }
        ctx.store.saveInsights(worded, ctx.now)
        ctx.store.prune(ctx.now - 30 * AgentContext.DAY)
        return Report(worded, failed)
    }

    companion object {
        /** How much one net accept or dismiss moves an insight type in the ranking. */
        const val RANK_STEP = 0.1
        fun defaultAgents(): List<Agent> = listOf(
            CheckingHabitAgent(), LateNightAgent(), PeakDistractionAgent(),
            FocusProgressAgent(), HauntEffectAgent(), GhostsAgent(),
        )
    }
}

internal fun clock(hour: Int): String {
    val h = if (hour % 12 == 0) 12 else hour % 12
    return "$h ${if (hour < 12) "AM" else "PM"}"
}
