package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.domain.Quiet.Channel
import com.ajstudio.pomodecklauncher.domain.Quiet.Run
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietTest {
    private val zone = ZoneId.of("UTC")
    private fun ms(h: Int, m: Int = 0, day: Int = 10) = LocalDateTime.of(2026, 11, day, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun `parse treats missing blank and bad values as off`() {
        assertEquals(0L, Quiet.parse(null))
        assertEquals(0L, Quiet.parse(""))
        assertEquals(0L, Quiet.parse("abc"))
        assertEquals(0L, Quiet.parse("-5"))
        assertEquals(1234L, Quiet.parse(" 1234 "))
    }

    @Test fun `key starts with pomo prefix`() {
        assertTrue(Quiet.META_KEY.startsWith("pomo."))
    }

    @Test fun `daytime start lasts two hours`() {
        assertEquals(ms(11, 40), Quiet.startUntil(ms(9, 40), zone))
        assertEquals(ms(22, 59) + 0, Quiet.startUntil(ms(20, 59), zone))
    }

    @Test fun `early morning start is two hours not ten minutes`() {
        assertEquals(ms(8, 20), Quiet.startUntil(ms(6, 20), zone))
    }

    @Test fun `evening start lasts until next morning`() {
        assertEquals(ms(7, 0, day = 11), Quiet.startUntil(ms(21, 0), zone))
        assertEquals(ms(7, 0, day = 11), Quiet.startUntil(ms(23, 30), zone))
    }

    @Test fun `toggle turns on then off`() {
        val now = ms(10, 0)
        val on = Quiet.toggle(0, now, zone)
        assertTrue(Quiet.active(on, now))
        assertEquals(0L, Quiet.toggle(on, now + 1000, zone))
    }

    @Test fun `quiet ends by itself`() {
        val until = ms(11, 40)
        assertTrue(Quiet.active(until, ms(11, 39)))
        assertFalse(Quiet.active(until, ms(11, 40)))
    }

    @Test fun `a focus round never shortens a longer quiet`() {
        val now = ms(10, 0)
        assertEquals(ms(13, 0), Quiet.withFocus(ms(13, 0), ms(10, 25), now))
        assertEquals(ms(10, 25), Quiet.withFocus(ms(10, 10), ms(10, 25), now))
        assertEquals(ms(10, 10), Quiet.withFocus(ms(10, 10), 0, now))
        assertEquals(ms(10, 10), Quiet.withFocus(ms(10, 10), ms(9, 0), now))
        assertEquals(ms(10, 25), Quiet.withFocus(0, ms(10, 25), now))
    }

    @Test fun `state line says off today and tomorrow`() {
        val now = ms(10, 0)
        assertEquals("Off", Quiet.stateLine(0, now, zone))
        assertEquals("Off", Quiet.stateLine(ms(9, 0), now, zone))
        assertEquals("Until 11:40", Quiet.stateLine(ms(11, 40), now, zone))
        assertEquals("Until tomorrow 07:00", Quiet.stateLine(ms(7, 0, day = 11), ms(22, 0), zone))
    }

    @Test fun `silences unasked channels only while quiet`() {
        val now = ms(10, 0)
        val until = ms(12, 0)
        listOf(Channel.BUBBLE_LINE, Channel.FLOATING_LINE, Channel.CHECKIN, Channel.TIDY_SUGGESTION, Channel.LAYOUT_SUGGESTION, Channel.READ_ALOUD_UNASKED)
            .forEach {
                assertTrue(it.name, Quiet.silences(it, until, now))
                assertFalse(it.name, Quiet.silences(it, 0, now))
            }
    }

    @Test fun `never silences typed answers pause screen limits or task alarms`() {
        val now = ms(10, 0)
        listOf(Channel.TYPED_ANSWER, Channel.PAUSE_SCREEN, Channel.LIMIT_GATE, Channel.TASK_ALARM)
            .forEach { assertFalse(it.name, Quiet.silences(it, ms(12, 0), now)) }
    }

    @Test fun `bubble gate holds unasked lines of every kind but lets the person's flow through`() {
        val now = ms(10, 0)
        val until = ms(12, 0)
        for (k in listOf(Kind.IDLE, Kind.NOTICE, Kind.REACTION, Kind.PROMPT)) {
            assertFalse(k.name, Quiet.allowsLine(k, startedByPerson = false, until = until, now = now))
        }
        assertTrue(Quiet.allowsLine(Kind.REPLY, false, until, now))
        // A confirmation after a typed ask is a PROMPT started by the person.
        assertTrue(Quiet.allowsLine(Kind.PROMPT, true, until, now))
        assertTrue(Quiet.allowsLine(Kind.IDLE, false, 0, now))
    }

    @Test fun `producers defer to the end of quiet and do not run`() {
        val now = ms(10, 0)
        val until = ms(12, 0)
        assertEquals(Run.Defer(until), Quiet.runDecision(Channel.CHECKIN, until, now))
        assertEquals(Run.Now, Quiet.runDecision(Channel.CHECKIN, 0, now))
        assertEquals(Run.Now, Quiet.runDecision(Channel.LIMIT_GATE, until, now))
    }

    @Test fun `deferred line is dropped when too old`() {
        val now = ms(12, 0)
        assertTrue(Quiet.keepDeferred(ms(10, 0), now))
        assertFalse(Quiet.keepDeferred(ms(5, 0), now))
    }
}
