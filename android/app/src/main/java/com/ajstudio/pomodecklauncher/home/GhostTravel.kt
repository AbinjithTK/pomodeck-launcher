package com.ajstudio.pomodecklauncher.home

import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The look of a real haunt move. The grid has already changed: the app is in its new cell. This is only the
 * trip the icon appears to make from the old cell to the new one, over the apps in between. When the app is
 * first haunted its icon turns into the ghost at the start of the trip. Offsets are in cells, relative to the
 * new cell, so the trip ends at zero. No shake.
 */
object GhostTravel {
    const val MS = 1500
    private const val TURN_END = 0.30f

    private fun smooth(f: Float): Float { val c = f.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }

    /** 0 while it is the icon, 1 once it is the ghost. Without [fresh] it is already the ghost. */
    fun morph(t: Int, fresh: Boolean): Float = if (!fresh) 1f else smooth(t.toFloat() / (MS * TURN_END))

    /** Offset (cols, rows) from the new cell at [t] ms. Zero at the end. */
    fun at(fromCol: Int, fromRow: Int, toCol: Int, toRow: Int, t: Int): Pair<Float, Float> {
        if (t >= MS) return 0f to 0f
        val p = smooth(t.coerceAtLeast(0).toFloat() / MS)
        val dx = (fromCol - toCol).toFloat(); val dy = (fromRow - toRow).toFloat()
        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val bow = 0.35f * sin(PI.toFloat() * p) // a gentle arc, so it reads as travelling, not sliding on a rail
        return dx * (1 - p) - dy / len * bow to dy * (1 - p) + dx / len * bow
    }

    fun enabled(animatorScale: Float) = animatorScale != 0f
}
