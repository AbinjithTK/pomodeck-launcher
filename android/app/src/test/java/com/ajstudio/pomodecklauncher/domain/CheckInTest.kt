package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckInTest {
    private val role: (String) -> AppRole = { if (it == "notes") AppRole.FOCUS else AppRole.DISTRACTION }
    private val label: (String) -> String = { it.replaceFirstChar(Char::uppercase) }
    private fun s(pkg: String, start: Long, ms: Long) = Session(pkg, start, start + ms)

    // --- time-waste rules ---
    @Test fun `late night scroll fires on long late use of one app`() {
        val now = at(29, 23, 50)
        val hit = TimeWaste.lateNightScroll(listOf(s("feed", at(29, 23, 5), 40 * MIN)), now, UTC, role, label)
        assertNotNull(hit)
        assertEquals("feed", hit!!.pkg)
        assertTrue(hit.line.contains("Feed") && hit.line.contains("min tonight") && !hit.line.contains("?"))
    }

    @Test fun `late night scroll ignores daytime, short use and focus apps`() {
        assertNull(TimeWaste.lateNightScroll(listOf(s("feed", at(29, 14), 40 * MIN)), at(29, 15), UTC, role, label))
        assertNull(TimeWaste.lateNightScroll(listOf(s("feed", at(29, 23, 5), 10 * MIN)), at(29, 23, 50), UTC, role, label))
        assertNull(TimeWaste.lateNightScroll(listOf(s("notes", at(29, 23, 5), 40 * MIN)), at(29, 23, 50), UTC, role, label))
    }

    @Test fun `reopen loop needs four opens in a short while`() {
        val now = at(29, 12)
        val four = (0 until 4).map { s("feed", at(29, 11, 20) + it * 4 * MIN, 30_000) }
        assertEquals(TimeWaste.REOPEN, TimeWaste.reopenLoop(four, now, role, label)?.rule)
        assertNull(TimeWaste.reopenLoop(four.take(3), now, role, label))
        val spread = (0 until 4).map { s("feed", at(29, 11, 0) + it * 15 * MIN, 30_000) }
        assertNull(TimeWaste.reopenLoop(spread, now, role, label))
    }

    @Test fun `long session fires at 45 minutes and skips focus apps`() {
        val now = at(29, 15)
        assertEquals(TimeWaste.LONG_SESSION, TimeWaste.longSession(listOf(s("feed", at(29, 14), 50 * MIN)), now, role, label)?.rule)
        assertNull(TimeWaste.longSession(listOf(s("feed", at(29, 14), 30 * MIN)), now, role, label))
        assertNull(TimeWaste.longSession(listOf(s("notes", at(29, 14), 50 * MIN)), now, role, label))
    }

    @Test fun `heavy day compares with the earlier days`() {
        val usual = (22..28).map { s("feed", at(it, 10), 60 * MIN) }
        val now = at(29, 18)
        assertNotNull(TimeWaste.heavyDay(usual + s("feed", at(29, 9), 150 * MIN), now, UTC, role))
        assertNull(TimeWaste.heavyDay(usual + s("feed", at(29, 9), 80 * MIN), now, UTC, role))
        // Too little history: no claim.
        assertNull(TimeWaste.heavyDay(usual.take(2) + s("feed", at(29, 9), 300 * MIN), now, UTC, role))
    }

    @Test fun `every line is warm plain text`() {
        val now = at(29, 23, 50)
        val ses = listOf(s("feed", at(29, 23, 0), 50 * MIN)) + (22..28).map { s("feed", at(it, 10), 30 * MIN) }
        val hits = TimeWaste.evaluate(ses, now, UTC, role, label)
        assertTrue(hits.size >= 2)
        for (h in hits) assertTrue(h.line, h.line.isNotBlank() && !h.line.contains('\u2014') && !h.line.contains("->") && !h.line.contains('\u2192') && !h.line.contains("?"))
    }

    // --- check-in policy ---
    @Test fun `gate skips when off, without usage access or at the daily cap`() {
        assertEquals(CheckIn.Skip.OFF, CheckIn.gate(false, true, 0))
        assertEquals(CheckIn.Skip.NO_USAGE_ACCESS, CheckIn.gate(true, false, 0))
        assertEquals(CheckIn.Skip.DAILY_CAP, CheckIn.gate(true, true, CheckIn.DAILY_CAP))
        assertNull(CheckIn.gate(true, true, CheckIn.DAILY_CAP - 1))
    }

    @Test fun `default is off and only an explicit one turns it on`() {
        assertFalse(CheckIn.isOn { null })
        assertFalse(CheckIn.isOn { "0" })
        assertTrue(CheckIn.isOn { "1" })
    }

    @Test fun `run counter resets on a new day`() {
        var stored: String? = null
        repeat(3) { stored = CheckIn.bumpRuns(stored, at(29, 8), UTC) }
        assertEquals(3, CheckIn.runsToday(stored, at(29, 20), UTC))
        assertEquals(0, CheckIn.runsToday(stored, at(30, 8), UTC))
        assertEquals(1, CheckIn.runsToday(CheckIn.bumpRuns(stored, at(30, 8), UTC), at(30, 9), UTC))
    }

    @Test fun `a rule cools down for six hours`() {
        val hit = WasteHit(TimeWaste.REOPEN, "feed", mapOf("label" to "Feed", "n" to "4"))
        val now = at(29, 12)
        assertNull(CheckIn.pick(listOf(hit), { (now - 2 * HOUR).toString() }, now))
        assertEquals(hit, CheckIn.pick(listOf(hit), { (now - 7 * HOUR).toString() }, now))
    }

    @Test fun `queue keeps one per rule, three at most, drops old lines and round trips`() {
        val now = at(29, 12)
        var q = emptyList<QueuedLine>()
        q = CheckIn.add(q, QueuedLine(now - 30 * HOUR, "old", mapOf("k" to "gone")))
        q = CheckIn.add(q, QueuedLine(now, "a", mapOf("k" to "one")))
        q = CheckIn.add(q, QueuedLine(now + 1, "a", mapOf("k" to "newer a")))
        q = CheckIn.add(q, QueuedLine(now + 2, "b", mapOf("k" to "b")))
        q = CheckIn.add(q, QueuedLine(now + 3, "c", mapOf("k" to "c")))
        q = CheckIn.add(q, QueuedLine(now + 4, "d", mapOf("k" to "d")))
        assertEquals(listOf("b", "c", "d"), q.map { it.rule })
        assertEquals(q, CheckIn.decode(CheckIn.encode(q)))
        val (first, rest) = CheckIn.take(q, now + 5)
        assertEquals("b", first?.rule)
        assertEquals(2, rest.size)
        assertNull(CheckIn.take(q, now + 30 * HOUR).first)
    }

    // --- persona ---
    @Test fun `persona fits its budget and keeps the rules`() {
        val t = Persona.tokens(Persona.TEXT)
        println("persona tokens estimate: $t")
        assertTrue(t in 1..Persona.MAX_TOKENS)
        assertTrue(Persona.TEXT.contains("never claim to be human, a doctor", ignoreCase = true))
        assertFalse(Persona.TEXT.contains('\u2014'))
    }

    @Test fun `whole task prompts stay under the prompt budget and carry no usage data`() {
        val big = TaskPrompts.big("g".repeat(200), "i".repeat(400))
        val small = TaskPrompts.small("g".repeat(200), "i".repeat(400), "p".repeat(500))
        for (p in listOf(big, small)) assertTrue(Persona.tokens(p) < Persona.PROMPT_MAX_TOKENS)
        assertFalse(big.contains("usage", ignoreCase = true) && big.contains("minutes"))
        assertTrue(big.startsWith(Persona.TEXT))
    }
}
