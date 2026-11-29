package com.ajstudio.pomodecklauncher.domain

import java.time.ZoneId

/** One time-waste pattern found in local usage. [line] is one warm sentence that asks. */
data class WasteHit(val rule: String, val pkg: String?, val line: String)

/**
 * Time-waste rules. Each rule is a pure function of sessions, the clock and app roles: no Android,
 * no network, no model. Essential and focus apps are never flagged.
 */
object TimeWaste {
    const val LATE_NIGHT = "late_night_scroll"
    const val REOPEN = "reopen_loop"
    const val LONG_SESSION = "long_session"
    const val HEAVY_DAY = "heavy_day"

    private fun flaggable(role: AppRole) = role == AppRole.DISTRACTION || role == AppRole.NEUTRAL

    /** shortcut: a name check, not a real home-app lookup; upgrade if a launcher ever lacks "launcher" in its package. */
    private fun isLauncher(pkg: String) = pkg.contains("launcher", ignoreCase = true) || pkg.contains(".home", ignoreCase = true)

    private fun ok(pkg: String, role: (String) -> AppRole) = flaggable(role(pkg)) && !isLauncher(pkg)

    /** The app's label, or "an app" when there is none (never a raw package name). */
    private fun name(pkg: String, label: (String) -> String): String {
        val l = label(pkg).trim()
        return if (l.isEmpty() || l == pkg || (!l.contains(' ') && l.count { it == '.' } >= 1 && l.all { it.isLowerCase() || it.isDigit() || it == '.' || it == '_' })) "an app" else l
    }

    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }
    private fun mins(ms: Long) = ((ms + 30_000) / 60_000).coerceAtLeast(1)

    /** Long time in one app between [fromHour] and [toHour] within the last [lookMs]. */
    fun lateNightScroll(
        sessions: List<Session>, now: Long, zone: ZoneId, role: (String) -> AppRole, label: (String) -> String,
        fromHour: Int = 23, toHour: Int = 5, minMs: Long = 20 * 60_000L, lookMs: Long = 3 * 3_600_000L,
    ): WasteHit? {
        val from = now - lookMs
        val recent = sessions.filter { it.end > from && ok(it.pkg, role) }
        val best = recent.groupBy { it.pkg }
            .mapValues { (_, l) -> Analytics.lateNightMs(l.map { if (it.start >= from) it else it.copy(start = from) }, zone, fromHour, toHour) }
            .maxByOrNull { it.value } ?: return null
        if (best.value < minMs) return null
        return WasteHit(LATE_NIGHT, best.key, "It's late and ${name(best.key, label)} has had about ${mins(best.value)} minutes tonight. Want to call it a night?")
    }

    /** The same app opened [minOpens] or more times with gaps under [windowMs], recently. */
    fun reopenLoop(
        sessions: List<Session>, now: Long, role: (String) -> AppRole, label: (String) -> String,
        minOpens: Int = 4, windowMs: Long = 10 * 60_000L, lookMs: Long = 60 * 60_000L,
    ): WasteHit? {
        val recent = sessions.filter { it.start > now - lookMs && ok(it.pkg, role) }
        val (pkg, n) = Analytics.bursts(recent, windowMs, minOpens).maxByOrNull { it.second } ?: return null
        return WasteHit(REOPEN, pkg, "You've opened ${name(pkg, label)} $n times in a short while. Looking for something in particular?")
    }

    /** One session of [minMs] or more that started within [lookMs]. */
    fun longSession(
        sessions: List<Session>, now: Long, role: (String) -> AppRole, label: (String) -> String,
        minMs: Long = 45 * 60_000L, lookMs: Long = 3 * 3_600_000L,
    ): WasteHit? {
        val s = sessions.filter { it.start > now - lookMs && it.durationMs >= minMs && ok(it.pkg, role) }
            .maxByOrNull { it.durationMs } ?: return null
        return WasteHit(LONG_SESSION, s.pkg, "${cap(name(s.pkg, label))} has been open about ${mins(s.durationMs)} minutes in one go. Fancy a stretch?")
    }

    /** Today's flaggable time is at least [factor] times the average of the earlier 7 days, and [minExtraMs] more. */
    fun heavyDay(
        sessions: List<Session>, now: Long, zone: ZoneId, role: (String) -> AppRole,
        factor: Double = 1.5, minExtraMs: Long = 45 * 60_000L, minDays: Int = 3,
    ): WasteHit? {
        val today = Analytics.day(now, zone)
        val perDay = Analytics.daily(sessions.filter { ok(it.pkg, role) }, zone)
            .groupBy { it.day }.mapValues { (_, l) -> l.sumOf { it.foregroundMs } }
        val earlier = perDay.filterKeys { it < today && it >= today.minusDays(7) }
        if (earlier.size < minDays) return null
        val avg = earlier.values.sum() / earlier.size
        val todayMs = perDay[today] ?: return null
        if (todayMs < avg * factor || todayMs - avg < minExtraMs) return null
        return WasteHit(HEAVY_DAY, null, "Phone time is well above your usual today, about ${mins(todayMs)} minutes against ${mins(avg)}. Want a short break?")
    }

    /** Every rule that fires, most pressing first. */
    fun evaluate(sessions: List<Session>, now: Long, zone: ZoneId, role: (String) -> AppRole, label: (String) -> String): List<WasteHit> =
        listOfNotNull(
            lateNightScroll(sessions, now, zone, role, label),
            reopenLoop(sessions, now, role, label),
            longSession(sessions, now, role, label),
            heavyDay(sessions, now, zone, role),
        )
}
