package com.ajstudio.pomodecklauncher.home

import com.ajstudio.pomodecklauncher.overlay.OverlayMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PomoPoseTest {
    private val R = PomoPoseRules

    @Test fun `cause priority`() {
        fun c(t: Boolean = false, d: Boolean = false, ty: Boolean = false, sp: Boolean = false, age: Long = 99_999, a: Boolean = false, lp: Boolean = false) =
            R.cause(t, d, ty, sp, age, a, lp)
        assertEquals(PomoCause.IDLE, c())
        assertEquals(PomoCause.DRAG, c(t = true, d = true, ty = true, sp = true, a = true))
        assertEquals(PomoCause.PRESS, c(t = true, ty = true, sp = true))
        assertEquals(PomoCause.LONG_PRESS, c(t = true, lp = true))
        assertEquals(PomoCause.TYPING, c(ty = true, sp = true, age = 0))
        assertEquals(PomoCause.SPEAKING, c(sp = true, age = 0, a = true))
        assertEquals(PomoCause.NOTICE, c(age = 100, a = true))
        assertEquals(PomoCause.IDLE, c(age = 1_500))
        assertEquals(PomoCause.SLEEP, c(a = true))
    }

    @Test fun `lean is zero at rest, clamps and follows direction`() {
        assertEquals(0f, R.leanDeg(0f, 3f), 0f)
        assertEquals(4f, R.leanDeg(1_000_000f, 3f), 0f)
        assertEquals(-4f, R.leanDeg(-1_000_000f, 3f), 0f)
        assertTrue(R.leanDeg(900f, 3f) > 0f && R.leanDeg(-900f, 3f) < 0f)
    }

    @Test fun `breath stays in range and sleep is slower and smaller`() {
        var t = 0f
        var maxAwake = 0f; var maxAsleep = 0f
        while (t < 60f) {
            val a = R.breathScale(t, false); val s = R.breathScale(t, true)
            assertTrue(a in 1f..1.0121f); assertTrue(s in 1f..1.0081f)
            maxAwake = maxOf(maxAwake, a); maxAsleep = maxOf(maxAsleep, s)
            t += 0.05f
        }
        assertTrue(maxAsleep < maxAwake)
        // Slower: after 1 s the awake breath has risen further than the sleeping one.
        assertTrue(R.breathScale(1f, false) > R.breathScale(1f, true))
    }

    @Test fun `speaking sway rests at ramp 0, stays inside caps and has no jumps`() {
        assertEquals(Pose.REST, R.speakPose(3f, R.WORDS_PER_SEC, 0f))
        var prev = R.speakPose(0f, R.WORDS_PER_SEC, 1f)
        var t = 0f
        while (t < 20f) {
            t += 1f / 60f
            val p = R.speakPose(t, R.WORDS_PER_SEC, 1f)
            assertTrue(abs(p.rot) <= 1.5f + 1e-4f)
            assertTrue(abs(p.dy) <= 1.0f + 1e-4f)
            assertTrue(p.scale in 1f..1.0151f)
            assertTrue("no jumps", abs(p.rot - prev.rot) < 0.15f)
            prev = p
        }
        // One sway cycle is about 1.4 s at the reading pace.
        val cycle = 3f / R.WORDS_PER_SEC
        assertTrue(cycle in 1.1f..1.6f)
    }

    @Test fun `clock stops when idle, backgrounded or screen off`() {
        assertFalse(R.clockShouldRun(false, true, PomoCause.DRAG, 0))
        assertFalse(R.clockShouldRun(true, false, PomoCause.DRAG, 0))
        assertTrue(R.clockShouldRun(true, true, PomoCause.IDLE, 29_000))
        assertFalse(R.clockShouldRun(true, true, PomoCause.IDLE, 30_000))
        assertTrue(R.clockShouldRun(true, true, PomoCause.SPEAKING, 90_000))
    }

    @Test fun `animations off only at exactly zero`() {
        assertTrue(R.isReduced(0f)); assertFalse(R.isReduced(0.5f)); assertFalse(R.isReduced(1f))
    }

    @Test fun `follow closes the gap without overshoot`() {
        var p = 0f
        repeat(200) {
            p = R.follow(p, 100f, 1f / 60f, 0.06f)
            assertTrue(p in 0f..100f)
        }
        assertEquals(100f, p, 0.5f)
        assertEquals(50f, R.follow(0f, 50f, 0.016f, 0f), 0f)
    }

    @Test fun `the overlay pull out never overshoots`() {
        var prev = 0f
        for (i in 0..100) {
            val v = OverlayMath.pullOut(i / 100f)
            assertTrue(v in 0f..1f); assertTrue(v >= prev - 1e-6f); prev = v
        }
        assertEquals(1f, OverlayMath.pullOut(1f), 0f)
    }

    @Test fun `no pose helper goes past the caps`() {
        for (k in listOf(0f, 0.5f, 1f)) for (d in listOf(-1f, 1f)) assertTrue(R.withinCaps(R.lookPose(d, k)))
        var t = 0f
        while (t < 30f) { assertTrue(R.withinCaps(R.speakPose(t, R.WORDS_PER_SEC, 1f))); t += 0.1f }
        assertTrue(R.MAX_REACT_DP <= 3f && R.MAX_ROT <= 4f)
        assertTrue(R.PRESS_SCALE >= 0.97f)
    }
}
