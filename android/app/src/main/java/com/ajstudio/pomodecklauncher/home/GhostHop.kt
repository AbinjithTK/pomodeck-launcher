package com.ajstudio.pomodecklauncher.home

/**
 * The ghost hop for haunted apps: a see-through copy of the icon hops over its neighbours in the
 * same row and fades. Only the copy moves. It reads nothing but the icon's column and never gets a
 * list to change, so the real grid and the saved order stay as they are, and taps go to the real icons.
 */
object GhostHop {
    const val HOP_MS = 380
    const val FADE_MS = 300
    const val MAX_HOPS = 2
    /** How high each hop arcs, in cells. */
    const val ARC = 0.35f

    /** A hop plan: how many cells over, and which way (-1 left, 1 right). Zero hops means no room. */
    data class Plan(val hops: Int, val dir: Int) {
        val durationMs get() = hops * HOP_MS + FADE_MS
    }

    /** Off when animations are off, and only for apps the person haunted. */
    fun enabled(animatorScale: Float, haunted: Boolean) = haunted && animatorScale != 0f

    /** Hop toward the side of the row with more neighbours, over at most [MAX_HOPS] of them. */
    fun plan(col: Int, cols: Int): Plan {
        val left = col
        val right = cols - 1 - col
        val dir = if (right >= left) 1 else -1
        return Plan(minOf(MAX_HOPS, if (dir > 0) right else left), dir)
    }

    /** The copy's offset in cells at [t] milliseconds, and its opacity. */
    fun at(p: Plan, t: Int): Triple<Float, Float, Float> {
        val hopping = p.hops * HOP_MS
        if (p.hops == 0 || t >= p.durationMs) return Triple(p.hops * p.dir.toFloat(), 0f, 0f)
        if (t >= hopping) {
            val f = (t - hopping).toFloat() / FADE_MS
            return Triple(p.hops * p.dir.toFloat(), 0f, 0.7f * (1f - f))
        }
        val n = t / HOP_MS
        val f = (t % HOP_MS).toFloat() / HOP_MS
        val x = (n + f) * p.dir
        val y = -ARC * 4f * f * (1f - f)
        return Triple(x, y, 0.7f)
    }
}
