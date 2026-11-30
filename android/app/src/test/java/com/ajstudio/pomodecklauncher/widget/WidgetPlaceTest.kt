package com.ajstudio.pomodecklauncher.widget

import com.ajstudio.pomodecklauncher.domain.HauntMove
import com.ajstudio.pomodecklauncher.home.Reorder
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPlaceTest {
    private val rows = 5
    private val full = Cells(0, 0, 4, 5)

    @Test fun `no widget page yet puts it at the top start of page 0`() {
        val p = WidgetPlace.plan(2, 2, emptyList(), rows, 3) as WidgetPlace.Plan.Placed
        assertEquals(0, p.page); assertEquals(Cells(0, 0, 2, 2), p.cells)
    }

    @Test fun `it goes to the first free spot that fits and never overlaps`() {
        val taken = listOf(listOf(Cells(0, 0, 2, 2)))
        val p = WidgetPlace.plan(2, 2, taken, rows, 3) as WidgetPlace.Plan.Placed
        assertEquals(0, p.page); assertEquals(Cells(2, 0, 2, 2), p.cells)
        assertFalse(WidgetGrid.overlapsAny(p.cells, taken[0]))
    }

    @Test fun `a full page moves on to the next page that has room`() {
        val p = WidgetPlace.plan(2, 2, listOf(listOf(full), listOf(Cells(0, 0, 2, 2))), rows, 3) as WidgetPlace.Plan.Placed
        assertEquals(1, p.page); assertEquals(Cells(2, 0, 2, 2), p.cells)
    }

    @Test fun `no spot offers a new page at full size and a smaller size that fits`() {
        // Page 0 has only a 1 by 1 hole left at the bottom right.
        val taken = listOf(listOf(Cells(0, 0, 4, 4), Cells(0, 4, 3, 1)))
        val o = (WidgetPlace.plan(2, 2, taken, rows, 3) as WidgetPlace.Plan.Offer).options
        assertEquals(2, o.size)
        assertEquals(WidgetPlace.Option("Put it on a new widget page", 1, Cells(0, 0, 2, 2), false), o[0])
        assertTrue(o[1].smaller); assertEquals(0, o[1].page); assertEquals(Cells(3, 4, 1, 1), o[1].cells)
        assertEquals("Make it 1 x 1 and put it on widget page 1", o[1].label)
    }

    @Test fun `the biggest smaller size wins`() {
        val taken = listOf(listOf(Cells(0, 0, 4, 3), Cells(0, 3, 2, 2)))
        val o = (WidgetPlace.plan(4, 3, taken, rows, 1) as WidgetPlace.Plan.Offer).options
        assertEquals(1, o.size) // the page limit is reached, so there is no new page
        assertEquals(Cells(2, 3, 2, 2), o[0].cells)
    }

    @Test fun `no free cell and no page left says there is no room and places nothing`() {
        val taken = listOf(listOf(full), listOf(full), listOf(full))
        assertEquals(WidgetPlace.Plan.NoRoom, WidgetPlace.plan(1, 1, taken, rows, 3))
    }

    @Test fun `undo puts the widget back to what it was and takes it off every page`() {
        val rec = WidgetRec("w1", "Water", "{}", 3, WidgetRec.PLACED, "template", 1, Cells(2, 0, 2, 2), "card", created = 1, updated = 2)
        val saved = WidgetPlace.undoPut(rec, WidgetRec.SAVED)
        assertEquals(WidgetRec.SAVED, saved.state); assertEquals(-1, saved.page); assertEquals(3, saved.rev)
        assertEquals(WidgetRec.DRAFT, WidgetPlace.undoPut(rec, WidgetRec.DRAFT).state)
        // The undo stack carries the put and labels it plainly.
        val m = WidgetMove("w1", "Water", 1, rec.cells, "put", prev = WidgetRec.SAVED)
        assertEquals("Undo put on home", WidgetLayout.undoLabel(m))
        assertEquals(listOf(m), WidgetLayout.push(emptyList(), m))
    }

    @Test fun `a haunted app never lands on a widget because widgets are not in the app list`() {
        val caps = Reorder.Caps(first = 8, rest = 12)
        val apps = ('a'..'t').map { it.toString() }
        val widgetCells = listOf(Cells(0, 0, 2, 2))
        val plan = WidgetPlace.plan(2, 2, listOf(widgetCells), rows, 3) as WidgetPlace.Plan.Placed
        repeat(100) { seed ->
            val (_, moved) = HauntMove.flee(apps, "c", caps, Random(seed))!!
            assertEquals(apps.toSet(), moved.toSet())
        }
        // Placing reads and returns widget cells only. The app list is never an input and is never changed.
        assertEquals(listOf(Cells(0, 0, 2, 2)), widgetCells)
        assertFalse(WidgetGrid.overlapsAny(plan.cells, widgetCells))
        assertEquals(('a'..'t').map { it.toString() }, apps)
    }
}
