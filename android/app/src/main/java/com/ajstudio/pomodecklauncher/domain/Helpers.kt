package com.ajstudio.pomodecklauncher.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/**
 * What a helper may do. The set is closed on purpose: say a line, show a card, or ask.
 * There is no action that hides, locks or changes an app by itself.
 */
enum class HelperAction { SAY, CARD, ASK_REST }

/**
 * One rule that reads as a sentence: "At 22:00 on weekdays, Pomo will say goodnight."
 * For [HelperAction.ASK_REST], [text] is the app's name and [pkg] its package.
 */
data class Helper(
    val id: Long,
    val hour: Int,
    val minute: Int,
    val days: Set<DayOfWeek>,
    val action: HelperAction,
    val text: String,
    val pkg: String? = null,
    val enabled: Boolean = true,
    /** When this rule last spoke (or was created), so it never fires for a time before that. */
    val lastFired: Long = 0,
    val created: Long = 0,
)

object Days {
    val WEEKDAYS: Set<DayOfWeek> = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
    val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    val ALL: Set<DayOfWeek> = DayOfWeek.entries.toSet()

    fun toMask(days: Set<DayOfWeek>): Int = days.fold(0) { m, d -> m or (1 shl (d.value - 1)) }
    fun fromMask(mask: Int): Set<DayOfWeek> = DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()

    /** "every day", "on weekdays", "on weekends", or "on Mon, Wed". */
    fun label(days: Set<DayOfWeek>): String = when {
        days == ALL -> "every day"
        days == WEEKDAYS -> "on weekdays"
        days == WEEKEND -> "on weekends"
        days.isEmpty() -> "on no days"
        else -> "on " + days.sortedBy { it.value }.joinToString(", ") { it.name.take(1) + it.name.drop(1).take(2).lowercase() }
    }
}

object Helpers {
    fun time(h: Helper) = "%02d:%02d".format(h.hour, h.minute)

    /** The whole rule as one sentence. */
    fun sentence(h: Helper): String {
        val what = when (h.action) {
            HelperAction.SAY -> "say \u201C${h.text}\u201D"
            HelperAction.CARD -> "show a card: \u201C${h.text}\u201D"
            HelperAction.ASK_REST -> "ask if ${h.text} can rest"
        }
        return "At ${time(h)} ${Days.label(h.days)}, Pomo will $what."
    }

    /** What Pomo says when the rule fires. */
    fun line(h: Helper): String = when (h.action) {
        HelperAction.ASK_REST -> "Want to give ${h.text} a rest? I can make it slip away from your finger before it opens."
        else -> h.text
    }

    fun valid(h: Helper) = h.days.isNotEmpty() && h.hour in 0..23 && h.minute in 0..59 && h.text.isNotBlank() &&
        (h.action != HelperAction.ASK_REST || !h.pkg.isNullOrBlank())

    /**
     * The first time after [after] this rule is due, in wall-clock time of [zone] (epoch millis).
     * Built from a local date and time, so daylight saving cannot skip or repeat a day: a time
     * that does not exist (spring forward) lands just after the gap, and one that happens twice
     * (fall back) uses the first.
     */
    fun nextFire(h: Helper, after: Long, zone: ZoneId): Long? {
        if (h.days.isEmpty()) return null
        val first = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
        for (i in 0..7L) {
            val d = first.plusDays(i)
            if (d.dayOfWeek !in h.days) continue
            val t = d.atTime(h.hour, h.minute).atZone(zone).toInstant().toEpochMilli()
            if (t > after) return t
        }
        return null
    }

    /** The soonest fire time of any enabled rule after [now], or null. */
    fun nextWake(all: List<Helper>, now: Long, zone: ZoneId): Long? =
        all.filter { it.enabled }.mapNotNull { nextFire(it, now, zone) }.minOrNull()

    const val STALE_MS = 6 * 60 * 60_000L

    /**
     * Which rules are due now. A rule is due when its next fire time after [Helper.lastFired] has passed.
     * One that passed more than [STALE_MS] ago is skipped quietly (a goodnight at lunch time is wrong).
     * The caller marks both lists as fired at [now], so each fire time counts once.
     */
    fun check(all: List<Helper>, now: Long, zone: ZoneId): Due {
        val fire = ArrayList<Helper>(); val skip = ArrayList<Helper>()
        for (h in all) {
            if (!h.enabled) continue
            val f = nextFire(h, h.lastFired, zone) ?: continue
            if (f > now) continue
            if (now - f <= STALE_MS) fire += h else skip += h
        }
        return Due(fire, skip)
    }

    data class Due(val fire: List<Helper>, val skip: List<Helper>)
}

/** Where helpers live. The phone's database implements it; tests use [InMemoryHelperStore]. */
interface HelperStore {
    fun helpers(): List<Helper>
    fun save(h: Helper): Long
    fun delete(id: Long)
    fun setEnabled(id: Long, on: Boolean)
    fun markFired(id: Long, at: Long)
    fun clearHelpers()
}

class InMemoryHelperStore : HelperStore {
    private val items = ArrayList<Helper>()
    private var next = 1L
    override fun helpers() = items.toList()
    override fun save(h: Helper): Long {
        val id = if (h.id > 0) h.id else next++
        items.removeAll { it.id == id }
        items += h.copy(id = id)
        return id
    }
    override fun delete(id: Long) { items.removeAll { it.id == id } }
    override fun setEnabled(id: Long, on: Boolean) { update(id) { it.copy(enabled = on) } }
    override fun markFired(id: Long, at: Long) { update(id) { it.copy(lastFired = at) } }
    override fun clearHelpers() { items.clear() }
    private fun update(id: Long, f: (Helper) -> Helper) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = f(items[i])
    }
}
