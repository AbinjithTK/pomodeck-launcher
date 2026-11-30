package com.ajstudio.pomodecklauncher.home

import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostFlightTest {
    private val cw = 80f
    private val ch = 88f
    private val paths = listOf(
        listOf(0 to 0, 3 to 2),
        listOf(1 to 0, 3 to 1, 0 to 3),
        listOf(0 to 3, 2 to 2, 3 to 0, 1 to 1),
    )

    @Test fun `the flight is curved, ends exactly in the gap and stays on the page`() {
        for (p in paths) {
            val straightMid = (p[0].first + p[1].first) / 2f
            var curved = false
            for (t in 0..GhostTravel.MS step 10) {
                val (x, y) = GhostTravel.at(p, t, cols = 4)
                assertTrue(x in 0f..3f && y >= 0f)
                val (sx, sy) = straight(p, t)
                if (abs(x - sx) + abs(y - sy) > 0.1f) curved = true
            }
            assertTrue("bends away from the straight line", curved)
            assertEquals(p.last().first.toFloat() to p.last().second.toFloat(), GhostTravel.at(p, GhostTravel.MS, 4))
            assertTrue(straightMid.isFinite())
        }
    }

    @Test fun `bank leans into travel, bob only while flying, squash only after landing and no overshoot`() {
        val p = listOf(0 to 0, 3 to 0)
        assertTrue(GhostTravel.pose(p, GhostTravel.legMs(0) / 2, 4).bankDeg > 1f)
        assertTrue(GhostTravel.pose(listOf(3 to 0, 0 to 0), GhostTravel.legMs(0) / 2, 4).bankDeg < -1f)
        assertEquals(0f, GhostTravel.pose(p, 0, 4).bobCells, 0.0001f)
        for (t in 0..GhostTravel.TOTAL_MS step 10) {
            val po = GhostTravel.pose(p, t, 4)
            assertTrue(abs(po.bankDeg) <= 12f)
            if (t < GhostTravel.MS) assertEquals(1f, po.scaleY, 0f)
            assertTrue(po.scaleY in 0.89f..1f && po.scaleX in 1f..1.09f)
        }
        assertTrue(GhostTravel.pose(p, GhostTravel.MS + GhostTravel.LAND_MS / 2, 4).scaleY < 0.95f)
        val end = GhostTravel.pose(p, GhostTravel.TOTAL_MS, 4)
        assertEquals(1f, end.scaleY, 0.0001f); assertEquals(0f, end.bobCells, 0.0001f)
    }

    @Test fun `no icon overlaps the ghost at any sampled frame once nudged, and all rest after`() {
        for (p in paths) for (t in 0..GhostTravel.TOTAL_MS step 10) {
            val (gx, gy) = GhostTravel.at(p, t, 4)
            for (c in 0..3) for (r in 0..3) {
                val (nx, ny) = GhostNudge.vector((c - gx) * cw, (r - gy) * ch)
                val dx = (c - gx) * cw + nx; val dy = (r - gy) * ch + ny
                assertTrue("overlap at t=$t cell $c,$r", sqrt(dx * dx + dy * dy) >= GhostNudge.REACH_DP - 0.01f)
            }
        }
    }

    @Test fun `the nudge is zero far from the ghost and points away from it`() {
        assertEquals(0f to 0f, GhostNudge.vector(GhostNudge.REACH_DP, 0f))
        assertEquals(0f to 0f, GhostNudge.vector(0f, -200f))
        assertTrue(GhostNudge.vector(10f, 0f).first > 0f)
        assertTrue(GhostNudge.vector(0f, -10f).second < 0f)
    }

    private fun straight(p: List<Pair<Int, Int>>, t: Int): Pair<Float, Float> {
        // Same timing, no arc: compare positions with the arc term removed by sampling the leg ends.
        val leg = GhostTravel.legMs(p.size - 2)
        var rest = t; var k = 0
        while (k < p.size - 1) {
            if (rest < leg) {
                val f = rest.toFloat() / leg; val s = f * f * (3 - 2 * f)
                return (p[k].first + (p[k + 1].first - p[k].first) * s) to (p[k].second + (p[k + 1].second - p[k].second) * s)
            }
            rest -= leg
            if (k < p.size - 2) { if (rest < GhostTravel.DWELL) return p[k + 1].first.toFloat() to p[k + 1].second.toFloat(); rest -= GhostTravel.DWELL }
            k++
        }
        return p.last().first.toFloat() to p.last().second.toFloat()
    }
}
