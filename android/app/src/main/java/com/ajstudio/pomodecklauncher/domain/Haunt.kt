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


/** The grid cell a haunted app had before it was first haunted, so Stop haunting can put it back. Stays on the phone. */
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

