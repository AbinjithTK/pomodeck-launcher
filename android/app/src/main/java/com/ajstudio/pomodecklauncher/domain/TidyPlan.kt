package com.ajstudio.pomodecklauncher.domain

import java.time.ZoneId

/**
 * v1.6 T1: the auto-tidy decision as a pure function. No Android, no clock, no IO, no model.
 * Everything comes in as arguments. This slice plans only SUGGEST and HAUNT (OFF_HOME comes later).
 * shortcut: AppKind lives here until the kind resolver (TidyKinds) is built; move it then.
 */
enum class AppKind { VIDEO, SOCIAL, GAME, NEWS, SHOPPING, MESSAGES, WORK, TOOL, OTHER }

enum class TidyAction { SUGGEST, HAUNT }

/** The furthest the person allowed Pomo to go. */
enum class TidyLevel { SUGGEST, HAUNT }

data class TidyApp(
    val pkg: String, val label: String, val kind: AppKind, val role: AppRole,
    val onHome: Boolean, val inDock: Boolean, val haunted: Boolean,
    /** When the person put it on home; null if unknown. */
    val addedToHomeAt: Long?,
)

data class TidyUse(
    val pkg: String,
    val avgDayMs: Long,
    val todayMs: Long,
    val lateNightMs7: Long,
    val checksPerDay: Double,
    /** TimeWaste rule ids that fired for this package. */
    val rules: Set<String>,
    val daysWithData: Int,
)

data class TidyConfig(
    val level: TidyLevel, val maxPerDay: Int, val goals: Set<String>,
    val now: Long, val zone: ZoneId,
    /** Inside quiet hours: plan nothing. */
    val quiet: Boolean,
    val doneToday: Int,
    /** Apps tidy currently has haunted. */
    val activeTidied: Int,
)

data class TidyState(
    val never: Set<String>,
    /** Packages with an enabled daily limit: the person already chose a rule for them. */
    val limited: Set<String>,
    val coolUntil: Map<String, Long>,
)

/** Facts are numbers and labels only. rule is one of Tidy.WHY_*. */
data class TidyWhy(val rule: String, val facts: Map<String, String>)

data class TidyChoice(val pkg: String, val action: TidyAction, val score: Double, val why: TidyWhy)

/** Every threshold in one place so a later tune changes one object. */
object Tidy {
    const val MAX_PER_DAY_HARD = 2
    const val MAX_ACTIVE = 3
    const val MIN_DAYS = 3
    const val RECENT_HOME_MS = 14L * 24 * 3600_000
    const val MIN_AVG_MIN = 30
    const val MIN_CHECKS = 20.0
    const val MIN_SCORE = 0.5
    const val LATE_FULL_MS = 7L * 20 * 60_000
    const val WHY_TIME = "time"
    const val WHY_LATE = "late"
    const val WHY_CHECKS = "checks"
}

object TidyPlan {
    private fun weight(k: AppKind) = when (k) {
        AppKind.GAME, AppKind.SOCIAL, AppKind.VIDEO -> 1.0
        AppKind.NEWS -> 0.7
        AppKind.SHOPPING -> 0.6
        AppKind.OTHER -> 0.3
        else -> 0.0
    }

    private fun isLauncher(pkg: String) = pkg.contains("launcher", true) || pkg.contains(".home", true)

    private fun avgMin(u: TidyUse) = u.avgDayMs / 60_000.0

    private class Terms(val time: Double, val late: Double, val checks: Double, val rules: Double, val mul: Double) {
        val score get() = (time + late + checks + rules) * mul
    }

    private fun terms(app: TidyApp, u: TidyUse, goals: Set<String>): Terms {
        val w = weight(app.kind)
        val time = minOf(avgMin(u) / 60.0, 1.5) * w
        val lateMul = if ("sleep" in goals) 2.0 else 1.0
        val late = if (w > 0) minOf(u.lateNightMs7.toDouble() / Tidy.LATE_FULL_MS, 1.0) * 0.4 * lateMul else 0.0
        val checks = if (w > 0) minOf(u.checksPerDay / 30.0, 1.0) * 0.3 else 0.0
        val rules = minOf(u.rules.size * 0.15, 0.3)
        val mul = if (goals.any { it == "scroll" || it == "time" || it == "focus" }) 1.25 else 1.0
        return Terms(time, late, checks, rules, mul)
    }

    fun score(app: TidyApp, u: TidyUse, goals: Set<String>): Double = terms(app, u, goals).score

    /** Null when the app may be tidied, else a short reason (used by the dry run log). */
    fun skipReason(app: TidyApp, u: TidyUse?, state: TidyState, cfg: TidyConfig, goals: Set<String> = cfg.goals): String? {
        if (app.pkg in state.never) return "never"
        if (app.inDock || app.role == AppRole.ESSENTIAL || app.role == AppRole.FOCUS) return "protected"
        if (app.kind == AppKind.MESSAGES || app.kind == AppKind.WORK || app.kind == AppKind.TOOL) return "protected"
        if (isLauncher(app.pkg)) return "launcher"
        if (app.pkg in state.limited) return "limit"
        if (app.haunted) return "haunted"
        if (!app.onHome) return "not_home"
        val added = app.addedToHomeAt
        if (added != null && cfg.now - added < Tidy.RECENT_HOME_MS) return "new_on_home"
        if ((state.coolUntil[app.pkg] ?: 0L) > cfg.now) return "cooling"
        if (u == null || u.daysWithData < Tidy.MIN_DAYS) return "few_days"
        if (weight(app.kind) <= 0.0) return "kind"
        if (avgMin(u) < Tidy.MIN_AVG_MIN && u.checksPerDay < Tidy.MIN_CHECKS) return "light"
        if (score(app, u, goals) < Tidy.MIN_SCORE) return "low_score"
        return null
    }

    fun eligible(app: TidyApp, u: TidyUse?, state: TidyState, cfg: TidyConfig) = skipReason(app, u, state, cfg) == null

    /** SUGGEST unless the person allowed haunting. An already haunted app gets no new action. */
    fun nextAction(app: TidyApp, level: TidyLevel): TidyAction? =
        if (app.haunted) null else if (level == TidyLevel.HAUNT) TidyAction.HAUNT else TidyAction.SUGGEST

    /** How many choices may still be made now. */
    fun room(cfg: TidyConfig): Int {
        if (cfg.quiet) return 0
        val day = minOf(cfg.maxPerDay, Tidy.MAX_PER_DAY_HARD) - cfg.doneToday
        val active = Tidy.MAX_ACTIVE - cfg.activeTidied
        return maxOf(0, minOf(day, active))
    }

    fun plan(apps: List<TidyApp>, use: Map<String, TidyUse>, state: TidyState, cfg: TidyConfig): List<TidyChoice> {
        val room = room(cfg)
        if (room == 0) return emptyList()
        return apps.mapNotNull { a ->
            val u = use[a.pkg]
            if (u == null || !eligible(a, u, state, cfg)) return@mapNotNull null
            val act = nextAction(a, cfg.level) ?: return@mapNotNull null
            TidyChoice(a.pkg, act, score(a, u, cfg.goals), why(a, u, cfg))
        }.sortedWith(
            compareByDescending<TidyChoice> { it.score }
                .thenByDescending { use[it.pkg]?.avgDayMs ?: 0L }
                .thenBy { it.pkg },
        ).take(room)
    }

    private fun why(a: TidyApp, u: TidyUse, cfg: TidyConfig): TidyWhy {
        val t = terms(a, u, cfg.goals)
        val rule = when {
            t.late > t.time && t.late >= t.checks -> Tidy.WHY_LATE
            t.checks > t.time -> Tidy.WHY_CHECKS
            else -> Tidy.WHY_TIME
        }
        val facts = mapOf(
            "label" to a.label,
            "kind" to a.kind.name,
            "min" to (u.avgDayMs / 60_000).toString(),
            "late" to (u.lateNightMs7 / 7 / 60_000).toString(),
            "opens" to u.checksPerDay.toInt().toString(),
            "days" to u.daysWithData.toString(),
        )
        return TidyWhy(rule, facts)
    }
}

/** Records what a plan would do, without applying it. Local only, kept to the last lines. */
object TidyDryRun {
    const val FLAG = "tidy.dry_run"
    const val LOG = "tidy.dry.log"
    const val MAX_LINES = 60

    fun entry(now: Long, plan: List<TidyChoice>, skipped: Map<String, String>): String {
        val would = if (plan.isEmpty()) "nothing" else plan.joinToString(",") {
            "${it.action.name.lowercase()}:${it.pkg}:${"%.2f".format(java.util.Locale.US, it.score)}:${it.why.rule}"
        }
        val skip = skipped.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }
        return "$now would=$would skipped=$skip"
    }

    fun append(old: String?, line: String): String =
        ((old?.lines()?.filter { it.isNotBlank() } ?: emptyList()) + line).takeLast(MAX_LINES).joinToString("\n")

    fun skipped(apps: List<TidyApp>, use: Map<String, TidyUse>, state: TidyState, cfg: TidyConfig): Map<String, String> =
        apps.mapNotNull { a -> TidyPlan.skipReason(a, use[a.pkg], state, cfg)?.let { a.pkg to it } }.toMap()

    /** Does nothing unless the debug flag is on. Never changes the layout. */
    fun record(store: UsageStore, apps: List<TidyApp>, use: Map<String, TidyUse>, state: TidyState, cfg: TidyConfig) {
        if (store.meta(FLAG) != "1") return
        val line = entry(cfg.now, TidyPlan.plan(apps, use, state, cfg), skipped(apps, use, state, cfg))
        store.setMeta(LOG, append(store.meta(LOG), line))
    }
}
