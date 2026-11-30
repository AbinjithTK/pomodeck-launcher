package com.ajstudio.pomodecklauncher.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Quiet Pomo: pure rules. Nothing here reads the phone or the database.
 * Stored as one meta key, [META_KEY], in epoch milliseconds (0 or missing means off).
 * Wiring (the gate in HomeViewModel.say, overlay lines, check-in runs) is slice G2.
 *
 * shortcut: one fixed morning hour and no schedule. Upgrade only if people ask for "quiet on weekdays".
 */
object Quiet {
    /** Starts with "pomo." so Delete everything wipes it once `pomo.` is in META_PREFIXES (S1 hand-off). */
    const val META_KEY = "pomo.quiet_until"

    /** Default length when turned on during the day. */
    const val DEFAULT_MINUTES = 120

    /** Turned on at or after this hour, Quiet lasts until the next [MORNING_HOUR]. */
    const val EVENING_START_HOUR = 21

    /** The one end-of-night hour. Tidy and agent quiet hours should read this constant, not their own. */
    const val MORNING_HOUR = 7

    private val clock = DateTimeFormatter.ofPattern("HH:mm")

    /** Stored text to epoch milliseconds. Missing, blank or not a positive number means off (0). */
    fun parse(raw: String?): Long = raw?.trim()?.toLongOrNull()?.takeIf { it > 0 } ?: 0L

    fun active(until: Long, now: Long): Boolean = until > now

    /** When Quiet ends if it is turned on at [now]: two hours, or the next morning when started in the evening. */
    fun startUntil(now: Long, zone: ZoneId): Long {
        val at = Instant.ofEpochMilli(now).atZone(zone)
        if (at.hour < EVENING_START_HOUR) return now + DEFAULT_MINUTES * 60_000L
        return at.toLocalDate().plusDays(1).atTime(MORNING_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
    }

    /** A tap on Quiet: off when it is on, on when it is off. Returns the new stored value. */
    fun toggle(until: Long, now: Long, zone: ZoneId): Long = if (active(until, now)) 0L else startUntil(now, zone)

    /**
     * A focus round sets Quiet to the later of the two ends, so a round never shortens a longer Quiet.
     * With no round (focusEnd 0 or past) Quiet is unchanged.
     */
    fun withFocus(until: Long, focusEnd: Long, now: Long): Long =
        if (focusEnd > now) maxOf(until, focusEnd) else until

    /** "Off", "Until 11:40", or "Until tomorrow 07:00" when it ends on another day. */
    fun stateLine(until: Long, now: Long, zone: ZoneId): String {
        if (!active(until, now)) return "Off"
        val end = Instant.ofEpochMilli(until).atZone(zone)
        val today: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return if (end.toLocalDate() == today) "Until " + clock.format(end) else "Until tomorrow " + clock.format(end)
    }

    /** Where a line can come from. */
    enum class Channel(val silenced: Boolean) {
        /** Unasked bubble lines: idle, notice, reaction, daily nudge, ghost hop line. */
        BUBBLE_LINE(true),
        /** Lines on the floating Pomo. */
        FLOATING_LINE(true),
        /** Check-in notifications and the layout and tidy suggestions. */
        CHECKIN(true),
        TIDY_SUGGESTION(true),
        LAYOUT_SUGGESTION(true),
        /** Reading an unasked line aloud. */
        READ_ALOUD_UNASKED(true),

        /** Never silenced: the person asked, set it, or it protects a limit they chose. */
        TYPED_ANSWER(false),
        PAUSE_SCREEN(false),
        LIMIT_GATE(false),
        TASK_ALARM(false),
    }

    /** True when Quiet is on and this channel is one it silences. */
    fun silences(channel: Channel, until: Long, now: Long): Boolean = active(until, now) && channel.silenced

    /**
     * The bubble gate. A line the person started (a typed ask, its confirmation, a REPLY) always passes.
     * Everything unasked is held while Quiet is on, whatever its [Kind].
     */
    fun allowsLine(kind: Kind, startedByPerson: Boolean, until: Long, now: Long): Boolean =
        !active(until, now) || startedByPerson || kind == Kind.REPLY

    /** What a producer (check-in run, tidy, layout suggestion) does at [now]. */
    sealed class Run {
        object Now : Run()
        /** Do not run and do not spend the daily cap; try again at [at]. */
        data class Defer(val at: Long) : Run()
    }

    fun runDecision(channel: Channel, until: Long, now: Long): Run =
        if (silences(channel, until, now)) Run.Defer(until) else Run.Now

    /** A line that arrived while Quiet was on is stale after Quiet ends only if older than [maxAgeMs]. */
    fun keepDeferred(createdAt: Long, now: Long, maxAgeMs: Long = 6 * 60 * 60_000L): Boolean = now - createdAt <= maxAgeMs
}
