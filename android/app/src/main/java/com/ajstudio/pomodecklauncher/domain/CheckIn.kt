package com.ajstudio.pomodecklauncher.domain

import java.time.ZoneId

/** A short Pomo line waiting for the next time home is shown. */
data class QueuedLine(val at: Long, val rule: String, val text: String)

/**
 * Rules for background check-ins. Pure: the worker passes in what it read. No model runs in the
 * background, so everything here is plain code and plain text.
 */
object CheckIn {
    const val KEY_ON = "checkin.enabled"
    const val KEY_RUNS = "checkin.runs"
    const val KEY_QUEUE = "checkin.queue"
    fun lastKey(rule: String) = "checkin.last.$rule"

    /** Runs that may do work per day. The worker wakes every 3 hours, so this is the real limit. */
    const val DAILY_CAP = 4
    const val COOLDOWN_MS = 6 * 3_600_000L
    const val MAX_QUEUED = 3
    const val LINE_LIFE_MS = 24 * 3_600_000L

    /** On unless the person turned it off. Rules only, so it is safe to default on. */
    fun isOn(meta: (String) -> String?) = meta(KEY_ON) != "0"

    enum class Skip { OFF, NO_USAGE_ACCESS, DAILY_CAP }

    fun gate(on: Boolean, usageAccess: Boolean, runsToday: Int, cap: Int = DAILY_CAP): Skip? = when {
        !on -> Skip.OFF
        !usageAccess -> Skip.NO_USAGE_ACCESS
        runsToday >= cap -> Skip.DAILY_CAP
        else -> null
    }

    /** "2026-11-29:2" holds the count for one day. Another day reads as zero. */
    fun runsToday(stored: String?, now: Long, zone: ZoneId): Int {
        val p = stored?.split(":")?.takeIf { it.size == 2 } ?: return 0
        return if (p[0] == Analytics.day(now, zone).toString()) p[1].toIntOrNull() ?: 0 else 0
    }

    fun bumpRuns(stored: String?, now: Long, zone: ZoneId) = "${Analytics.day(now, zone)}:${runsToday(stored, now, zone) + 1}"

    fun cooledDown(lastAt: String?, now: Long) = lastAt?.toLongOrNull()?.let { now - it >= COOLDOWN_MS } ?: true

    /** The first hit whose rule is not cooling down, or null. */
    fun pick(hits: List<WasteHit>, last: (String) -> String?, now: Long): WasteHit? = hits.firstOrNull { cooledDown(last(it.rule), now) }

    fun encode(q: List<QueuedLine>) = q.joinToString("\n") { "${it.at}\t${it.rule}\t${it.text.replace(Regex("[\\t\\n]"), " ")}" }

    fun decode(s: String?): List<QueuedLine> = s.orEmpty().lines().mapNotNull { l ->
        val p = l.split("\t", limit = 3)
        if (p.size == 3) p[0].toLongOrNull()?.let { QueuedLine(it, p[1], p[2]) } else null
    }

    fun live(q: List<QueuedLine>, now: Long) = q.filter { now - it.at < LINE_LIFE_MS }

    /** Adds a line. One per rule, newest [MAX_QUEUED] kept, old lines dropped. */
    fun add(q: List<QueuedLine>, line: QueuedLine): List<QueuedLine> =
        (live(q, line.at).filter { it.rule != line.rule } + line).takeLast(MAX_QUEUED)

    /** The oldest live line, and what is left. */
    fun take(q: List<QueuedLine>, now: Long): Pair<QueuedLine?, List<QueuedLine>> {
        val l = live(q, now)
        return l.firstOrNull() to l.drop(1)
    }
}
