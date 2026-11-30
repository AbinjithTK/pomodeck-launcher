package com.ajstudio.pomodecklauncher.home

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Why Pomo moves. If the cause is IDLE, Pomo only breathes, and after 30 s of that the clock stops. */
enum class PomoCause { IDLE, PRESS, LONG_PRESS, DRAG, TYPING, SPEAKING, NOTICE, SLEEP }

/** One pose: offsets in dp, rotation in degrees, scale as a factor. */
data class Pose(val dx: Float, val dy: Float, val rot: Float, val scale: Float) {
    companion object { val REST = Pose(0f, 0f, 0f, 1f) }
}

/**
 * Pure rules for Pomo's motion (spec docs/design/v15-pomo-motion.md). No Android here, so the caps
 * and the reason-to-motion table are unit tested. All values are small on purpose.
 */
object PomoPoseRules {
    const val MAX_IDLE_SCALE = 1.012f
    const val MAX_SLEEP_SCALE = 1.008f
    const val MAX_REACT_DP = 3f
    const val MAX_ROT = 4f
    const val SPEAK_DP = 1.0f
    const val SPEAK_DEG = 1.5f
    const val SPEAK_SCALE = 1.015f
    const val LOOK_DP = 2f
    const val LOOK_DEG = 3f
    const val PRESS_SCALE = 0.97f
    const val IDLE_STOP_MS = 30_000L
    const val NOTICE_MS = 1_500L
    /** A calm reading pace for the sway. The text timer is faster; the face follows words, not letters. */
    const val WORDS_PER_SEC = 2.2f

    private fun twoPi() = 2f * PI.toFloat()

    fun cause(
        touching: Boolean, dragging: Boolean, typing: Boolean, speaking: Boolean,
        newItemAgeMs: Long, asleep: Boolean, longPress: Boolean = false,
    ): PomoCause = when {
        dragging -> PomoCause.DRAG
        touching && longPress -> PomoCause.LONG_PRESS
        touching -> PomoCause.PRESS
        typing -> PomoCause.TYPING
        speaking -> PomoCause.SPEAKING
        newItemAgeMs in 0 until NOTICE_MS -> PomoCause.NOTICE
        asleep -> PomoCause.SLEEP
        else -> PomoCause.IDLE
    }

    /** A slow breath: 5 s (7 s asleep), scale from 1.0 up to 1.012 (1.008) and back. Never below 1. */
    fun breathScale(tSec: Float, asleep: Boolean): Float {
        val period = if (asleep) 7f else 5f
        val amp = (if (asleep) MAX_SLEEP_SCALE else MAX_IDLE_SCALE) - 1f
        return 1f + amp * (0.5f - 0.5f * cos(twoPi() * tSec / period))
    }

    /** Word-paced sway while speaking: one cycle per three words. [ramp] 0..1 fades it in and out. */
    fun speakPose(tSec: Float, wordsPerSec: Float, ramp: Float): Pose {
        val r = ramp.coerceIn(0f, 1f)
        if (r == 0f) return Pose.REST
        val ph = twoPi() * (wordsPerSec / 3f) * tSec
        return Pose(
            dx = 0f,
            dy = SPEAK_DP * sin(ph + 1.1f) * r,
            rot = SPEAK_DEG * sin(ph) * r,
            scale = 1f + (SPEAK_SCALE - 1f) * (0.5f + 0.5f * sin(ph + 0.6f)) * r,
        )
    }

    /** Lean while dragged: follows sideways speed, at most 4 degrees either way. */
    fun leanDeg(velocityXPxPerS: Float, density: Float): Float =
        (velocityXPxPerS / density * 0.0025f).coerceIn(-MAX_ROT, MAX_ROT)

    /** A small look toward the bubble: [dir] is -1 (left) or 1 (right), [k] 0..1 is how far it has eased. */
    fun lookPose(dir: Float, k: Float): Pose {
        val s = dir.coerceIn(-1f, 1f) * k.coerceIn(0f, 1f)
        return Pose(LOOK_DP * s, 0f, LOOK_DEG * s, 1f)
    }

    /** Follow a target without overshoot: closes the gap by an exponential, so the face lags the finger a little. */
    fun follow(pos: Float, target: Float, dtSec: Float, tauSec: Float): Float {
        if (tauSec <= 0f || dtSec <= 0f) return target
        val a = 1f - exp(-dtSec / tauSec)
        return pos + (target - pos) * a
    }

    /** The frame clock may run only while resumed and awake, and stops after 30 s with nothing to do. */
    fun clockShouldRun(resumed: Boolean, screenOn: Boolean, cause: PomoCause, idleMs: Long): Boolean =
        resumed && screenOn && (cause != PomoCause.IDLE || idleMs < IDLE_STOP_MS)

    /** Animations are off only when the system scale is exactly 0. */
    fun isReduced(animatorScale: Float): Boolean = animatorScale == 0f

    /** True when the pose stays inside the caps (used by tests and as a guard). */
    fun withinCaps(p: Pose): Boolean =
        abs(p.dx) <= MAX_REACT_DP && abs(p.dy) <= MAX_REACT_DP && abs(p.rot) <= MAX_ROT
}
