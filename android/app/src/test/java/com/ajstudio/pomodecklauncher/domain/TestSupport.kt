package com.ajstudio.pomodecklauncher.domain

import java.time.LocalDateTime
import java.time.ZoneId

val UTC: ZoneId = ZoneId.of("UTC")
const val MIN = 60_000L
const val HOUR = 60 * MIN

/** Epoch millis for a UTC wall-clock time on 2026-11-[day]. */
fun at(day: Int, hour: Int, minute: Int = 0, second: Int = 0): Long =
    LocalDateTime.of(2026, 11, day, hour, minute, second).atZone(UTC).toInstant().toEpochMilli()

fun fg(pkg: String, ts: Long) = UsageEvent(pkg, EventType.FOREGROUND, ts)
fun bg(pkg: String, ts: Long) = UsageEvent(pkg, EventType.BACKGROUND, ts)
fun off(ts: Long) = UsageEvent(UsageEvent.ANY, EventType.SCREEN_OFF, ts)

/** Adds an open/close pair to the store. */
fun InMemoryStore.use(pkg: String, start: Long, durationMs: Long) {
    addEvents(listOf(fg(pkg, start), bg(pkg, start + durationMs)))
}
