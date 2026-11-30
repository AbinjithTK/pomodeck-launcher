package com.ajstudio.pomodecklauncher.home

/**
 * Pomo's idle motion is only a slow breath now (see [PomoPoseRules.breathScale]); no drift, no tilt.
 * Everything else moves for a reason and lives in [PomoPoseRules].
 */
object PomoMotion {
    fun breath(t: Float, asleep: Boolean = false) = PomoPoseRules.breathScale(t, asleep)
}
