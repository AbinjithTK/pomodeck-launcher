package com.ajstudio.pomodecklauncher.home

/**
 * The look of a haunt move. The ghost drifts over the grid, pauses over one or two spots as if looking for a
 * place to hide, then slips into the gap. The other apps shift along when it starts the last leg ([flipAt]), so
 * the gap is open when it arrives. Positions are absolute page cells (col, row); the tile subtracts the cell it
 * currently sits in. When the app is first haunted its icon turns into the ghost at the start. No shake, no bounce.
 */
object GhostTravel {
    const val MS = 1700
    const val DWELL = 250
    private const val TURN_END = 0.30f

    private fun smooth(f: Float): Float { val c = f.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }

    /** Time of one drift leg between two stops. */
    fun legMs(peeks: Int) = (MS - DWELL * peeks) / (peeks + 1)

    /** When the others start to shift: the start of the last leg. */
    fun flipAt(peeks: Int) = MS - legMs(peeks)

    /** 0 while it is the icon, 1 once it is the ghost. Without [fresh] it is already the ghost. */
    fun morph(t: Int, fresh: Boolean): Float = if (!fresh) 1f else smooth(t.toFloat() / (MS * TURN_END))

    /** Absolute cell position (col, row) at [t] ms along [path] (start, peeks, end). At or after [MS] it is the end. */
    fun at(path: List<Pair<Int, Int>>, t: Int): Pair<Float, Float> {
        val end = path.last()
        if (path.size < 2 || t >= MS) return end.first.toFloat() to end.second.toFloat()
        val leg = legMs(path.size - 2)
        var rest = t.coerceAtLeast(0)
        for (k in 0 until path.size - 1) {
            if (rest < leg) {
                val p = smooth(rest.toFloat() / leg)
                val a = path[k]; val b = path[k + 1]
                return (a.first + (b.first - a.first) * p) to (a.second + (b.second - a.second) * p)
            }
            rest -= leg
            if (k < path.size - 2) {
                if (rest < DWELL) return path[k + 1].let { it.first.toFloat() to it.second.toFloat() }
                rest -= DWELL
            }
        }
        return end.first.toFloat() to end.second.toFloat()
    }

    /** With animations off the old order is kept this long, so three quick taps on the old cell still reach the haunted app. */
    const val STILL_HOLD_MS = 1500

    /** When the others shift after a flee starts. */
    fun flipDelayMs(peeks: Int, still: Boolean) = if (still) STILL_HOLD_MS else flipAt(peeks)

    fun enabled(animatorScale: Float) = animatorScale != 0f
}
