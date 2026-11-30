package com.ajstudio.pomodecklauncher.domain

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictTest {
    private val zone = ZoneOffset.UTC
    // A Wednesday evening.
    private val now = LocalDateTime.of(2026, 11, 25, 20, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val min = 60_000L

    private fun at(daysAgo: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 11, 25, hour, minute).minusDays(daysAgo.toLong()).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun s(pkg: String, daysAgo: Int, hour: Int, minute: Int = 0, mins: Int = 5) =
        Session(pkg, at(daysAgo, hour, minute), at(daysAgo, hour, minute) + mins * min)

    private fun daily(pkg: String, hour: Int, days: IntRange = 1..10, minute: Int = 0) = days.map { s(pkg, it, hour, minute) }

    private val neutral: (String) -> AppRole = { AppRole.NEUTRAL }

    private fun run(
        sessions: List<Session>, at: Long = now, role: (String) -> AppRole = neutral, eligible: Set<String>? = null,
        pinned: Set<String> = emptySet(), muted: Map<String, Long> = emptyMap(),
    ) = Predict.picks(sessions, at, zone, role, eligible ?: sessions.map { it.pkg }.toSet(), pinned = pinned, muted = muted, ignore = setOf("home"))

    @Test fun hourPatternRanksTheAppOpenedAtThisHour() {
        val ss = daily("a", 20) + daily("b", 8) + daily("c", 20, 1..3)
        val p = run(ss)
        assertEquals("a", p.first().pkg)
        assertEquals(Predict.Why(Predict.WhyKind.HOUR, hour = 20), p.first().why)
        assertFalse(p.any { it.pkg == "b" })
        // c has only three evening opens: below a, and if it shows it ranks after a.
        assertTrue(p.indexOfFirst { it.pkg == "c" } != 0)
    }

    @Test fun transitionRanksTheAppThatFollowsTheOneJustLeft() {
        // Every afternoon: x, then (through the home screen) y within a minute. z is only a morning app.
        val hist = (1..6).flatMap { d -> listOf(s("x", d, 14, 0, 10), s("home", d, 14, 10, 1), s("y", d, 14, 11)) } + daily("z", 8, 1..6)
        val today = s("x", 0, 20, 20, 8)
        val p = run(hist + today)
        assertEquals("y", p.first().pkg)
        assertEquals(Predict.Why(Predict.WhyKind.AFTER, from = "x"), p.first().why)
        assertFalse(p.any { it.pkg == "x" })
        // An hour later x is no longer "just left", so y drops out.
        assertFalse(run(hist + today, at = now + 60 * min).any { it.pkg == "y" })
    }

    @Test fun timeSinksAreNeverSuggested() {
        val ss = daily("game", 20) + daily("notes", 20)
        val p = run(ss, role = { if (it == "game") AppRole.DISTRACTION else AppRole.NEUTRAL })
        assertEquals(listOf("notes"), p.map { it.pkg })
        // An app TimeWaste flags (opened over and over just now) is out too, even with a strong evening habit.
        val loop = daily("loop", 20) + (0..5).map { s("loop", 0, 20, it * 4) }
        assertFalse(run(loop + daily("notes", 20)).any { it.pkg == "loop" })
    }

    @Test fun muteHidesForSevenDaysThenExpires() {
        val ss = daily("a", 20, 1..28) + daily("b", 20, 1..28)
        val m = Predict.mute(emptyMap(), "a", now)
        assertEquals(listOf("b"), run(ss, muted = m).map { it.pkg })
        assertEquals(now + Predict.MUTE_MS, m["a"])
        val later = now + Predict.MUTE_MS + 1
        assertTrue(Predict.active(m, later).isEmpty())
        // 7 days on, a is back (the same evening hour on a later Wednesday).
        assertEquals(setOf("a", "b"), run(ss, at = now + 7 * 86_400_000L + 1, muted = m).map { it.pkg }.toSet())
        assertEquals(m, Predict.decode(Predict.encode(m)))
        assertEquals(emptyMap<String, Long>(), Predict.decode("junk;a=x;=="))
    }

    @Test fun oneOpenIsNotConfident() {
        val one = listOf(s("a", 1, 20))
        assertTrue(run(one).isEmpty())
        val pick = Predict.Pick("a", 3.0, Predict.Why(Predict.WhyKind.HOUR, 20))
        assertEquals(emptyList<Predict.Pick>(), Predict.shown(listOf(pick)))
        assertEquals(2, Predict.shown(listOf(pick, pick.copy(pkg = "b"))).size)
        assertTrue(run(emptyList()).isEmpty())
    }

    @Test fun sameInputGivesTheSameOrderAndTiesGoByName() {
        val ss = daily("b", 20) + daily("a", 20) + daily("c", 20)
        val first = run(ss)
        assertEquals(listOf("a", "b", "c"), first.map { it.pkg })
        assertEquals(first, run(ss.reversed()))
        assertEquals(first, run(ss.shuffled(java.util.Random(7))))
        assertTrue(first.size <= Predict.MAX_PICKS)
        assertEquals(Predict.MAX_PICKS, run((1..6).flatMap { daily("p$it", 20) }).size)
    }

    @Test fun pinnedAppGetsASmallBoostOnly() {
        val ss = daily("a", 20) + daily("b", 20)
        assertEquals("a", run(ss).first().pkg)
        assertEquals("b", run(ss, pinned = setOf("b")).first().pkg)
        // The boost does not make an unconfident app confident.
        assertTrue(run(listOf(s("a", 1, 20)), pinned = setOf("a")).isEmpty())
    }

    @Test fun eligibleAndSkipLimitTheRow() {
        val ss = daily("a", 20) + daily("b", 20)
        assertEquals(listOf("a"), run(ss, eligible = setOf("a")).map { it.pkg })
        assertEquals(listOf("a"), Predict.picks(ss, now, zone, neutral, setOf("a", "b"), skip = setOf("b")).map { it.pkg })
    }

    @Test fun reasonLines() {
        assertEquals("You often open this around 8 pm.", Predict.line(Predict.Why(Predict.WhyKind.HOUR, 20)) { it })
        assertEquals("You often open this around 12 am.", Predict.line(Predict.Why(Predict.WhyKind.HOUR, 0)) { it })
        assertEquals("You often open this after Maps.", Predict.line(Predict.Why(Predict.WhyKind.AFTER, from = "m")) { "Maps" })
    }

    @Test fun habitsReportRealNumbers() {
        val ss = (1..8).flatMap { d -> listOf(s("x", d, 20, 0, 5), s("y", d, 20, 6, 5)) } + daily("z", 8, 1..4)
        val h = Predict.habits(ss, now, zone, { it })
        assertEquals(3, h.size)
        assertEquals("Peak hour", h[0].label)
        assertEquals("20:00 to 21:00", h[0].value)
        assertEquals("Most common chain", h[1].label)
        assertEquals("x then y", h[1].value)
        assertTrue(h[1].detail.startsWith("8 times"))
        assertEquals("Opens per day", h[2].label)
        assertEquals("2", h[2].value)
        assertTrue(Predict.habits(listOf(s("a", 1, 9)), now, zone, { it }).isEmpty())
    }
}
