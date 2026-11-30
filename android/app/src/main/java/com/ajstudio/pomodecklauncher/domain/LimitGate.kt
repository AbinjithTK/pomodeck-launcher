package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.chat.AppLimit
import com.ajstudio.pomodecklauncher.chat.LimitStore

/**
 * The one place a launch from home asks "should Pomo pause first?". Pure: the Android side
 * (data/LimitCheck.kt) supplies Usage Access and today's time. A pause only asks; the pause
 * screen always has Open anyway, so nothing here can keep an app closed.
 */
object LimitGate {
    sealed class Result {
        object Allow : Result()
        data class Pause(val usedMin: Int, val limitMin: Int) : Result()
    }

    fun minutes(ms: Long): Int = ((ms + 30_000) / 60_000).toInt()

    /** Under, disabled, no limit or no Usage Access: allow. [usedMs] is only read when it matters. */
    fun decide(limit: AppLimit?, hasAccess: Boolean, usedMs: () -> Long): Result {
        if (limit == null || !limit.enabled || !hasAccess) return Result.Allow
        val used = usedMs()
        return if (used >= limit.minutesPerDay * 60_000L) Result.Pause(minutes(used), limit.minutesPerDay) else Result.Allow
    }

    /** Never throws: any failure reading limits or usage means Allow. */
    fun check(limits: LimitStore, hasAccess: Boolean, usedMs: (String) -> Long, pkg: String): Result =
        runCatching { decide(limits.limits().firstOrNull { it.pkg == pkg }, hasAccess) { usedMs(pkg) } }
            .getOrDefault(Result.Allow)
}

/** Words for limits. One warm sentence that asks. */
object LimitCopy {
    fun title(label: String, minutes: Int) = "Limit $label to $minutes min a day"
    const val DETAIL = "When you open it from home after that, I'll ask first. Open anyway is always there."
    const val NEEDS_ACCESS = "To count your time I need Usage access. It stays on this phone."
    const val PUBLIC_NOTE = "Pomo check-in"
    /** The notification is written with no model (none runs in the background), so it is the plain fact line. */
    fun noteText(label: String, usedMin: Int, limitMin: Int) =
        FactLines.of(LineKind.PAUSE, mapOf("label" to label, "min" to usedMin.toString(), "limit" to limitMin.toString())).orEmpty()
}

/** One check-in per app per day when a limit is crossed. The day is remembered in the local store's meta. */
object LimitNotice {
    data class Due(val pkg: String, val usedMin: Int, val limitMin: Int)

    private fun key(pkg: String) = "limit.note.$pkg"

    fun due(limits: List<AppLimit>, usedMs: Map<String, Long>, store: UsageStore, epochDay: Long): List<Due> =
        limits.filter { it.enabled }.mapNotNull { l ->
            val used = usedMs[l.pkg] ?: 0L
            if (used < l.minutesPerDay * 60_000L || store.meta(key(l.pkg)) == epochDay.toString()) null
            else Due(l.pkg, LimitGate.minutes(used), l.minutesPerDay)
        }

    fun markSent(store: UsageStore, pkg: String, epochDay: Long) = store.setMeta(key(pkg), epochDay.toString())
}

/** Today and the last 7 days, per app. Built from sessions, so it matches the rest of the app. */
data class AppUse(val pkg: String, val todayMs: Long, val weekMs: Long, val dayMs: List<Long>)

object UsageInsight {
    /** [dayMs] runs oldest to today, [days] long. Apps with no time in the window are left out. Most used first. */
    fun build(sessions: List<Session>, now: Long, zone: java.time.ZoneId, days: Int = 7): List<AppUse> {
        val today = Analytics.day(now, zone)
        val first = today.minusDays(days - 1L)
        val byApp = Analytics.daily(sessions, zone).filter { it.day >= first && it.day <= today }.groupBy { it.pkg }
        return byApp.map { (pkg, rows) ->
            val per = (0 until days).map { i -> rows.filter { it.day == first.plusDays(i.toLong()) }.sumOf { it.foregroundMs } }
            AppUse(pkg, per.last(), per.sum(), per)
        }.filter { it.weekMs > 0 }.sortedByDescending { it.weekMs }
    }
}
