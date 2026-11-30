package com.ajstudio.pomodecklauncher.home

/**
 * Icons step aside as the ghost passes. Pure: [vector] gives the offset (dp) for an icon whose centre is
 * ([dxDp], [dyDp]) from the ghost's centre. Inside [REACH_DP] the icon is pushed straight away from the ghost until it
 * sits [REACH_DP] away, so the ghost never overlaps the icon's glyph. Outside it the offset is zero, so an icon
 * returns to rest once the ghost is gone. Visual only, the saved order is never touched.
 */
object GhostNudge {
    /** Ghost radius plus icon glyph radius plus a little air. */
    const val REACH_DP = 50f

    fun vector(dxDp: Float, dyDp: Float): Pair<Float, Float> {
        val d = kotlin.math.sqrt(dxDp * dxDp + dyDp * dyDp)
        if (d >= REACH_DP) return 0f to 0f
        val push = REACH_DP - d
        // Right on top of the ghost: step aside sideways.
        val ux = if (d < 0.01f) 1f else dxDp / d
        val uy = if (d < 0.01f) 0f else dyDp / d
        return ux * push to uy * push
    }
}
