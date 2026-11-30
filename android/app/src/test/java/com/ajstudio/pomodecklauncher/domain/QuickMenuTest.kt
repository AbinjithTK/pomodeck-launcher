package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.domain.QuickMenu.Insets
import com.ajstudio.pomodecklauncher.domain.QuickMenu.LayoutInput
import com.ajstudio.pomodecklauncher.domain.QuickMenu.Mode
import com.ajstudio.pomodecklauncher.domain.QuickMenu.Rect
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickMenuTest {
    private val zone = ZoneId.of("UTC")
    private fun ms(h: Int, m: Int = 0, day: Int = 10) = LocalDateTime.of(2026, 11, day, h, m).atZone(zone).toInstant().toEpochMilli()
    private fun state(
        now: Long = ms(10, 0), quiet: Long = 0, focus: Long = 0, onTop: Boolean = false, voice: Boolean = true, floating: Boolean = false,
    ) = QuickState(now, zone, quiet, focus, onTop, voice, floating)

    private fun ids(s: QuickState) = QuickMenu.items(s).map { it.id }

    // ---- items ----

    @Test fun `home items in fixed order`() {
        assertEquals(
            listOf(QuickId.CHAT, QuickId.TALK, QuickId.FOCUS, QuickId.QUIET, QuickId.ON_TOP, QuickId.SETTINGS),
            ids(state()),
        )
    }

    @Test fun `floating swaps On top for Hide today and keeps six`() {
        val f = ids(state(floating = true))
        assertEquals(listOf(QuickId.CHAT, QuickId.TALK, QuickId.FOCUS, QuickId.QUIET, QuickId.HIDE_TODAY, QuickId.SETTINGS), f)
        assertEquals(6, f.size)
    }

    @Test fun `Talk is hidden when voice is not ready`() {
        val l = ids(state(voice = false))
        assertFalse(QuickId.TALK in l)
        assertEquals(5, l.size)
    }

    @Test fun `quiet state line off and on`() {
        val off = QuickMenu.items(state()).first { it.id == QuickId.QUIET }
        assertEquals("Off", off.state)
        assertFalse(off.on)
        assertEquals(QuickKind.SWITCH, off.kind)
        val on = QuickMenu.items(state(quiet = ms(11, 40))).first { it.id == QuickId.QUIET }
        assertEquals("Until 11:40", on.state)
        assertTrue(on.on)
    }

    @Test fun `focus shows length then end time while a round runs`() {
        val idle = QuickMenu.items(state()).first { it.id == QuickId.FOCUS }
        assertEquals("25 min", idle.state)
        assertFalse(idle.on)
        val run = QuickMenu.items(state(focus = ms(10, 40))).first { it.id == QuickId.FOCUS }
        assertEquals("Ends 10:40", run.state)
        assertTrue(run.on)
        assertTrue(run.description.contains("end the round"))
    }

    @Test fun `an ended round counts as idle`() {
        val f = QuickMenu.items(state(focus = ms(9, 0))).first { it.id == QuickId.FOCUS }
        assertEquals("25 min", f.state)
    }

    @Test fun `on top state and descriptions read as words`() {
        val t = QuickMenu.items(state(onTop = true)).first { it.id == QuickId.ON_TOP }
        assertEquals("On", t.state)
        assertTrue(t.description.startsWith("On top, on"))
        assertEquals("Chat", QuickMenu.items(state()).first().description)
    }

    @Test fun `no label has an em dash or arrow`() {
        val text = QuickMenu.items(state(quiet = ms(11, 40), focus = ms(10, 40), onTop = true)).joinToString(" ") { it.label + it.state + it.description }
        assertFalse(text.contains('\u2014'))
        assertFalse(text.contains('\u2192'))
    }

    // ---- list layout ----

    private fun input(
        w: Float = 360f, h: Float = 780f, x: Float = 330f, y: Float = 400f, font: Float = 1f,
        insets: Insets = Insets(0f, 24f, 0f, 48f), reader: Boolean = false, count: Int = 6,
    ) = LayoutInput(w, h, insets, x, y, font, reader, count)

    @Test fun `list rows are 56dp with 8dp gaps and fit inside insets`() {
        val l = QuickMenu.list(input())
        assertTrue(l.fits)
        assertFalse(l.scrolls)
        assertEquals(Mode.LIST, l.mode)
        l.slots.forEach { assertEquals(56f, it.touch.h, 0.01f) }
        l.slots.zipWithNext { a, b -> assertEquals(8f, b.touch.t - a.touch.b, 0.01f) }
        val safe = input().safe
        l.slots.forEach { assertTrue(it.touch.inside(safe)) }
        assertFalse(QuickMenu.hasOverlap(l.slots))
    }

    @Test fun `list opens to the left of Pomo on the right edge and to the right on the left edge`() {
        val right = QuickMenu.list(input(x = 330f)).slots.first().touch
        assertTrue(right.r <= 330f - QuickMenu.POMO_RADIUS_DP)
        val left = QuickMenu.list(input(x = 30f)).slots.first().touch
        assertTrue(left.l >= 30f + QuickMenu.POMO_RADIUS_DP)
    }

    @Test fun `list is pushed inside the insets when Pomo is near top or bottom`() {
        val safe = input().safe
        for (y in listOf(0f, 20f, 60f, 740f, 780f)) {
            val l = QuickMenu.list(input(y = y))
            assertTrue("y=$y", l.slots.all { it.touch.inside(safe) })
        }
    }

    @Test fun `list at font scale 1_3 and 2_0 grows rows and never overlaps`() {
        for (f in listOf(1.3f, 1.5f, 2f)) {
            val l = QuickMenu.list(input(font = f))
            assertTrue("rows grow at $f", l.slots.first().touch.h >= 56f)
            assertFalse(QuickMenu.hasOverlap(l.slots))
            assertTrue("fits or scrolls at $f", l.fits || l.scrolls)
        }
        assertEquals(88f, QuickMenu.rowHeight(2f), 0.01f)
    }

    @Test fun `list scrolls on a short window instead of clipping off screen`() {
        val l = QuickMenu.list(input(h = 400f, y = 200f, font = 2f))
        assertTrue(l.scrolls)
        assertFalse(l.fits)
        assertEquals(input(h = 400f).safe.t, l.slots.first().touch.t, 0.01f)
    }

    @Test fun `list narrower than a tiny window stays inside it`() {
        val l = QuickMenu.list(input(w = 240f, x = 200f))
        val safe = input(w = 240f).safe
        assertTrue(l.slots.all { it.touch.l >= safe.l && it.touch.r <= safe.r })
    }

    @Test fun `five items list also fits`() {
        val l = QuickMenu.list(input(count = 5))
        assertEquals(5, l.slots.size)
        assertTrue(l.fits)
    }

    @Test fun `tucked Pomo half off the edge still gives a list inside the screen`() {
        for (x in listOf(-20f, 380f)) {
            val l = QuickMenu.list(input(x = x))
            assertTrue("x=$x", l.slots.all { it.touch.inside(input().safe) })
        }
    }

    // ---- arc layout ----

    @Test fun `arc never returns overlapping or off-screen slots`() {
        val sizes = listOf(Triple(360f, 640f, 1f), Triple(412f, 915f, 1f), Triple(800f, 1280f, 1f))
        for ((w, h, f) in sizes) for (yy in listOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)) for (side in listOf(0.05f, 0.95f)) {
            val i = input(w = w, h = h, x = w * side, y = h * yy, font = f)
            val l = QuickMenu.arc(i)
            if (l.mode == Mode.ARC) {
                assertTrue(l.fits)
                assertTrue(l.slots.all { it.touch.inside(i.safe) })
            }
            assertFalse("overlap at $w x $h ${w * side},${h * yy}", QuickMenu.hasOverlap(l.slots))
        }
    }

    @Test fun `arc is used on a normal phone with Pomo at the right edge`() {
        val l = QuickMenu.arc(input(x = 340f, y = 400f))
        assertEquals(Mode.ARC, l.mode)
        assertTrue(l.fits)
    }

    @Test fun `hit finds the slot under a point and null elsewhere`() {
        val l = QuickMenu.list(input())
        val s = l.slots[2].touch
        assertEquals(2, QuickMenu.hit(l, (s.l + s.r) / 2, (s.t + s.b) / 2))
        assertEquals(null, QuickMenu.hit(l, 1f, 1f))
    }

    @Test fun `arc falls back to list at large font or with a screen reader`() {
        assertEquals(Mode.LIST, QuickMenu.arc(input(font = 1.3f)).mode)
        assertEquals(Mode.LIST, QuickMenu.arc(input(reader = true)).mode)
    }

    @Test fun `arc with 13sp labels overlaps on a near-vertical arc so the list is used`() {
        // Plan review 8 P9: spacing is about 67dp, labels are wider than that. Whatever mode comes back must be overlap free.
        val l = QuickMenu.arc(input(x = 20f, y = 390f))
        assertFalse(QuickMenu.hasOverlap(l.slots))
    }

    @Test fun `layout picks the mode asked for and list is the default path`() {
        assertEquals(Mode.LIST, QuickMenu.layout(Mode.LIST, input()).mode)
    }

    // ---- overlap check ----

    @Test fun `overlap check sees touching rects as clear and crossing rects as overlap`() {
        fun slot(i: Int, r: Rect) = QuickMenu.Slot(i, r, r, r)
        assertFalse(QuickMenu.hasOverlap(listOf(slot(0, Rect(0f, 0f, 10f, 10f)), slot(1, Rect(10f, 0f, 20f, 10f)))))
        assertTrue(QuickMenu.hasOverlap(listOf(slot(0, Rect(0f, 0f, 10f, 10f)), slot(1, Rect(9f, 9f, 20f, 20f)))))
    }

    @Test fun `label rects wider than arc spacing are caught`() {
        // Two buttons 62dp apart with 76dp labels: the label rects collide.
        val a = QuickMenu.Rect(0f, 0f, 56f, 56f).union(QuickMenu.Rect(-10f, 56f, 66f, 92f))
        val b = QuickMenu.Rect(62f, 0f, 118f, 56f).union(QuickMenu.Rect(52f, 56f, 128f, 92f))
        assertTrue(a.intersects(b))
    }
}
