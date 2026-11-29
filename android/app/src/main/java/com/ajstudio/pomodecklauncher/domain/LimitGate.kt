package com.ajstudio.pomodecklauncher.domain

/**
 * The one place a launch from home asks "should Pomo pause first?". For now it always allows;
 * the limits item fills this in. Open anyway must stay reachable whatever it answers.
 */
object LimitGate {
    enum class Result { ALLOW }

    @Suppress("UNUSED_PARAMETER")
    fun check(pkg: String): Result = Result.ALLOW
}
