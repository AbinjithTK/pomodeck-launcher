package com.ajstudio.pomodecklauncher.home

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The haunted app running away. The real icon takes off from the finger, runs 2 to 4 cells across the
 * home screen, waits a moment as if hiding, and runs back to its own spot. It is only a draw offset:
 * nothing about the grid or the saved layout reads or changes it. Units are cells. No shake.
 */
object RunAway {
    const val OUT_MS = 480
    const val HIDE_MS = 380
    const val BACK_MS = 720
    const val TOTAL_MS = OUT_MS + HIDE_MS + BACK_MS

    /** Where the icon runs to, in cells from its own spot, and how far its path bows sideways. */
    data class Plan(val dx: Float, val dy: Float, val bow: Float = 0.25f)

    /**
     * Pick a cell 2 to 4 cells away inside the grid ([cols] x [rows]), preferring the way away from the finger
     * ([fx], [fy] are the tap's offset from the icon's centre, in cells, about -0.5..0.5). With no such cell
     * (a tiny grid) it runs one cell if it can, else just ducks in place. [col] below 0 means unknown (search).
     */
    fun plan(col: Int, row: Int, cols: Int, rows: Int, fx: Float, fy: Float): Plan {
        if (col < 0 || row < 0) return Plan(if (fx > 0f) -1.2f else 1.2f, 0f, 0.15f)
        var ax = -fx; var ay = -fy
        val len = sqrt(ax * ax + ay * ay)
        if (len < 0.05f) { ax = if (col >= cols / 2) -1f else 1f; ay = 0f } else { ax /= len; ay /= len }
        var best: Plan? = null
        var bestScore = -10f
        for (tx in 0 until cols) for (ty in 0 until rows) {
            val dx = tx - col; val dy = ty - row
            val d = abs(dx) + abs(dy)
            if (d < 2 || d > 4) continue
            val n = sqrt((dx * dx + dy * dy).toFloat())
            // Away from the finger first, then a longer run.
            val score = (dx * ax + dy * ay) / n + 0.05f * d
            if (score > bestScore) { bestScore = score; best = Plan(dx.toFloat(), dy.toFloat()) }
        }
        return best ?: Plan(
            (if (col + 1 < cols) 1f else if (col > 0) -1f else 0f),
            (if (row + 1 < rows) 1f else if (row > 0) -1f else 0f),
        )
    }

    private fun smooth(f: Float): Float { val c = f.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }
    private fun easeOut(f: Float): Float { val c = 1f - f.coerceIn(0f, 1f); return 1f - c * c * c }

    /** The offset in cells at [t] ms. Zero before the start and after the end. */
    fun at(p: Plan, t: Int): Pair<Float, Float> {
        if (t <= 0 || t >= TOTAL_MS) return 0f to 0f
        val (f, bowK) = when {
            t < OUT_MS -> easeOut(t.toFloat() / OUT_MS) to sin(PI.toFloat() * t / OUT_MS)
            t < OUT_MS + HIDE_MS -> 1f to 0f
            else -> { val g = (t - OUT_MS - HIDE_MS).toFloat() / BACK_MS; (1f - smooth(g)) to sin(PI.toFloat() * g) }
        }
        // A gentle bow to the side, so it reads as running along a path rather than sliding on a rail.
        val len = sqrt(p.dx * p.dx + p.dy * p.dy).coerceAtLeast(0.001f)
        val px = -p.dy / len; val py = p.dx / len
        return (p.dx * f + px * p.bow * bowK) to (p.dy * f + py * p.bow * bowK)
    }

    fun enabled(animatorScale: Float) = animatorScale != 0f
}
