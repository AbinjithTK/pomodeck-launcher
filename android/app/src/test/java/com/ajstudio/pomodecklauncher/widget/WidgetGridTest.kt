package com.ajstudio.pomodecklauncher.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetGridTest {
    @Test fun `a drag snaps to whole cells in either direction`() {
        assertEquals(Cells(1, 1, 2, 2), WidgetGrid.rectFromCells(1, 1, 2, 2))
        assertEquals(Cells(1, 1, 2, 2), WidgetGrid.rectFromCells(2, 2, 1, 1))
        assertEquals("2 x 2", WidgetGrid.rectFromCells(0, 0, 1, 1).toString())
    }

    @Test fun `size is cut to one to four and the box stays on the page`() {
        assertEquals(Cells(0, 0, 4, 4), WidgetGrid.rectFromCells(0, 0, 3, 9))
        assertEquals(Cells(2, 0, 2, 1), WidgetGrid.clamp(Cells(3, -1, 2, 1), 5))
        assertEquals(Cells(0, 3, 4, 2), WidgetGrid.clamp(Cells(0, 9, 9, 2), 5))
        assertEquals(1, WidgetGrid.clamp(Cells(0, 0, 0, 0), 5).w)
    }

    @Test fun `touching is not overlap`() {
        val a = Cells(0, 0, 2, 2)
        assertFalse(WidgetGrid.overlaps(a, Cells(2, 0, 2, 2)))
        assertFalse(WidgetGrid.overlaps(a, Cells(0, 2, 2, 2)))
        assertTrue(WidgetGrid.overlaps(a, Cells(1, 1, 2, 2)))
    }

    @Test fun `firstFree skips taken cells and reports no room`() {
        val taken = listOf(Cells(0, 0, 2, 2))
        assertEquals(Cells(2, 0, 2, 2), WidgetGrid.firstFree(2, 2, taken, 4))
        assertEquals(Cells(0, 2, 4, 1), WidgetGrid.firstFree(4, 1, taken, 4))
        assertNull(WidgetGrid.firstFree(4, 4, taken, 4))
        assertEquals(Cells(2, 2, 2, 2), WidgetGrid.firstFree(2, 2, taken, 4, from = 2 to 2))
        assertNull(WidgetGrid.firstFree(5, 1, emptyList(), 4))
    }

    @Test fun `fits checks the page and the neighbours`() {
        assertTrue(WidgetGrid.fits(Cells(2, 0, 2, 2), emptyList(), 4))
        assertFalse(WidgetGrid.fits(Cells(3, 0, 2, 2), emptyList(), 4))
        assertFalse(WidgetGrid.fits(Cells(0, 3, 2, 2), emptyList(), 4))
    }

    @Test fun `move and resize stay inside the page`() {
        assertEquals(Cells(2, 3, 2, 2), WidgetGrid.move(Cells(0, 0, 2, 2), 3, 9, 5))
        assertEquals(Cells(0, 0, 4, 4), WidgetGrid.resize(Cells(1, 0, 2, 2), 6, 9, 5))
    }

    @Test fun `pitch for three phone widths`() {
        assertEquals(72f, WidgetGrid.pitchDp(320f), 0.01f)
        assertEquals(82f, WidgetGrid.pitchDp(360f), 0.01f)
        assertEquals(94.75f, WidgetGrid.pitchDp(411f), 0.01f)
        assertEquals(5, WidgetGrid.rowsThatFit(430f, 82f))
    }

    @Test fun `cell under a finger is clamped`() {
        assertEquals(3 to 0, WidgetGrid.cellAt(9999f, -5f, 82f, 5))
        assertEquals(1 to 2, WidgetGrid.cellAt(100f, 180f, 82f, 5))
    }

    @Test fun `every preset is a legal size and templates fit their minimum`() {
        for (p in WidgetGrid.PRESETS) assertTrue(p.w in 1..4 && p.h in 1..4)
        for (t in TemplateId.entries) assertTrue(WidgetValidator.validate(Templates.build(t)).ok)
    }
}

class TemplateMatchTest {
    @Test fun `plain words pick a template`() {
        assertEquals(TemplateId.TRACKER, TemplateMatch.match("a calorie tracker")?.id)
        assertEquals(TemplateId.COUNTER, TemplateMatch.match("water counter")?.id)
        assertEquals("Water", TemplateMatch.match("track my water")?.params?.name)
        assertEquals(TemplateId.CHECKLIST, TemplateMatch.match("my to do list")?.id)
        assertEquals(TemplateId.TIMER, TemplateMatch.match("25 minute focus timer")?.id)
        assertEquals(TemplateId.NOTES, TemplateMatch.match("quick notes")?.id)
        assertNull(TemplateMatch.match("something with the weather"))
    }

    @Test fun `matched templates build valid specs`() {
        for (ask in listOf("calorie", "water", "spending", "counter", "checklist", "timer", "notes")) {
            val m = TemplateMatch.match(ask)!!
            assertTrue(ask, WidgetValidator.validate(Templates.build(m.id, m.params)).ok)
        }
    }
}
