package com.ajstudio.pomodecklauncher.domain

/**
 * Haunted app tap logic, as a small state machine (pure, testable).
 * The first [dodges] taps within [windowMs] make the icon slip away; the next tap opens.
 * If the user stops tapping for [windowMs], that counts as "changed their mind".
 * It never refuses for good: long-press opens at once (handled by the UI).
 */
class HauntTracker(private val dodges: Int = 2, private val windowMs: Long = 8_000L) {
    sealed class Result {
        /** Slip away; [n] is 1-based. */
        data class Dodge(val n: Int) : Result()
        object Open : Result()
    }

    private data class Run(val firstAt: Long, var taps: Int, var lastAt: Long)
    private val runs = HashMap<String, Run>()

    fun tap(pkg: String, now: Long): Result {
        val r = runs[pkg]
        if (r == null || now - r.lastAt > windowMs) {
            runs[pkg] = Run(now, 1, now)
            return Result.Dodge(1)
        }
        r.taps++; r.lastAt = now
        return if (r.taps <= dodges) Result.Dodge(r.taps) else { runs.remove(pkg); Result.Open }
    }

    /** Runs that timed out, i.e. the user gave up. Call periodically; returns their packages. */
    fun expire(now: Long): List<String> {
        val gone = runs.filter { now - it.value.lastAt > windowMs }.keys.toList()
        gone.forEach { runs.remove(it) }
        return gone
    }
}
