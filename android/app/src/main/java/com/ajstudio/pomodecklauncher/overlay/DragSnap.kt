package com.ajstudio.pomodecklauncher.overlay

import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.view.animation.Interpolator

/**
 * One shared drag helper for the overlay. It reports raw screen deltas, a tap, and the release velocity.
 * The caller owns the window position. It is not used by icon reordering.
 */
class DragTouch(
    view: View,
    private val onDrag: (dx: Float, dy: Float) -> Unit,
    private val onTap: () -> Unit,
    private val onRelease: (vx: Float, vy: Float) -> Unit,
    private val onStart: () -> Unit = {},
    private val onLongPress: (() -> Unit)? = null,
) : View.OnTouchListener {
    private val slop = ViewConfiguration.get(view.context).scaledTouchSlop
    private var tracker: VelocityTracker? = null
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var longDone = false
    private val longRun = Runnable { if (!dragging) { longDone = true; onLongPress?.invoke() } }

    init { view.setOnTouchListener(this) }

    override fun onTouch(v: View, e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracker?.recycle(); tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                lastX = e.rawX; lastY = e.rawY; downX = lastX; downY = lastY; dragging = false; longDone = false
                if (onLongPress != null) v.postDelayed(longRun, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(e)
                if (!dragging && (kotlin.math.abs(e.rawX - downX) > slop || kotlin.math.abs(e.rawY - downY) > slop)) {
                    dragging = true; v.removeCallbacks(longRun); onStart()
                }
                if (dragging) onDrag(e.rawX - lastX, e.rawY - lastY)
                lastX = e.rawX; lastY = e.rawY
            }
            MotionEvent.ACTION_UP -> {
                tracker?.addMovement(e)
                v.removeCallbacks(longRun)
                if (longDone) { /* the long press already ran */ } else if (dragging) {
                    tracker?.computeCurrentVelocity(1000)
                    onRelease(tracker?.xVelocity ?: 0f, tracker?.yVelocity ?: 0f)
                } else {
                    v.performClick(); onTap()
                }
                tracker?.recycle(); tracker = null
            }
            MotionEvent.ACTION_CANCEL -> {
                v.removeCallbacks(longRun)
                if (dragging) onRelease(0f, 0f)
                tracker?.recycle(); tracker = null
            }
        }
        return true
    }
}

/** Animates a float from [from] to [to] with an ease. Returns the animator so the caller can cancel it. */
fun animateEase(
    from: Float, to: Float, ms: Long = 260,
    interpolator: Interpolator = DecelerateInterpolator(1.8f),
    onUpdate: (Float) -> Unit, onEnd: () -> Unit = {},
): ValueAnimator = ValueAnimator.ofFloat(from, to).apply {
    duration = ms
    this.interpolator = interpolator
    addUpdateListener { onUpdate(it.animatedValue as Float) }
    addListener(object : android.animation.AnimatorListenerAdapter() {
        private var cancelled = false
        override fun onAnimationCancel(a: android.animation.Animator) { cancelled = true }
        override fun onAnimationEnd(a: android.animation.Animator) { if (!cancelled) onEnd() }
    })
    start()
}
