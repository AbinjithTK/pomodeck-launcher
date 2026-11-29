package com.ajstudio.pomodecklauncher.home

import kotlin.math.PI
import kotlin.math.sin

/**
 * Pomo's idle motion: a slow drift, a breath and a faint tilt. Sums of slow sines with unrelated
 * periods, so it never repeats exactly and never jerks. Small and calm; the home screen draws it
 * in the draw phase only. Units are dp, scale and degrees. [t] is seconds.
 */
object PomoMotion {
    private fun wave(t: Float, period: Float, phase: Float = 0f) = sin(2f * PI.toFloat() * t / period + phase)

    fun dy(t: Float) = 3f * wave(t, 4.6f) + 1f * wave(t, 7.3f, 0.8f)
    fun dx(t: Float) = 1.6f * wave(t, 6.1f, 1.9f)
    fun breath(t: Float) = 1f + 0.014f * wave(t, 3.9f)
    fun tilt(t: Float) = 1.2f * wave(t, 5.3f, 0.4f)

    /** The soft shadow under Pomo narrows a little as Pomo drifts up. */
    fun shadow(t: Float) = (1f - dy(t) / 40f).coerceIn(0.85f, 1.15f)

    /** Reach of every term, for the tests: Pomo never wanders more than this many dp. */
    const val MAX_DY = 4f
    const val MAX_DX = 1.6f
}
