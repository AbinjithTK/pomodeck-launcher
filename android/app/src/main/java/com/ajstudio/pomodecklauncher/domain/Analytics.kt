package com.ajstudio.pomodecklauncher.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Totals, splits and behaviour patterns, computed from sessions. */
object Analytics {
    /** An open shorter than this is a "check". */
    const val CHECK_MS = 60_000L

    /** Per app per day. A session that crosses midnight is split across both days;
     *  the open and any check count on the day it started. */
    fun daily(sessions: List<Session>, zone: ZoneId): List<AppDay> {
        data class Acc(var ms: Long = 0, var opens: Int = 0, var checks: Int = 0)
        val acc = LinkedHashMap<Pair<LocalDate, String>, Acc>()
        for (s in sessions) {
            val startDay = day(s.start, zone)
            acc.getOrPut(startDay to s.pkg) { Acc() }.apply {
                opens++
                if (s.durationMs < CHECK_MS) checks++
            }
            forEachDaySlice(s, zone) { d, ms -> acc.getOrPut(d to s.pkg) { Acc() }.ms += ms }
        }
        return acc.map { (k, a) -> AppDay(k.first, k.second, a.ms, a.opens, a.checks) }
            .sortedWith(compareBy({ it.day }, { it.pkg }))
    }

    /** Milliseconds per hour of day (0..23), for the given apps, split at hour boundaries. */
    fun hourly(sessions: List<Session>, zone: ZoneId, filter: (String) -> Boolean = { true }): LongArray {
        val out = LongArray(24)
        for (s in sessions) {
            if (!filter(s.pkg)) continue
            var t = s.start
            while (t < s.end) {
                val z = Instant.ofEpochMilli(t).atZone(zone)
                val nextHour = z.withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant().toEpochMilli()
                val sliceEnd = minOf(s.end, nextHour)
                out[z.hour] += sliceEnd - t
                t = sliceEnd
            }
        }
        return out
    }

    /** Runs of at least [minOpens] opens of one app where each starts within [windowMs]
     *  of the previous one. Returns (pkg, opens in burst) for each burst. */
    fun bursts(sessions: List<Session>, windowMs: Long = 10 * 60_000L, minOpens: Int = 4): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        sessions.groupBy { it.pkg }.forEach { (pkg, list) ->
            val starts = list.map { it.start }.sorted()
            var run = 1
            for (i in 1 until starts.size) {
                if (starts[i] - starts[i - 1] <= windowMs) run++
                else { if (run >= minOpens) out += pkg to run; run = 1 }
            }
            if (run >= minOpens) out += pkg to run
        }
        return out
    }

    /** Time on screen between [fromHour] (inclusive, e.g. 23) and [toHour] (exclusive, e.g. 6). */
    fun lateNightMs(sessions: List<Session>, zone: ZoneId, fromHour: Int = 23, toHour: Int = 6): Long {
        val h = hourly(sessions, zone)
        var total = 0L
        var hour = fromHour
        while (hour != toHour) { total += h[hour]; hour = (hour + 1) % 24 }
        return total
    }

    /** Longest single session of a FOCUS app. */
    fun longestFocusMs(sessions: List<Session>, role: (String) -> AppRole): Long =
        sessions.filter { role(it.pkg) == AppRole.FOCUS }.maxOfOrNull { it.durationMs } ?: 0L

    fun day(ts: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()

    private inline fun forEachDaySlice(s: Session, zone: ZoneId, f: (LocalDate, Long) -> Unit) {
        var t = s.start
        while (t < s.end) {
            val d = day(t, zone)
            val next = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = minOf(s.end, next)
            f(d, end - t)
            t = end
        }
    }
}

/**
 * Decides what kind of app a package is. Android's own app category is the default;
 * anything the user sets wins.
 */
class RoleModel(
    private val categories: Map<String, String>,
    private val userOverrides: Map<String, AppRole> = emptyMap(),
    private val essentials: Set<String> = emptySet(),
) {
    fun role(pkg: String): AppRole {
        userOverrides[pkg]?.let { return it }
        if (pkg in essentials) return AppRole.ESSENTIAL
        return when (categories[pkg]) {
            "social", "video", "game", "news" -> AppRole.DISTRACTION
            "productivity", "maps" -> AppRole.FOCUS
            else -> AppRole.NEUTRAL
        }
    }
}
