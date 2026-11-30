package com.ajstudio.pomodecklauncher.widget.connector

import java.time.Instant
import java.time.ZoneId

/**
 * How often calls may happen: 200 a widget and 1,000 in all per day, and one per call per minute. Pure.
 * A count is one text per widget, "yyyymmdd:count", so a new day starts at zero and no old keys pile up.
 */
object CallCaps {
    const val PER_WIDGET_DAY = 200
    const val TOTAL_DAY = 1000
    const val MIN_GAP_MS = 60_000L

    fun day(now: Long, zone: ZoneId): String = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString().replace("-", "")

    fun count(raw: String?, day: String): Int {
        val p = raw?.split(":") ?: return 0
        return if (p.size == 2 && p[0] == day) p[1].toIntOrNull()?.coerceAtLeast(0) ?: 0 else 0
    }

    fun bump(raw: String?, day: String) = "$day:${count(raw, day) + 1}"

    /** Null when one more call is allowed, else why not. [lastAt] is when this same call last went out. */
    fun check(widgetToday: Int, totalToday: Int, lastAt: Long?, now: Long): ConnFail? = when {
        widgetToday >= PER_WIDGET_DAY || totalToday >= TOTAL_DAY -> ConnFail.CAP_DAY
        lastAt != null && now - lastAt < MIN_GAP_MS -> ConnFail.CAP_MIN
        else -> null
    }
}
