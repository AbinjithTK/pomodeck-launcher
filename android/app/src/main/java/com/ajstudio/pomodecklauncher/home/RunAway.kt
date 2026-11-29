package com.ajstudio.pomodecklauncher.home

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A haunted app going to its ghost spot. The real icon runs from its own cell past a few neighbours, stops for a
 * moment and turns into the little ghost, then the ghost drifts to the neighbour cell it will live in. There is
 * no run back. Positions are in cells; the offset is relative to the final cell, so at the end it is zero.
 * It is only a draw offset: the grid, the saved order and Undo never read it. No shake, no wiggle.
 */
object RunAway {
    const val RUN_MS = 1600
    private const val OUT_END = 0.50f      // reaches the far cell
    private const val GHOST_END = 0.70f    // ghost fully formed, starts to drift in

    data class Cell(val col: Float, val row: Float)

    /**
     * A cell 2 to 3 steps from [from], inside a [cols] x [rows] page, on the far side from [to] when it can.
     * With no such cell (a very small page) it returns [to], so the run is just the short move.
     */
    fun via(fromCol: Int, fromRow: Int, toCol: Int, toRow: Int, cols: Int, rows: Int): Cell {
        var ax = (fromCol - toCol).toFloat(); var ay = (fromRow - toRow).toFloat()
        val len = sqrt(ax * ax + ay * ay).coerceAtLeast(0.001f); ax /= len; ay /= len
        var best: Cell? = null
        var bestScore = -10f
        for (c in 0 until cols) for (r in 0 until rows) {
            val dx = c - fromCol; val dy = r - fromRow
            val d = abs(dx) + abs(dy)
            if (d !in 2..3 || (c == toCol && r == toRow)) continue
            val n = sqrt((dx * dx + dy * dy).toFloat())
            val score = (dx * ax + dy * ay) / n + 0.05f * d
            if (score > bestScore) { bestScore = score; best = Cell(c.toFloat(), r.toFloat()) }
        }
        return best ?: Cell(toCol.toFloat(), toRow.toFloat())
    }

    private fun smooth(f: Float): Float { val c = f.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }
    private fun easeOut(f: Float): Float { val c = 1f - f.coerceIn(0f, 1f); return 1f - c * c * c }

    /** 0 while it is the icon, 1 once it is the ghost. */
    fun morph(t: Int): Float = if (t <= 0) 0f else smooth((t.toFloat() / RUN_MS - OUT_END) / (GHOST_END - OUT_END))

    /** The offset in cells from the final cell [to] at [t] ms. Zero at the end (and after). */
    fun at(from: Cell, via: Cell, to: Cell, t: Int): Pair<Float, Float> {
        if (t >= RUN_MS) return 0f to 0f
        val p = t.coerceAtLeast(0).toFloat() / RUN_MS
        val x: Float; val y: Float
        if (p < OUT_END) {
            val u = smooth(p / OUT_END)
            // A gentle bow to the side, so it reads as running along a path rather than sliding on a rail.
            val dx = via.col - from.col; val dy = via.row - from.row
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val bow = 0.22f * sin(PI.toFloat() * u)
            x = from.col + dx * u - dy / len * bow; y = from.row + dy * u + dx / len * bow
        } else if (p < GHOST_END) { x = via.col; y = via.row }
        else {
            val u = easeOut((p - GHOST_END) / (1f - GHOST_END))
            x = via.col + (to.col - via.col) * u; y = via.row + (to.row - via.row) * u
        }
        return (x - to.col) to (y - to.row)
    }

    fun enabled(animatorScale: Float) = animatorScale != 0f
}
