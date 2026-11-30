package com.ajstudio.pomodecklauncher.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/**
 * "For now": which apps this person is likely to want at this moment, and the habits behind it.
 * Pure functions of sessions, the clock and app roles. No Android, no network, no model. Usage stays on the phone.
 *
 * Score of an app = how often it was opened around this hour on a like day (28 days, half-life 7 days)
 * + 1.5 x how often it followed the app just left (opened within 3 minutes), times a small boost when it is pinned.
 * Time sinks (a distraction role, or anything TimeWaste flags) are never suggested. Same input, same order.
 */
object Predict {
    const val LOOK_BACK_MS = 28L * 86_400_000
    const val HALF_LIFE_MS = 7L * 86_400_000
    const val CHAIN_GAP_MS = 3L * 60_000
    const val JUST_LEFT_MS = 10L * 60_000
    const val MAX_PICKS = 4
    /** An app needs about two to three recent opens around this hour (or a steady chain) to count as a confident pick. */
    const val MIN_SCORE = 2.0
    /** The row shows only with at least this many confident picks. */
    const val MIN_SHOWN = 2
    const val MIN_LEAVES = 2.0
    const val TRANS_WEIGHT = 1.5
    const val PIN_BOOST = 1.15
    const val MUTE_MS = 7L * 86_400_000
    const val MUTE_KEY = "fornow.muted"

    enum class WhyKind { HOUR, AFTER }

    /** The fact behind a pick: the hour it is usually opened, or the app it usually follows. */
    data class Why(val kind: WhyKind, val hour: Int = 0, val from: String? = null)

    data class Pick(val pkg: String, val score: Double, val why: Why)

    fun hourText(hour: Int): String {
        val h = ((hour % 24) + 24) % 24
        val n = if (h % 12 == 0) 12 else h % 12
        return "$n ${if (h < 12) "am" else "pm"}"
    }

    /** One plain fact line for the bubble. [label] turns a package into its name. */
    fun line(why: Why, label: (String) -> String): String = when (why.kind) {
        WhyKind.HOUR -> "You often open this around ${hourText(why.hour)}."
        WhyKind.AFTER -> "You often open this after ${label(why.from.orEmpty())}."
    }

    private fun decay(ageMs: Long) = Math.pow(0.5, ageMs.coerceAtLeast(0).toDouble() / HALF_LIFE_MS)

    private fun isHome(pkg: String, ignore: Set<String>) = pkg in ignore || pkg.contains("launcher", ignoreCase = true)

    private fun weekend(d: DayOfWeek) = d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY

    /**
     * The top picks for [now], best first (at most [MAX_PICKS]), only the confident ones.
     * [eligible] is what may be suggested (installed, shown). [skip] never is (dock, hidden, haunted, ghosts).
     * [muted] maps a package to the time its mute ends. [pinned] are apps the person put in a section.
     */
    fun picks(
        sessions: List<Session>, now: Long, zone: ZoneId, role: (String) -> AppRole,
        eligible: Set<String>, skip: Set<String> = emptySet(), pinned: Set<String> = emptySet(),
        muted: Map<String, Long> = emptyMap(), ignore: Set<String> = emptySet(),
    ): List<Pick> {
        val from = now - LOOK_BACK_MS
        val all = sessions.filter { it.start >= from && it.start <= now }.sortedBy { it.start }
        val s = all.filter { !isHome(it.pkg, ignore) }
        if (s.isEmpty()) return emptyList()
        val nowT = Instant.ofEpochMilli(now).atZone(zone)
        val nowHour = nowT.hour; val nowDow = nowT.dayOfWeek

        val barred = HashSet<String>()
        barred += skip
        muted.forEach { (p, until) -> if (until > now) barred += p }
        s.map { it.pkg }.distinct().forEach { if (role(it) == AppRole.DISTRACTION) barred += it }
        TimeWaste.evaluate(all, now, zone, role) { it }.forEach { h -> h.pkg?.let(barred::add) }

        // Hour and weekday: opens near this hour on this weekday count most, the same kind of day most of that, others less.
        val hourMass = HashMap<String, Double>()
        val hourAt = HashMap<String, DoubleArray>()
        for (x in s) {
            val t = Instant.ofEpochMilli(x.start).atZone(zone)
            val d = Math.abs(t.hour - nowHour).let { minOf(it, 24 - it) }
            val hf = when (d) { 0 -> 1.0; 1 -> 0.5; else -> 0.0 }
            val w = decay(now - x.start)
            hourAt.getOrPut(x.pkg) { DoubleArray(24) }[t.hour] += w
            if (hf == 0.0) continue
            val df = if (t.dayOfWeek == nowDow) 1.0 else if (weekend(t.dayOfWeek) == weekend(nowDow)) 0.7 else 0.3
            hourMass.merge(x.pkg, w * hf * df, Double::plus)
        }

        // Chains: B opened within 3 minutes after leaving A (the home screen in between does not count).
        val leaves = HashMap<String, Double>()
        val pair = HashMap<String, HashMap<String, Double>>()
        for (i in s.indices) {
            val a = s[i]
            val w = decay(now - a.end)
            leaves.merge(a.pkg, w, Double::plus)
            val b = s.getOrNull(i + 1) ?: continue
            if (b.pkg != a.pkg && b.start - a.end in 0..CHAIN_GAP_MS) pair.getOrPut(a.pkg) { HashMap() }.merge(b.pkg, decay(now - b.start), Double::plus)
        }
        val last = s.last()
        val justLeft = last.takeIf { now - it.end <= JUST_LEFT_MS && (leaves[it.pkg] ?: 0.0) >= MIN_LEAVES }?.pkg
        val follows = justLeft?.let { pair[it] }.orEmpty()
        val leaveW = justLeft?.let { leaves[it] } ?: 1.0

        val out = ArrayList<Pick>()
        for (pkg in s.map { it.pkg }.distinct()) {
            if (pkg in barred || pkg !in eligible || pkg == justLeft) continue
            val hour = hourMass[pkg] ?: 0.0
            val pw = follows[pkg] ?: 0.0
            val trans = TRANS_WEIGHT * pw * (pw / leaveW)
            var score = hour + trans
            if (pkg in pinned) score *= PIN_BOOST
            if (score < MIN_SCORE) continue
            val why = if (trans > hour && justLeft != null) Why(WhyKind.AFTER, from = justLeft)
                else Why(WhyKind.HOUR, hour = hourAt[pkg]?.withIndex()?.maxByOrNull { it.value }?.index ?: nowHour)
            out += Pick(pkg, Math.round(score * 1e6) / 1e6, why)
        }
        return out.sortedWith(compareBy<Pick>({ -it.score }, { it.pkg })).take(MAX_PICKS)
    }

    /** What the row shows: the picks, or nothing when there are fewer than [MIN_SHOWN]. */
    fun shown(picks: List<Pick>): List<Pick> = if (picks.size >= MIN_SHOWN) picks else emptyList()

    // --- "Not this one": a mute lasts 7 days and is kept as "pkg=until;pkg=until" ---
    fun mute(map: Map<String, Long>, pkg: String, now: Long): Map<String, Long> = active(map, now) + (pkg to now + MUTE_MS)

    fun active(map: Map<String, Long>, now: Long): Map<String, Long> = map.filterValues { it > now }

    fun encode(map: Map<String, Long>) = map.entries.sortedBy { it.key }.joinToString(";") { "${it.key}=${it.value}" }

    fun decode(raw: String?): Map<String, Long> =
        raw.orEmpty().split(";").mapNotNull { p -> p.split("=").takeIf { it.size == 2 }?.let { (k, v) -> v.toLongOrNull()?.let { k to it } } }.toMap()

    // --- "Your patterns" ---
    data class Habit(val label: String, val value: String, val detail: String)

    /** The top habits found in the last 28 days with real numbers: peak hour, the most common app chain, opens per day. */
    fun habits(sessions: List<Session>, now: Long, zone: ZoneId, label: (String) -> String, ignore: Set<String> = emptySet()): List<Habit> {
        val s = sessions.filter { it.start >= now - LOOK_BACK_MS && it.start <= now && !isHome(it.pkg, ignore) }.sortedBy { it.start }
        val out = ArrayList<Habit>()
        if (s.size >= 10) {
            val hist = IntArray(24)
            s.forEach { hist[Instant.ofEpochMilli(it.start).atZone(zone).hour]++ }
            val h = hist.withIndex().maxWith(compareBy<IndexedValue<Int>>({ it.value }, { -it.index })).index
            out += Habit("Peak hour", "%02d:00 to %02d:00".format(h, (h + 1) % 24), "${hist[h]} of ${s.size} opens, ${hist[h] * 100 / s.size}%")
        }
        val chains = HashMap<Pair<String, String>, Int>()
        for (i in 0 until s.size - 1) {
            val a = s[i]; val b = s[i + 1]
            if (a.pkg != b.pkg && b.start - a.end in 0..CHAIN_GAP_MS) chains.merge(a.pkg to b.pkg, 1, Int::plus)
        }
        chains.entries.sortedWith(compareBy({ -it.value }, { it.key.first }, { it.key.second })).firstOrNull()?.takeIf { it.value >= 3 }?.let {
            out += Habit("Most common chain", "${label(it.key.first)} then ${label(it.key.second)}", "${it.value} times in 4 weeks")
        }
        val days = s.filter { it.start >= now - 14L * 86_400_000 }.groupBy { Instant.ofEpochMilli(it.start).atZone(zone).toLocalDate() }
        if (days.size >= 3) {
            val per = days.values.sumOf { it.size } / days.size
            out += Habit("Opens per day", "$per", "average over ${days.size} days")
        }
        return out.take(3)
    }
}
