package com.ajstudio.pomodecklauncher.chat

import com.ajstudio.pomodecklauncher.domain.InMemoryStore
import com.ajstudio.pomodecklauncher.ui.PeekMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V14S1bTest {
    private fun all(cards: List<PeekCard>) = cards.flatMap { listOfNotNull(it.title, it.body, it.primary, it.secondary) }

    @Test fun `goal and usage give focus then calm`() {
        val c = PeekCards.pick("Finish the report", "Open the draft", 65, emptySet())
        assertEquals(listOf(PeekKind.FOCUS, PeekKind.CALM), c.map { it.kind })
        assertEquals("Finish the report", c[0].title); assertEquals("Open the draft", c[0].body)
        assertEquals("Start 25 min", c[0].primary); assertEquals("Not now", c[0].secondary)
        assertEquals("Nothing needs you", c[1].title); assertEquals("1h 5m on the phone so far.", c[1].body)
        assertNull(c[1].primary)
    }

    @Test fun `no goal gives only calm and a short day reads in minutes`() {
        val c = PeekCards.pick(null, null, 12, emptySet())
        assertEquals(listOf(PeekKind.CALM), c.map { it.kind })
        assertEquals("12 min on the phone so far.", c[0].body)
    }

    @Test fun `no usage access asks once with a turn on button`() {
        val c = PeekCards.pick(null, null, null, emptySet()).single()
        assertEquals("All quiet", c.title); assertEquals("Turn on", c.primary); assertTrue(c.needsAccess)
    }

    @Test fun `focus without a next step offers a quiet start and a long goal is cut to 40`() {
        val c = PeekCards.pick("x".repeat(60), null, 5, emptySet())[0]
        assertEquals("Want to start with 25 quiet minutes?", c.body)
        assertEquals(40, c.title.length); assertTrue(c.title.endsWith("..."))
    }

    @Test fun `dismissed kinds are left out and never more than three cards`() {
        assertEquals(listOf(PeekKind.CALM), PeekCards.pick("g", null, 5, setOf(PeekKind.FOCUS)).map { it.kind })
        assertTrue(PeekCards.pick("g", null, 5, PeekKind.values().toSet()).isEmpty())
        assertTrue(PeekCards.pick("g", null, 5, emptySet()).size <= 3)
    }

    @Test fun `pomo line follows the cards`() {
        assertEquals("Ready when you are.", PeekCards.line(PeekCards.pick("g", null, 5, emptySet()), 5))
        assertEquals("Nothing needs you. 12 min on the phone so far.", PeekCards.line(emptyList(), 12))
        assertEquals("All quiet. What do you need?", PeekCards.line(emptyList(), null))
        assertEquals("I'm here if you need me.", PeekCards.line(PeekCards.pick(null, null, 12, emptySet()), 12))
    }

    @Test fun `copy has no em dash or arrow`() {
        val text = all(PeekCards.pick("Finish", "step", 90, emptySet()) + PeekCards.pick(null, null, null, emptySet())) +
            PeekCards.line(emptyList(), 5) + PeekCards.line(emptyList(), null)
        text.forEach { assertFalse(it, it.contains('\u2014') || it.contains('\u2192') || it.contains("->")) }
    }

    @Test fun `start 25 min is one timer call that still waits for confirm`() {
        val call = PeekCards.startCall("Finish the report")
        assertEquals("timer", call.tool); assertEquals("25", call.args["minutes"]); assertEquals("Finish the report", call.args["label"])
    }

    @Test fun `quick asks reuse one thread per day`() {
        val day = PeekThreads.dayKey(1_764_460_800_000L, java.time.ZoneOffset.UTC)
        assertEquals("2025-11-30", day)
        assertEquals(7L, PeekThreads.reuse("$day:7", day, setOf(7L, 9L)))
        assertNull(PeekThreads.reuse("2025-11-29:7", day, setOf(7L)))   // yesterday's thread is not reused
        assertNull(PeekThreads.reuse("$day:7", day, setOf(9L)))         // deleted thread
        assertNull(PeekThreads.reuse("junk", day, setOf(7L))); assertNull(PeekThreads.reuse(null, day, setOf(7L)))
        assertEquals("$day:7", PeekThreads.stored(day, 7L))
    }

    @Test fun `leaving the panel drops cards answer and typing, so it loads fresh`() {
        val open = PeekUi(cards = PeekCards.pick("g", null, 5, emptySet()), answer = PeekAnswer("hi", null, 3L), asking = true)
        assertEquals(PeekUi(), open.leave())
        assertEquals(listOf(PeekKind.CALM), open.dismiss(PeekKind.FOCUS).cards!!.map { it.kind })
    }

    @Test fun `dismiss is kept for the day and lives under peek`() {
        val s = InMemoryStore()
        s.setMeta(PeekSettings.dismissKey(PeekKind.FOCUS), "2025-11-30")
        assertTrue(PeekSettings.dismissedToday(s::meta, "2025-11-30").contains(PeekKind.FOCUS))
        assertTrue(PeekSettings.dismissedToday(s::meta, "2025-12-01").isEmpty())
        assertTrue(PeekSettings.dismissKey(PeekKind.CALM).startsWith("peek.")); assertTrue(PeekSettings.THREAD.startsWith("peek."))
    }

    @Test fun `motion is zero when animations are off`() {
        val off = PeekMotion.durations(false)
        assertEquals(listOf(0, 0, 0, 0, 0, 0), listOf(off.panelIn, off.panelOut, off.scrim, off.cardIn, off.cardStagger, off.cardOut))
        assertEquals(300, PeekMotion.durations(true).panelIn); assertEquals(50, PeekMotion.durations(true).cardStagger)
    }
}
