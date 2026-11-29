package com.ajstudio.pomodecklauncher.home

import com.ajstudio.pomodecklauncher.data.Essential
import com.ajstudio.pomodecklauncher.data.LayoutStorage
import com.ajstudio.pomodecklauncher.data.LayoutStore
import com.ajstudio.pomodecklauncher.data.Resolved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostHopTest {
    @Test fun `only haunted apps hop, and not when animations are off`() {
        assertTrue(GhostHop.enabled(1f, haunted = true))
        assertFalse(GhostHop.enabled(1f, haunted = false))
        assertFalse(GhostHop.enabled(0f, haunted = true))
    }

    @Test fun `a hop is under one and a half seconds and stays in the row`() {
        for (cols in 3..5) for (col in 0 until cols) {
            val p = GhostHop.plan(col, cols)
            assertTrue(p.durationMs < 1500)
            val end = col + p.hops * p.dir
            assertTrue("col $col of $cols", end in 0 until cols)
            for (t in 0..p.durationMs step 20) {
                val (x, _, a) = GhostHop.at(p, t)
                assertTrue(col + x >= -0.01f && col + x <= cols - 1 + 0.01f)
                assertTrue(a in 0f..1f)
            }
            assertEquals(0f, GhostHop.at(p, p.durationMs).third)
        }
    }

    @Test fun `the stored order is unchanged after a hop`() {
        val m = HashMap<String, String>()
        val st = object : LayoutStorage {
            override fun layoutGet(k: String) = m[k]
            override fun layoutPut(k: String, v: String) { m[k] = v }
            override fun layoutRemove(k: String) { m.remove(k) }
        }
        val store = LayoutStore<String>(st, { it }, { 1_000L })
        val apps = listOf("a", "b", "haunted", "c", "d", "e")
        store.commit(store.resolve(apps, emptyList()), Resolved(listOf("c", "haunted", "a", "b", "d", "e"), emptyList(), Essential.default()))
        val saved = m.toMap()
        val shown = store.resolve(apps, emptyList()).grid
        // Play a whole hop for the haunted icon, frame by frame, as the home screen does.
        val p = GhostHop.plan(shown.indexOf("haunted") % 4, 4)
        for (t in 0..p.durationMs step 16) GhostHop.at(p, t)
        assertEquals(saved, m.toMap())
        assertEquals(shown, store.resolve(apps, emptyList()).grid)
    }
}
