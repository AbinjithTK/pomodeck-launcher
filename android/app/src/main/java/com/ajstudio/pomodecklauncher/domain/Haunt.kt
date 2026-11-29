package com.ajstudio.pomodecklauncher.domain

/**
 * Haunted app tap logic, as a small state machine (pure, testable).
 * The first [dodges] taps within [windowMs] make the icon slip away; the next tap opens.
 * If the user stops tapping for [windowMs], that counts as "changed their mind".
 * After a haunted app has been opened it rests for [restMs]: taps then get a
 * [Result.Resting] instead of a dodge, and Pomo offers "Open anyway". It never refuses
 * for good: long-press and "Open anyway" always open (handled by the caller).
 */
class HauntTracker(
    private val dodges: Int = 2,
    private val windowMs: Long = 8_000L,
    private val restMs: Long = 20 * 60_000L,
) {
    sealed class Result {
        /** Slip away; [n] is 1-based. */
        data class Dodge(val n: Int) : Result()
        object Open : Result()
        /** Opened recently; resting for [msLeft] more. */
        data class Resting(val msLeft: Long) : Result()
    }

    private data class Run(val firstAt: Long, var taps: Int, var lastAt: Long)
    private val runs = HashMap<String, Run>()
    private val restingUntil = HashMap<String, Long>()

    fun tap(pkg: String, now: Long): Result {
        restingUntil[pkg]?.let { until ->
            if (now < until) return Result.Resting(until - now)
            restingUntil.remove(pkg)
        }
        val r = runs[pkg]
        if (r == null || now - r.lastAt > windowMs) {
            runs[pkg] = Run(now, 1, now)
            return Result.Dodge(1)
        }
        r.taps++; r.lastAt = now
        if (r.taps <= dodges) return Result.Dodge(r.taps)
        runs.remove(pkg)
        opened(pkg, now)
        return Result.Open
    }

    /** The app was opened another way (long-press, "Open anyway"): it rests from now. */
    fun opened(pkg: String, now: Long) {
        runs.remove(pkg)
        if (restMs > 0) restingUntil[pkg] = now + restMs
    }

    /** Stop resting at once, e.g. when the user un-haunts the app. */
    fun wake(pkg: String) { restingUntil.remove(pkg); runs.remove(pkg) }

    /** Runs that timed out, i.e. the user gave up. Call periodically; returns their packages. */
    fun expire(now: Long): List<String> {
        val gone = runs.filter { now - it.value.lastAt > windowMs }.keys.toList()
        gone.forEach { runs.remove(it) }
        return gone
    }
}


/** Where haunted apps show their ghost. Stored per app as a grid index; read only by the home screen's drawing. */
interface HauntSpotStore {
    fun spots(): Map<String, Int>
    fun setSpot(pkg: String, slot: Int)
    fun clearSpot(pkg: String)
}

class InMemoryHauntSpots : HauntSpotStore {
    private val m = LinkedHashMap<String, Int>()
    override fun spots(): Map<String, Int> = m.toMap()
    override fun setSpot(pkg: String, slot: Int) { m[pkg] = slot }
    override fun clearSpot(pkg: String) { m.remove(pkg) }
}

/**
 * A haunted app shows as a small ghost in a neighbour cell and the neighbour shows in its place. This is only
 * a drawing swap on one page: the real order, Undo, All apps and Reorder never read it. A spot counts only
 * while it still makes sense (same page, next to the real cell, no other swap on those cells, at most 3 a page).
 * When the grid changes and a spot stops making sense, the app is drawn in its real cell again.
 */
object HauntSpots {
    const val MAX_PER_PAGE = 3

    private fun next(a: Int, b: Int, cols: Int) =
        kotlin.math.abs(a % cols - b % cols) + kotlin.math.abs(a / cols - b / cols) == 1

    /** For one page ([pkgs] in order, first cell is grid index [start]): haunted package -> the page cell it shows in. */
    fun valid(pkgs: List<String>, start: Int, cols: Int, haunted: Set<String>, spots: Map<String, Int>): Map<String, Int> {
        val used = HashSet<Int>()
        val out = LinkedHashMap<String, Int>()
        for ((i, pkg) in pkgs.withIndex()) {
            if (out.size >= MAX_PER_PAGE) break
            if (pkg !in haunted) continue
            val to = (spots[pkg] ?: continue) - start
            if (to !in pkgs.indices || !next(i, to, cols) || i in used || to in used) continue
            used += i; used += to
            out[pkg] = to
        }
        return out
    }

    /**
     * The grid index for [pkg]'s ghost. A spot that still holds is returned as it is (chosen once). Otherwise the
     * first free neighbour (right, left, below, above, starting from a fixed turn picked by the package name),
     * or null when the page already has 3 or no neighbour is free.
     */
    fun choose(pkgs: List<String>, start: Int, cols: Int, haunted: Set<String>, spots: Map<String, Int>, pkg: String): Int? {
        val i = pkgs.indexOf(pkg)
        if (i < 0) return null
        val ok = valid(pkgs, start, cols, haunted, spots)
        ok[pkg]?.let { return start + it }
        if (ok.size >= MAX_PER_PAGE) return null
        val used = HashSet<Int>()
        ok.forEach { (p, to) -> used += pkgs.indexOf(p); used += to }
        if (i in used) return null
        val c = i % cols; val r = i / cols
        val order = listOf(c + 1 to r, c - 1 to r, c to r + 1, c to r - 1)
        val turn = (pkg.hashCode() and 0x7fffffff) % 4
        for (n in 0 until 4) {
            val (nc, nr) = order[(turn + n) % 4]
            if (nc !in 0 until cols || nr < 0) continue
            val j = nr * cols + nc
            if (j in pkgs.indices && j !in used) return start + j
        }
        return null
    }

    /** What to draw: each moved ghost swaps cells with the app that was in its spot. [moves] is real cell -> shown cell. */
    fun <T> arrange(items: List<T>, moves: Map<Int, Int>): List<T> {
        val out = items.toMutableList()
        for ((from, to) in moves) if (from in items.indices && to in items.indices) { out[to] = items[from]; out[from] = items[to] }
        return out
    }
}
