package com.ajstudio.pomodecklauncher.domain

import java.time.DayOfWeek
import java.time.ZoneId

object PartOfDay {
    fun of(hour: Int) = when (hour) {
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..21 -> "evening"
        else -> "late night"
    }

    fun dayType(now: Long, zone: ZoneId): String =
        if (Analytics.day(now, zone).dayOfWeek.let { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY }) "weekend" else "weekday"
}

/** What changed since the last live line, kept in the phone's meta table as "min|top label". */
data class DigestSnap(val todayMin: Int, val top: String) {
    fun encode() = "$todayMin|${top.replace('|', ' ')}"
    companion object {
        const val KEY = "live.snap"
        fun decode(s: String?): DigestSnap? {
            val p = s?.split("|", limit = 2)?.takeIf { it.size == 2 } ?: return null
            return p[0].toIntOrNull()?.let { DigestSnap(it, p[1]) }
        }
    }
}

/**
 * A short summary of real behaviour, built on the phone from the same data as the usage pages. It is only
 * ever put in a prompt for the on-phone model (or turned into a fact line); it never goes to the cloud.
 */
data class UsageDigest(
    val todayMin: Int,
    val usualMin: Int?,
    val deltaPct: Int?,
    val lateMin: Int,
    val lateNights: Int,
    val nightCount: Int,
    val repeat: Burst?,
    val checks: Int,
    val opens: Int,
    val longest: Pair<String, Int>?,
    val top: List<Pair<String, Int>>,
    val pickups: Int,
    val pickupsUsual: Int?,
    val sinceAddedMin: Int?,
    val sinceTopSame: Boolean?,
    val partOfDay: String,
    val dayType: String,
) {
    val isEmpty get() = todayMin == 0 && top.isEmpty()

    /** The app names that appear in [text], so a reply may use them and no others. */
    fun labels(): Set<String> = (top.map { it.first } + listOfNotNull(longest?.first, repeat?.label)).toSet()

    /** Key=value lines, hard-capped so the whole prompt stays small. */
    fun text(): String {
        val l = ArrayList<String>()
        l += "today=${todayMin}m" + (usualMin?.let { " usual=${it}m" + (deltaPct?.let { d -> " (${if (d >= 0) "+" else ""}$d%)" } ?: "") } ?: "")
        if (lateMin > 0 || lateNights > 0) l += "late=${lateMin}m after 23:00, nights=$lateNights/$nightCount"
        repeat?.let { l += "repeat=${it.label} x${it.opens} in ${it.spanMin}m" }
        if (opens > 0) l += "quick_checks=$checks of $opens opens"
        longest?.let { l += "longest=${it.first} ${it.second}m" }
        if (top.isNotEmpty()) l += "top=" + top.joinToString(", ") { "${it.first} ${it.second}m" }
        if (pickups > 0) l += "pickups=about $pickups" + (pickupsUsual?.let { " (usual $it)" } ?: "")
        if (sinceAddedMin != null) l += "since_last=+${sinceAddedMin}m" + (sinceTopSame?.let { if (it) ", same top app" else ", top app changed" } ?: "")
        var out = l.joinToString("\n")
        while (out.length > MAX_CHARS && l.size > 1) { l.removeAt(l.size - 1); out = l.joinToString("\n") }
        return out.take(MAX_CHARS)
    }

    fun snap() = DigestSnap(todayMin, top.firstOrNull()?.first.orEmpty())

    companion object {
        const val MAX_CHARS = 700

        private fun min(ms: Long) = ((ms + 30_000) / 60_000).toInt()

        fun from(p: PagesData, prev: DigestSnap? = null): UsageDigest {
            val t = p.today
            val usual = p.usualByNowMs?.let(::min)
            val delta = if (usual != null && usual > 0) Math.round((min(p.todayMs) - usual) * 100.0 / usual).toInt() else null
            val t0 = UsagePages.dayStart(Analytics.day(p.now, p.zone), p.zone)
            val top = p.topToday.take(3).map { it.label to min(it.ms) }
            val topLabel = top.firstOrNull()?.first.orEmpty()
            val todayMin = min(p.todayMs)
            return UsageDigest(
                todayMin = todayMin, usualMin = usual, deltaPct = delta,
                lateMin = p.nights.lastOrNull() ?: 0, lateNights = p.nights.count { it >= 10 }, nightCount = p.nights.size,
                repeat = p.bursts.filter { it.startMs >= t0 }.maxByOrNull { it.opens },
                checks = t.checks, opens = t.opens,
                longest = p.longestToday?.let { it.label to min(it.ms) },
                top = top, pickups = t.pickups, pickupsUsual = p.pickupsUsual,
                sinceAddedMin = prev?.let { (todayMin - it.todayMin).coerceAtLeast(0) },
                sinceTopSame = prev?.let { it.top == topLabel },
                partOfDay = PartOfDay.of(java.time.Instant.ofEpochMilli(p.now).atZone(p.zone).hour),
                dayType = PartOfDay.dayType(p.now, p.zone),
            )
        }

        fun build(sessions: List<Session>, now: Long, zone: ZoneId, label: (String) -> String, exclude: (String) -> Boolean = { false }, prev: DigestSnap? = null) =
            from(UsagePages.build(sessions, now, zone, label, exclude), prev)

        /** A digest with nothing in it, for a phone with no Usage access. */
        fun empty(now: Long, zone: ZoneId) = UsageDigest(0, null, null, 0, 0, 0, null, 0, 0, null, emptyList(), 0, null, null, null,
            PartOfDay.of(java.time.Instant.ofEpochMilli(now).atZone(zone).hour), PartOfDay.dayType(now, zone))
    }
}
