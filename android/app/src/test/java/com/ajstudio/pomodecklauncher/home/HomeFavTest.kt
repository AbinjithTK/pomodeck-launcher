package com.ajstudio.pomodecklauncher.home

import com.ajstudio.pomodecklauncher.data.Essential
import com.ajstudio.pomodecklauncher.data.Layout
import com.ajstudio.pomodecklauncher.data.LayoutStorage
import com.ajstudio.pomodecklauncher.data.LayoutStore
import com.ajstudio.pomodecklauncher.data.Resolved
import com.ajstudio.pomodecklauncher.domain.Visemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFavTest {
    private val m = HashMap<String, String>()
    private val st = object : LayoutStorage {
        override fun layoutGet(k: String) = m[k]
        override fun layoutPut(k: String, v: String) { m[k] = v }
        override fun layoutRemove(k: String) { m.remove(k) }
    }
    private val store = LayoutStore<String>(st, { it }, { 1_000L })
    private val apps = listOf("a", "b", "c", "d", "e", "f", "g")
    private val caps = Reorder.Caps(3, 4)

    @Test fun `seeding keeps page one and the dock exactly, and the rest stay in search only`() {
        val legacy = store.resolve(apps, listOf("a"))
        val seeded = Resolved(Reorder.pages(legacy.grid, caps)[0], legacy.dock, legacy.essentials, favs = true)
        store.commit(legacy, seeded)
        val now = store.resolve(apps, listOf("zzz"))
        assertTrue(now.favs)
        assertEquals(listOf("b", "c", "d"), now.grid)
        assertEquals(listOf("a"), now.dock)
        // A new app after the update does not land on home on its own.
        assertEquals(listOf("b", "c", "d"), store.resolve(apps + "h", listOf("a")).grid)
    }

    @Test fun `a layout without the favourites line is the old pages, and undo goes back to it`() {
        val legacy = store.resolve(apps, listOf("a"))
        assertFalse(legacy.favs)
        store.commit(legacy, Resolved(listOf("b"), listOf("a"), legacy.essentials, favs = true))
        assertTrue(Layout.decode(m["current"])!!.favs)
        assertTrue(store.undo())
        val back = store.resolve(apps, listOf("a"))
        assertFalse(back.favs)
        assertEquals(legacy.grid, back.grid)
    }

    @Test fun `an uninstalled favourite keeps its place when it comes back`() {
        val legacy = store.resolve(apps, listOf("a"))
        store.commit(legacy, Resolved(listOf("c", "b"), listOf("a"), legacy.essentials, favs = true))
        val saved = m.toMap()
        assertEquals(listOf("b"), store.resolve(apps - "c", listOf("a")).grid)
        assertEquals(saved, m.toMap())
        assertEquals(listOf("c", "b"), store.resolve(apps, listOf("a")).grid)
    }

    @Test fun `the mouth follows each letter as it is typed, th is one shape, a space rests`() {
        val s = "that is ok"
        assertEquals(Visemes.THH, Visemes.at(s, 0))
        assertEquals(Visemes.THH, Visemes.at(s, 1))
        assertEquals(Visemes.AAH, Visemes.at(s, 2))
        assertEquals(Visemes.REST, Visemes.at(s, 4))
        assertEquals(Visemes.OOO, Visemes.at(s, 8))
        assertEquals(Visemes.REST, Visemes.at(s, 99))
    }

    @Test fun `the trip drifts over its stops, pauses on them, ends in the gap and turns the icon into the ghost`() {
        assertTrue(GhostTravel.MS in 1400..2000)
        for (peeks in 0..2) {
            val path = listOf(0 to 0) + (1..peeks).map { it to it } + (3 to 4)
            val first = GhostTravel.at(path, 0)
            assertEquals(0f to 0f, first)
            var last = first
            for (t in 10..GhostTravel.MS step 10) {
                val (x, y) = GhostTravel.at(path, t)
                assertTrue("no jumps", kotlin.math.abs(x - last.first) < 0.3f && kotlin.math.abs(y - last.second) < 0.3f)
                last = x to y
            }
            assertEquals(3f to 4f, GhostTravel.at(path, GhostTravel.MS))
            // It rests on every peek for the whole pause.
            for (k in 1..peeks) {
                val at = k * GhostTravel.legMs(peeks) + (k - 1) * GhostTravel.DWELL
                assertEquals(k.toFloat() to k.toFloat(), GhostTravel.at(path, at + GhostTravel.DWELL / 2))
            }
            assertTrue(GhostTravel.flipAt(peeks) in 0 until GhostTravel.MS)
        }
        assertEquals(0f, GhostTravel.morph(0, true), 0f); assertEquals(1f, GhostTravel.morph(GhostTravel.MS, true), 0f)
        assertEquals(1f, GhostTravel.morph(0, false), 0f)
        assertFalse(GhostTravel.enabled(0f))
    }    @Test fun `a run-away dodge writes nothing, so the saved order and undo are untouched`() {
        val legacy = store.resolve(apps, listOf("a"))
        store.commit(legacy, Resolved(listOf("b", "c"), listOf("a"), legacy.essentials, favs = true))
        val saved = m.toMap()
        // The dart is a draw offset on the icon: the haunt tracker is the only state a tap touches.
        val t = com.ajstudio.pomodecklauncher.domain.HauntTracker()
        t.tap("b", 1_000L); t.tap("b", 1_500L)
        assertEquals(saved, m.toMap())
        assertTrue(store.undoAvailable())
    }

    @Test fun `pomo's idle motion stays small and smooth`() {
        var prev = PomoMotion.dy(0f)
        var t = 0f
        while (t < 60f) {
            t += 0.016f
            val d = PomoMotion.dy(t)
            assertTrue(kotlin.math.abs(d) <= PomoMotion.MAX_DY + 0.01f)
            assertTrue("no jumps", kotlin.math.abs(d - prev) < 0.2f)
            assertTrue(kotlin.math.abs(PomoMotion.dx(t)) <= PomoMotion.MAX_DX + 0.01f)
            assertTrue(PomoMotion.breath(t) in 0.98f..1.02f)
            prev = d
        }
    }
}
