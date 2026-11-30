package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.home.Reorder
import kotlin.math.abs
import kotlin.random.Random

/**
 * The real haunt move. A haunted app swaps places with another app on its own page, so the saved order changes
 * and every other app stays where it was. The grid is a plain list with no holes, so a page with room left has
 * no empty cell inside it: there is nothing free to land in, and a swap is the only move that leaves the
 * other apps alone. (shortcut: no gaps in the layout; to land in a true empty cell the layout needs holes.)
 */
object HauntMove {
    /** At most this many roams a day, at least [MIN_GAP_MS] apart. Taps do not count. */
    const val MAX_ROAMS_PER_DAY = 3
    const val MIN_GAP_MS = 2L * 60 * 60 * 1000
    private const val DAY = 24L * 60 * 60 * 1000

    private fun cap(page: Int, caps: Reorder.Caps) = if (page == 0) caps.first else caps.rest

    /** The cell on the page of grid index [from] to flee to: another occupied cell, two or more steps away when there is one. */
    fun target(size: Int, from: Int, caps: Reorder.Caps, cols: Int, rnd: Random): Int? {
        if (from !in 0 until size || cols <= 0) return null
        val page = Reorder.pageOf(from, caps)
        val start = Reorder.pageStart(page, caps)
        val end = minOf(size, start + cap(page, caps))
        val others = (start until end).filter { it != from }
        if (others.isEmpty()) return null
        fun dist(a: Int, b: Int) = abs((a - start) % cols - (b - start) % cols) + abs((a - start) / cols - (b - start) / cols)
        val far = others.filter { dist(from, it) >= 2 }
        return (far.ifEmpty { others }).random(rnd)
    }

    /** Swap [from] with [to]. A [to] past the end means the last cell. Nothing else moves. */
    fun <T> swap(grid: List<T>, from: Int, to: Int): List<T> {
        if (from !in grid.indices) return grid
        val t = to.coerceIn(0, grid.lastIndex)
        if (t == from) return grid
        return grid.toMutableList().also { val x = it[from]; it[from] = it[t]; it[t] = x }
    }

    data class Flee<T>(val grid: List<T>, val from: Int, val to: Int)

    /** [item] flees to a new cell. Null when it is not in [grid] or has nowhere to go. */
    fun <T> flee(grid: List<T>, item: T, caps: Reorder.Caps, cols: Int, rnd: Random): Flee<T>? {
        val from = grid.indexOf(item)
        val to = target(grid.size, from, caps, cols, rnd) ?: return null
        return Flee(swap(grid, from, to), from, to)
    }

    /** Put [item] back in the cell it had before it was haunted (the app that sits there swaps with it). Null when there is no change. */
    fun <T> restore(grid: List<T>, item: T, origin: Int): List<T>? {
        val from = grid.indexOf(item)
        if (from < 0 || origin < 0) return null
        val next = swap(grid, from, origin)
        return if (next == grid) null else next
    }

    /** A roam is due: fewer than [MAX_ROAMS_PER_DAY] in the last 24 h and the last one is at least [MIN_GAP_MS] ago. */
    fun roamDue(roams: List<Long>, now: Long): Boolean {
        val recent = roams.filter { now - it in 0 until DAY }
        return recent.size < MAX_ROAMS_PER_DAY && (recent.isEmpty() || now - recent.max() >= MIN_GAP_MS)
    }

    /** Roam times worth keeping (last 24 h) plus [now], as a stored string. */
    fun encode(roams: List<Long>, now: Long) = (roams.filter { now - it in 0 until DAY } + now).joinToString(",")
    fun decode(s: String?): List<Long> = s?.split(",")?.mapNotNull { it.trim().toLongOrNull() } ?: emptyList()
}
