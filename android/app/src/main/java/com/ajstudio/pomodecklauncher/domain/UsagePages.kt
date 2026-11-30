package com.ajstudio.pomodecklauncher.domain

import java.time.LocalDate
import java.time.ZoneId

/** An app label that is safe to show or send to the on-phone model: never a raw package name. */
object AppName {
    fun clean(label: String, pkg: String): String {
        val l = label.trim()
        val looksLikePkg = l.isEmpty() || l == pkg ||
            (!l.contains(' ') && l.count { it == '.' } >= 1 && l.all { it.isLowerCase() || it.isDigit() || it == '.' || it == '_' })
        return if (looksLikePkg) "an app" else l
    }
}

data class AppTotal(val pkg: String, val label: String, val ms: Long, val opens: Int, val checks: Int)
data class DayTotal(val day: LocalDate, val ms: Long, val opens: Int, val checks: Int, val pickups: Int)
data class Burst(val pkg: String, val label: String, val opens: Int, val startMs: Long, val spanMin: Int)
data class LongSession(val pkg: String, val label: String, val ms: Long, val startMs: Long)

/** One app on the detail page. All numbers come from the same sessions as the other pages. */
data class AppDetail(
    val pkg: String, val label: String, val todayMs: Long, val weekMs: Long,
    val hoursToday: LongArray, val days: List<Long>,
    val opensToday: Int, val checksToday: Int, val longestTodayMs: Long, val avgSessionWeekMs: Long,
)

/** Everything the usage pages draw, built once from sessions. The digest is a slim view of this, so a reading and a chart cannot disagree. */
class PagesData(
    val now: Long,
    val zone: ZoneId,
    val hoursToday: LongArray,
    val todayMs: Long,
    /** Average time by this clock time over the 7 days before today. Null with under 2 hours of today or under 3 days of history. */
    val usualByNowMs: Long?,
    /** Seven days, oldest to today. */
    val days: List<DayTotal>,
    val weekMs: Long,
    /** The 7 days before those. Null until 3 of them have data. */
    val prevWeekMs: Long?,
    val topToday: List<AppTotal>,
    val topWeek: List<AppTotal>,
    /** Minutes between 23:00 and 05:00, last 7 nights, oldest first. The last one may still be going on. */
    val nights: List<Int>,
    val bursts: List<Burst>,
    val longSessions: List<LongSession>,
    val longestToday: LongSession?,
    val pickupsUsual: Int?,
    val dayTop: Map<LocalDate, List<AppTotal>>,
    internal val sessions: List<Session>,
    internal val label: (String) -> String,
) {
    val today: DayTotal get() = days.last()
    val hasData: Boolean get() = weekMs > 0L

    fun app(pkg: String): AppDetail {
        val mine = sessions.filter { it.pkg == pkg }
        val t0 = UsagePages.dayStart(Analytics.day(now, zone), zone)
        val d0 = UsagePages.dayStart(days.first().day, zone)
        val rows = Analytics.daily(mine, zone)
        val perDay = days.map { d -> rows.filter { it.day == d.day }.sumOf { it.foregroundMs } }
        val todayRow = rows.firstOrNull { it.day == days.last().day }
        val weekSessions = mine.filter { it.start >= d0 }
        return AppDetail(
            pkg, AppName.clean(label(pkg), pkg), perDay.last(), perDay.sum(),
            Analytics.hourly(UsagePages.clipFrom(mine, t0), zone), perDay,
            todayRow?.opens ?: 0, todayRow?.checks ?: 0,
            mine.filter { it.start >= t0 }.maxOfOrNull { it.durationMs } ?: 0L,
            if (weekSessions.isEmpty()) 0L else weekSessions.sumOf { it.durationMs } / weekSessions.size,
        )
    }
}

object UsagePages {
    private const val MIN = 60_000L
    const val PICKUP_GAP_MS = 2 * MIN

    fun dayStart(d: LocalDate, zone: ZoneId): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Sessions cut so nothing before [from] counts. */
    fun clipFrom(s: List<Session>, from: Long): List<Session> =
        s.filter { it.end > from }.map { if (it.start < from) it.copy(start = from) else it }

    /** Milliseconds of [s] inside [from, to). */
    fun overlapMs(s: List<Session>, from: Long, to: Long): Long =
        s.sumOf { (minOf(it.end, to) - maxOf(it.start, from)).coerceAtLeast(0L) }

    fun build(all: List<Session>, now: Long, zone: ZoneId, label: (String) -> String, exclude: (String) -> Boolean = { false }): PagesData {
        val ss = all.filter { !exclude(it.pkg) }.sortedBy { it.start }
        val today = Analytics.day(now, zone)
        val t0 = dayStart(today, zone)
        val daily = Analytics.daily(ss, zone)
        val byDay = daily.groupBy { it.day }
        fun name(pkg: String) = AppName.clean(label(pkg), pkg)
        fun totals(rows: List<AppDay>) = rows.groupBy { it.pkg }.map { (pkg, r) ->
            AppTotal(pkg, name(pkg), r.sumOf { it.foregroundMs }, r.sumOf { it.opens }, r.sumOf { it.checks })
        }.filter { it.ms > 0 }.sortedByDescending { it.ms }

        // Pickups: a session that starts 2 minutes or more after anything else was on screen. An estimate, shown as "about".
        val pickups = HashMap<LocalDate, Int>()
        var prevEnd = Long.MIN_VALUE / 2
        for (s in ss) {
            if (s.start - prevEnd >= PICKUP_GAP_MS) pickups.merge(Analytics.day(s.start, zone), 1, Int::plus)
            prevEnd = maxOf(prevEnd, s.end)
        }

        val dayList = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val days = dayList.map { d ->
            val r = byDay[d].orEmpty()
            DayTotal(d, r.sumOf { it.foregroundMs }, r.sumOf { it.opens }, r.sumOf { it.checks }, pickups[d] ?: 0)
        }
        val prevDays = (13 downTo 7).map { today.minusDays(it.toLong()) }.map { d -> byDay[d].orEmpty().sumOf { it.foregroundMs } }
        val prev = if (prevDays.count { it > 0 } >= 3) prevDays.sum() else null

        // Usual time by now: the same stretch of the clock on the 7 days before.
        val elapsed = now - t0
        val usualDays = (1..7).map { k ->
            val from = dayStart(today.minusDays(k.toLong()), zone)
            from to overlapMs(ss, from, from + elapsed)
        }.filter { it.second > 0 }
        val usual = if (elapsed >= 2 * 3_600_000L && usualDays.size >= 3) usualDays.sumOf { it.second } / usualDays.size else null
        val pickUsualDays = dayList.dropLast(1).map { pickups[it] ?: 0 }.filter { it > 0 }
        val pickUsual = if (pickUsualDays.size >= 3) pickUsualDays.sum() / pickUsualDays.size else null

        // Nights: 23:00 to 05:00. The last window may still be running.
        val nights = (7 downTo 0).map { k ->
            val start = today.minusDays(k.toLong()).atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
            val end = today.minusDays(k.toLong() - 1).atTime(5, 0).atZone(zone).toInstant().toEpochMilli()
            Triple(start, end, k)
        }.filter { it.first < now }.takeLast(7).map { (s, e, _) -> ((overlapMs(ss, s, minOf(e, now)) + MIN / 2) / MIN).toInt() }

        val weekStart = dayStart(dayList.first(), zone)
        val weekSessions = ss.filter { it.start >= weekStart }
        val bursts = ArrayList<Burst>()
        weekSessions.groupBy { it.pkg }.forEach { (pkg, list) ->
            val starts = list.map { it.start }.sorted()
            var runStart = 0
            for (i in 1..starts.size) {
                val broke = i == starts.size || starts[i] - starts[i - 1] > 10 * MIN
                if (broke) {
                    val n = i - runStart
                    if (n >= 4) bursts += Burst(pkg, name(pkg), n, starts[runStart], (((starts[i - 1] - starts[runStart]) / MIN).toInt()).coerceAtLeast(1))
                    runStart = i
                }
            }
        }
        val long = weekSessions.sortedByDescending { it.durationMs }.take(5).map { LongSession(it.pkg, name(it.pkg), it.durationMs, it.start) }

        return PagesData(
            now = now, zone = zone,
            hoursToday = Analytics.hourly(clipFrom(ss, t0), zone),
            todayMs = days.last().ms, usualByNowMs = usual,
            days = days, weekMs = days.sumOf { it.ms }, prevWeekMs = prev,
            topToday = totals(byDay[today].orEmpty()),
            topWeek = totals(daily.filter { it.day >= dayList.first() && it.day <= today }),
            nights = nights,
            bursts = bursts.sortedByDescending { it.opens }.take(5),
            longSessions = long,
            longestToday = ss.filter { it.start >= t0 }.maxByOrNull { it.durationMs }?.let { LongSession(it.pkg, name(it.pkg), it.durationMs, it.start) },
            pickupsUsual = pickUsual,
            dayTop = dayList.associateWith { d -> totals(byDay[d].orEmpty()).take(3) },
            sessions = ss, label = label,
        )
    }
}
