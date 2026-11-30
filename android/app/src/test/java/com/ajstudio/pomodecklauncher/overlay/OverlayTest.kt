package com.ajstudio.pomodecklauncher.overlay

import com.ajstudio.pomodecklauncher.domain.InMemoryStore
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayTest {
    private val w = 1080f
    private val s = 150f

    @Test fun snapsToNearestEdge() {
        assertEquals(EdgeSide.LEFT, OverlayMath.nearestSide(100f, s, w))
        assertEquals(EdgeSide.RIGHT, OverlayMath.nearestSide(700f, s, w))
        assertEquals(0f, OverlayMath.restLeft(EdgeSide.LEFT, s, w), 0f)
        assertEquals(w - s, OverlayMath.restLeft(EdgeSide.RIGHT, s, w), 0f)
        assertEquals(-s, OverlayMath.tuckedLeft(EdgeSide.LEFT, s, w), 0f)
        assertEquals(w, OverlayMath.tuckedLeft(EdgeSide.RIGHT, s, w), 0f)
    }

    @Test fun clampsTopInsideScreen() {
        assertEquals(60f, OverlayMath.clampTop(-5f, s, 2000f, 60f, 100f), 0f)
        assertEquals(1750f, OverlayMath.clampTop(1990f, s, 2000f, 60f, 100f), 0f)
        assertEquals(500f, OverlayMath.clampTop(500f, s, 2000f, 60f, 100f), 0f)
    }

    @Test fun dragPastEdgeTucks() {
        assertTrue(OverlayMath.shouldTuck(-80f, s, w, 0f, 2000f))            // more than 45% out on the left
        assertTrue(OverlayMath.shouldTuck(w - s + 80f, s, w, 0f, 2000f))     // same on the right
        assertFalse(OverlayMath.shouldTuck(-30f, s, w, 0f, 2000f))           // barely over: snaps back
        assertFalse(OverlayMath.shouldTuck(300f, s, w, 0f, 2000f))
    }

    @Test fun flingTowardNearestEdgeTucks() {
        assertTrue(OverlayMath.shouldTuck(20f, s, w, -2500f, 2000f))         // near left, flung left
        assertFalse(OverlayMath.shouldTuck(20f, s, w, 2500f, 2000f))         // near left, flung right: no
        assertTrue(OverlayMath.shouldTuck(w - s - 10f, s, w, 2500f, 2000f))
        assertFalse(OverlayMath.shouldTuck(20f, s, w, -500f, 2000f))         // slow
    }

    @Test fun pullOutStartsAtZeroEndsAtOneWithoutOvershoot() {
        assertEquals(0f, OverlayMath.pullOut(0f), 0.001f)
        assertEquals(1f, OverlayMath.pullOut(1f), 0f)
        assertTrue((1..99).none { OverlayMath.pullOut(it / 100f) > 1.0f })
    }

    @Test fun lineTouchZoneIsAtLeast32dp() {
        assertTrue(OverlayMath.LINE_TOUCH_DP >= 32f)
        assertEquals(3f, OverlayMath.LINE_DRAWN_DP, 0f)
    }

    @Test fun offByDefaultAndNeedsPermissionFirst() {
        val st = InMemoryStore()
        assertFalse(OverlayState.isOn(st::meta))
        assertEquals(OverlayState.Step.NEED_PERMISSION, OverlayState.stepForTurnOn(false))
        assertEquals(OverlayState.Step.TURN_ON, OverlayState.stepForTurnOn(true))
        st.setMeta(OverlayState.KEY_ON, "1")
        assertTrue(OverlayState.isOn(st::meta))
    }

    @Test fun runsOnlyWhenOnAllowedAndNotHidden() {
        assertFalse(OverlayState.shouldRun(false, true, 0, 10))
        assertFalse(OverlayState.shouldRun(true, false, 0, 10))
        assertFalse(OverlayState.shouldRun(true, true, 100, 10))
        assertTrue(OverlayState.shouldRun(true, true, 100, 100))
    }

    @Test fun hideForTodayLastsUntilLocalMidnight() {
        val z = ZoneId.of("Asia/Kolkata")
        val now = ZonedDateTime.of(2026, 11, 29, 21, 30, 0, 0, z).toInstant().toEpochMilli()
        val next = ZonedDateTime.of(2026, 11, 30, 0, 0, 0, 0, z).toInstant().toEpochMilli()
        assertEquals(next, OverlayState.nextMidnight(now, z))
    }

    @Test fun killedLineOnlyWhenPhoneStoppedIt() {
        assertTrue(OverlayState.wasKilled(true, 0, 10, "1", false))
        assertFalse(OverlayState.wasKilled(true, 0, 10, "0", false))     // stopped cleanly
        assertFalse(OverlayState.wasKilled(true, 0, 10, "1", true))      // still running
        assertFalse(OverlayState.wasKilled(false, 0, 10, "1", false))    // person turned it off
        assertFalse(OverlayState.wasKilled(true, 100, 10, "1", false))   // hidden for today
    }

    @Test fun copyHasNoDashesArrowsOrAppNames() {
        val all = listOf(OverlayCopy.SWITCH_ON, OverlayCopy.SWITCH_OFF, OverlayCopy.ASK_PERMISSION, OverlayCopy.PHONE_STEPS,
            OverlayCopy.KILLED, OverlayCopy.NOTIF_TITLE, OverlayCopy.NOTIF_TEXT)
        all.forEach { assertFalse(it, it.contains('\u2014') || it.contains("->") || it.contains('\u2192')) }
        val brands = listOf("xiaomi", "redmi", "miui", "poco", "samsung", "google", "pixel")
        all.forEach { line -> assertFalse(line, brands.any { line.lowercase().contains(it) }) }
    }
}
