package com.ajstudio.pomodecklauncher.overlay

import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp

enum class EdgeSide { LEFT, RIGHT }

/** Pure snap and tuck maths for the floating Pomo. All values are pixels. No Android types, so it is unit tested. */
object OverlayMath {
    /** Which screen edge the bubble is nearer to. */
    fun nearestSide(left: Float, size: Float, screenW: Float): EdgeSide =
        if (left + size / 2f < screenW / 2f) EdgeSide.LEFT else EdgeSide.RIGHT

    /** Resting x (left edge of the bubble) when it sits against [side]. */
    fun restLeft(side: EdgeSide, size: Float, screenW: Float, margin: Float = 0f): Float =
        if (side == EdgeSide.LEFT) margin else screenW - size - margin

    /** x when the bubble is fully off screen on [side] (where it slides to before the red line appears). */
    fun tuckedLeft(side: EdgeSide, size: Float, screenW: Float): Float =
        if (side == EdgeSide.LEFT) -size else screenW

    fun clampTop(top: Float, size: Float, screenH: Float, topInset: Float, bottomInset: Float): Float =
        top.coerceIn(topInset, (screenH - size - bottomInset).coerceAtLeast(topInset))

    /** How far the bubble sticks out past a screen edge (0 when fully inside). */
    fun overshoot(left: Float, size: Float, screenW: Float): Float = when {
        left < 0f -> -left
        left + size > screenW -> left + size - screenW
        else -> 0f
    }

    /**
     * Tuck into the red line when the bubble was dragged well past an edge (about half of it),
     * or flung toward the edge it is nearest to faster than [flingPxPerSec].
     */
    fun shouldTuck(left: Float, size: Float, screenW: Float, velocityX: Float, flingPxPerSec: Float): Boolean {
        if (overshoot(left, size, screenW) >= size * 0.45f) return true
        val towardNearest = when (nearestSide(left, size, screenW)) {
            EdgeSide.LEFT -> -velocityX
            EdgeSide.RIGHT -> velocityX
        }
        return towardNearest >= flingPxPerSec
    }

    /** Damped spring from 0 to 1 with a little overshoot. t in 0..1. Used to pull Pomo out of the line. */
    fun spring(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        if (x >= 1f) return 1f
        return 1f - exp(-7.0 * x).toFloat() * cos(2.0 * PI * 1.3 * x).toFloat()
    }

    const val LINE_DRAWN_DP = 3f
    /** The touch zone is at least 32 dp; the drawn line is only 3 dp. */
    const val LINE_TOUCH_DP = 36f
}

/** What the opt-in switch means, kept free of Android so it can be tested. Stored in the usage.db meta table. */
object OverlayState {
    const val KEY_ON = "overlay_on"
    const val KEY_HIDE_UNTIL = "overlay_hide_until"
    const val KEY_ALIVE = "overlay_alive"
    const val KEY_SIDE = "overlay_side"
    const val KEY_Y = "overlay_y"

    fun isOn(meta: (String) -> String?): Boolean = meta(KEY_ON) == "1"

    fun hiddenUntil(meta: (String) -> String?): Long = meta(KEY_HIDE_UNTIL)?.toLongOrNull() ?: 0L

    /** Asking to turn it on: go straight on when the phone allows drawing over apps, else send the person to Settings first. */
    enum class Step { TURN_ON, NEED_PERMISSION }

    fun stepForTurnOn(canDrawOverlays: Boolean) = if (canDrawOverlays) Step.TURN_ON else Step.NEED_PERMISSION

    /** The bubble should be on screen now. */
    fun shouldRun(on: Boolean, canDrawOverlays: Boolean, hiddenUntil: Long, now: Long): Boolean =
        on && canDrawOverlays && now >= hiddenUntil

    /** "Hide for today" lasts until the next local midnight. */
    fun nextMidnight(now: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    /**
     * The bubble died without being hidden by the person: it was on, not hidden, the last run never marked
     * a clean stop, and the service is not running now (the process was cleaned up).
     */
    fun wasKilled(on: Boolean, hiddenUntil: Long, now: Long, aliveMark: String?, serviceRunning: Boolean): Boolean =
        on && now >= hiddenUntil && aliveMark == "1" && !serviceRunning
}

object OverlayCopy {
    const val SWITCH_TITLE = "Show Pomo over other apps"
    const val SWITCH_ON = "On. A small Pomo floats on top. Use Hide Pomo in its notification to put it away."
    const val SWITCH_OFF = "Off. Pomo only shows on the home screen."
    const val ASK_PERMISSION = "Android needs you to allow this once. Settings will open. Turn on \"Allow display over other apps\" for this launcher, then come back."
    const val PHONE_STEPS = "On Xiaomi phones, also turn on \"Display pop-up windows while running in the background\" and \"Autostart\" in the app's settings. Without them the phone may hide Pomo after a while."
    const val KILLED = "Your phone may have stopped Pomo in the background. Open the battery settings for this app and allow it to run, then I can stay on top."
    const val NOTIF_TITLE = "Pomo is on top"
    const val NOTIF_TEXT = "Pomo floats over your screen because you turned it on."
}
