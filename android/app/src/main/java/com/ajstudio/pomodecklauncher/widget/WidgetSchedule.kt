package com.ajstudio.pomodecklauncher.widget

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * When a widget refreshes. Pure. The background job runs about every [MIN_MINUTES] at the fastest (the system may delay it);
 * the same rules decide the lazy refresh that runs when a widget is shown, which is the path that works on phones that stop background work.
 */
object WidgetSchedule {
    const val MIN_MINUTES = 15

    fun clampPeriod(everyMin: Int) = everyMin.coerceAtLeast(MIN_MINUTES)

    fun hasCall(spec: WidgetSpec, action: String) = spec.stepsOf(action).any { it.op == "call" }

    /** The background period in minutes: the fastest schedule whose action holds a call. Null when nothing needs the network. */
    fun periodMinutes(spec: WidgetSpec): Int? =
        spec.schedules.filter { hasCall(spec, it.action) }.minOfOrNull { clampPeriod(it.everyMin) }

    /** True when this schedule has not run for its interval, or its daily time has passed since the last run. [last] is null for never. */
    fun due(s: Schedule, last: Long?, now: Long, zone: ZoneId): Boolean {
        if (last == null) return true
        if (now - last >= clampPeriod(s.everyMin) * 60_000L) return true
        val at = s.dailyAt?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return false
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        var mark = today.atTime(at).atZone(zone).toInstant().toEpochMilli()
        if (mark > now) mark = today.minusDays(1).atTime(at).atZone(zone).toInstant().toEpochMilli()
        return last < mark
    }

    /** The first due schedule's action that holds a call, or null. */
    fun dueAction(spec: WidgetSpec, last: Long?, now: Long, zone: ZoneId): String? =
        spec.schedules.firstOrNull { hasCall(spec, it.action) && due(it, last, now, zone) }?.action
}
