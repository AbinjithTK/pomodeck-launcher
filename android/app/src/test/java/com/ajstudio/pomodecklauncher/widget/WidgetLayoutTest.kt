package com.ajstudio.pomodecklauncher.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutTest {
    private val rows = 5
    private val a = Cells(0, 0, 2, 2)
    private val b = Cells(2, 0, 2, 3)

    @Test fun snapCellAt() {
        // pitch 80, side already taken off: x 170 is column 2, y 85 is row 1
        assertEquals(2 to 1, WidgetGrid.cellAt(170f, 85f, 80f, rows))
        assertEquals(3 to 4, WidgetGrid.cellAt(9999f, 9999f, 80f, rows))
        assertEquals(0 to 0, WidgetGrid.cellAt(-30f, -5f, 80f, rows))
    }

    @Test fun drawnBoxIsCutToFourAndToThePage() {
        assertEquals(Cells(0, 0, 4, 4), WidgetGrid.rectFromCells(0, 0, 3, 4, rows))
        assertEquals(Cells(1, 1, 2, 2), WidgetGrid.rectFromCells(2, 2, 1, 1, rows))
    }

    @Test fun touchingIsNotOverlapButSharingACellIs() {
        assertFalse(WidgetGrid.overlaps(a, b))
        assertTrue(WidgetGrid.overlaps(a, Cells(1, 1, 2, 2)))
    }

    @Test fun moveOntoAnotherWidgetIsRefused() {
        assertNull(WidgetLayout.moved(a, 1, 0, listOf(b), rows))
        assertEquals(Cells(0, 2, 2, 2), WidgetLayout.moved(a, 0, 2, listOf(b), rows))
    }

    @Test fun moveIsKeptInsideThePage() {
        assertEquals(Cells(2, 3, 2, 2), WidgetLayout.moved(a, 9, 9, emptyList(), rows))
    }

    @Test fun resizeKeepsTopStartAndLimits() {
        assertEquals(Cells(0, 0, 3, 1), WidgetLayout.sized(a, 2, 0, rows))
        assertEquals(Cells(0, 0, 4, 4), WidgetLayout.sized(a, 3, 9, rows))
        assertEquals(Cells(2, 1, 2, 1), WidgetLayout.sized(Cells(2, 1, 1, 1), 3, 1, rows))   // cannot pass the right edge
        assertEquals(Cells(0, 3, 1, 2), WidgetLayout.sized(Cells(0, 3, 2, 2), 0, 9, rows))    // cannot pass the last row
    }

    @Test fun resizeOverAnotherWidgetFitsDownOrNot() {
        val big = WidgetLayout.sized(a, 3, 1, rows)               // 4 x 2, but b is at x 2
        assertFalse(WidgetGrid.fits(big, listOf(b), rows))
        assertEquals(Cells(0, 0, 2, 2), WidgetLayout.fitDown(big, listOf(b), rows))
        assertNull(WidgetLayout.fitDown(Cells(2, 0, 2, 2), listOf(b), rows))
    }

    @Test fun nearestFitShowsWhereItGoes() {
        // b takes the top right; a 2 x 2 wanted at x 2 fits nearest on the left, or right below b when the left is taken too.
        assertEquals(Cells(0, 0, 2, 2), WidgetLayout.nearestFit(Cells(2, 0, 2, 2), listOf(b), rows))
        assertEquals(Cells(2, 3, 2, 2), WidgetLayout.nearestFit(Cells(2, 0, 2, 2), listOf(b, Cells(0, 0, 2, 3)), rows))
        assertEquals(Cells(0, 0, 2, 2), WidgetLayout.nearestFit(Cells(0, 0, 2, 2), listOf(b), rows))
        assertNull(WidgetLayout.nearestFit(Cells(0, 0, 4, 4), listOf(b), rows))
    }

    @Test fun roomOnAFullPage() {
        val full = listOf(Cells(0, 0, 4, 3), Cells(0, 3, 4, 2))
        assertFalse(WidgetLayout.hasRoom(full, rows))
        assertTrue(WidgetLayout.hasRoom(listOf(Cells(0, 0, 4, 3)), rows))
    }

    @Test fun undoKeepsTheNewestTwentyInOrder() {
        var s = emptyList<WidgetMove>()
        for (i in 1..25) s = WidgetLayout.push(s, WidgetMove("w$i", "n$i", 0, a, "moved"))
        assertEquals(20, s.size)
        assertEquals("w25", s.last().id)
        assertEquals("w6", s.first().id)
        assertEquals("Undo moved n25", WidgetLayout.undoLabel(s.last()))
        assertEquals("Undo resized A very long widge...", WidgetLayout.undoLabel(WidgetMove("x", "A very long widget name here", 0, a, "resized")))
    }
}
