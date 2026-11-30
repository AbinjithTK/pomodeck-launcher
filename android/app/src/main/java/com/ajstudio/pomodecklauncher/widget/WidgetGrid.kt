package com.ajstudio.pomodecklauncher.widget

import kotlin.math.max
import kotlin.math.min

/** A box of whole grid cells. [x] and [y] count from the top start. */
data class Cells(val x: Int, val y: Int, val w: Int, val h: Int) {
    val right get() = x + w
    val bottom get() = y + h
    override fun toString() = "$w x $h"
}

/**
 * Cell maths for a Widgets page: 4 columns, whole cells only, sizes 1 to 4 by 1 to 4. Pure.
 * Widgets live on their own pages after the last app page, so none of this touches the app grid.
 */
object WidgetGrid {
    const val COLS = 4
    const val MAX_SIZE = 4
    const val SIDE_DP = 16f
    const val GAP_DP = 4f   // each side, so 8dp between two widgets

    /** The cell a point falls in, clamped to the page. [pitch] is one cell in the same unit as the point. */
    fun cellAt(px: Float, py: Float, pitch: Float, rows: Int): Pair<Int, Int> =
        (px / pitch).toInt().coerceIn(0, COLS - 1) to (py / pitch).toInt().coerceIn(0, max(rows - 1, 0))

    /** The box between two cells, both included, cut to 1..4 by 1..4 and to the page. */
    fun rectFromCells(ax: Int, ay: Int, bx: Int, by: Int, rows: Int = Int.MAX_VALUE): Cells {
        val x = min(ax, bx); val y = min(ay, by)
        val w = (max(ax, bx) - x + 1).coerceIn(1, MAX_SIZE)
        val h = (max(ay, by) - y + 1).coerceIn(1, MAX_SIZE)
        return clamp(Cells(x, y, w, h), rows)
    }

    /** Keeps a box inside the page. Size is cut to 1..4 first. */
    fun clamp(c: Cells, rows: Int = Int.MAX_VALUE): Cells {
        val w = c.w.coerceIn(1, MAX_SIZE)
        val h = c.h.coerceIn(1, min(MAX_SIZE, max(rows, 1)))
        return Cells(c.x.coerceIn(0, COLS - w), c.y.coerceIn(0, max(min(rows, Int.MAX_VALUE / 2) - h, 0)), w, h)
    }

    /** Touching edges is not overlap. */
    fun overlaps(a: Cells, b: Cells) = a.x < b.right && b.x < a.right && a.y < b.bottom && b.y < a.bottom

    fun overlapsAny(c: Cells, taken: List<Cells>) = taken.any { overlaps(c, it) }

    fun fits(c: Cells, taken: List<Cells>, rows: Int) = c.x >= 0 && c.y >= 0 && c.right <= COLS && c.bottom <= rows && !overlapsAny(c, taken)

    /** The first free spot for a w by h box, left to right, top to bottom. Null when there is no room. */
    fun firstFree(w: Int, h: Int, taken: List<Cells>, rows: Int, from: Pair<Int, Int>? = null): Cells? {
        if (w !in 1..MAX_SIZE || h !in 1..MAX_SIZE) return null
        if (from != null) {
            val c = Cells(from.first, from.second, w, h)
            if (fits(c, taken, rows)) return c
        }
        for (y in 0..rows - h) for (x in 0..COLS - w) Cells(x, y, w, h).let { if (fits(it, taken, rows)) return it }
        return null
    }

    /** One cell on a page [pageWidthDp] wide: 16dp each side, 4 columns. */
    fun pitchDp(pageWidthDp: Float) = (pageWidthDp - 2 * SIDE_DP) / COLS

    /** How many whole rows fit in a box [boxHeightDp] tall. */
    fun rowsThatFit(boxHeightDp: Float, pitchDp: Float) = max((boxHeightDp / pitchDp).toInt(), 1)

    /** Move a box to a new top start cell, kept inside the page. */
    fun move(c: Cells, toX: Int, toY: Int, rows: Int) = clamp(c.copy(x = toX, y = toY), rows)

    /** Resize from the bottom end, kept at 1..4 and inside the page. */
    fun resize(c: Cells, w: Int, h: Int, rows: Int) = clamp(c.copy(w = w, h = h), rows)

    data class Preset(val label: String, val w: Int, val h: Int)
    val PRESETS = listOf(Preset("Small", 2, 1), Preset("Square", 2, 2), Preset("Wide", 4, 2), Preset("Tall", 2, 3), Preset("Full", 4, 4))
}
