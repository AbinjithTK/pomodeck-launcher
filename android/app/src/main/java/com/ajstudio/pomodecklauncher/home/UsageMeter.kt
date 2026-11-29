package com.ajstudio.pomodecklauncher.home

import com.ajstudio.pomodecklauncher.domain.AppRole

/**
 * The small usage line under each icon and the red outline. Reads only today's totals, on the phone.
 * shortcut: fixed limits for everyone; upgrade to the person's own usual day once there is a week of data.
 */
object UsageMeter {
    const val HOUR_MS = 60L * 60 * 1000
    /** A time-waster is "a lot" from 45 minutes; any other app from 2 hours. */
    const val DISTRACTION_LIMIT_MS = 45L * 60 * 1000
    const val ANY_LIMIT_MS = 2L * HOUR_MS

    /** How long the line is: today's time as a share of one hour, capped at a full line. */
    fun share(ms: Long): Float = (ms.toFloat() / HOUR_MS).coerceIn(0f, 1f)

    fun heavy(ms: Long, role: AppRole): Boolean = when (role) {
        AppRole.ESSENTIAL, AppRole.FOCUS -> ms >= ANY_LIMIT_MS * 2
        AppRole.DISTRACTION -> ms >= DISTRACTION_LIMIT_MS
        AppRole.NEUTRAL -> ms >= ANY_LIMIT_MS
    }
}
