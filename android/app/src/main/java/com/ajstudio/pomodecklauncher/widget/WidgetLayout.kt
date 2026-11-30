package com.ajstudio.pomodecklauncher.widget

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Something to take back: a widget put back where it was before a move or a resize. */
data class WidgetMove(val id: String, val name: String, val page: Int, val cells: Cells, val verb: String, val prev: String = "")

/**
 * Pure rules for placing, moving and resizing widgets on a widget page. Widgets sit on their own pages after
 * the app pages, so no app can be under one and no app moves when one is placed.
 */
object WidgetLayout {
    /** A moved box, snapped to whole cells with its top start under [cellX], [cellY]. Null when it would sit on another widget. */
    fun moved(c: Cells, cellX: Int, cellY: Int, others: List<Cells>, rows: Int): Cells? =
        WidgetGrid.move(c, cellX, cellY, rows).takeIf { WidgetGrid.fits(it, others, rows) }

    /** The size a drag to [cellX], [cellY] asks for: from the top start to that cell, both included, 1..4 and on the page. */
    fun sized(c: Cells, cellX: Int, cellY: Int, rows: Int): Cells = Cells(
        c.x, c.y,
        (cellX - c.x + 1).coerceIn(1, min(WidgetGrid.MAX_SIZE, WidgetGrid.COLS - c.x)),
        (cellY - c.y + 1).coerceIn(1, min(WidgetGrid.MAX_SIZE, max(rows - c.y, 1))),
    )

    /** Where a box of this size would fit, nearest to [want] (same size, same top start if it fits). Null when the page has no room. */
    fun nearestFit(want: Cells, others: List<Cells>, rows: Int): Cells? {
        val w = want.w.coerceIn(1, WidgetGrid.MAX_SIZE); val h = want.h.coerceIn(1, WidgetGrid.MAX_SIZE)
        var best: Cells? = null
        var bestD = Int.MAX_VALUE
        for (y in 0..rows - h) for (x in 0..WidgetGrid.COLS - w) {
            val c = Cells(x, y, w, h)
            if (!WidgetGrid.fits(c, others, rows)) continue
            val d = abs(x - want.x) + abs(y - want.y)
            if (d < bestD) { best = c; bestD = d }
        }
        return best
    }

    /** The biggest box that keeps the top start of [want] and fits, shrinking width and height one cell at a time. Null when even 1 by 1 is taken. */
    fun fitDown(want: Cells, others: List<Cells>, rows: Int): Cells? {
        var best: Cells? = null
        for (w in want.w downTo 1) for (h in want.h downTo 1) {
            val c = want.copy(w = w, h = h)
            if (WidgetGrid.fits(c, others, rows) && (best == null || w * h > best.w * best.h)) best = c
        }
        return best
    }

    /** True when the page has at least one free cell. */
    fun hasRoom(others: List<Cells>, rows: Int) = WidgetGrid.firstFree(1, 1, others, rows) != null

    /** The label the Undo button shows. */
    fun undoLabel(m: WidgetMove): String {
        if (m.verb == "put") return "Undo put on home"
        val n = if (m.name.length > 18) m.name.take(17).trimEnd() + "..." else m.name
        return "Undo ${m.verb} $n"
    }

    /** Pushes [m] on [stack], keeping the newest [MAX_UNDO]. */
    fun push(stack: List<WidgetMove>, m: WidgetMove): List<WidgetMove> = (stack + m).takeLast(MAX_UNDO)

    const val MAX_UNDO = 20
}
