package com.ajstudio.pomodecklauncher.home

import com.ajstudio.pomodecklauncher.data.Essential
import com.ajstudio.pomodecklauncher.data.LayoutStorage
import com.ajstudio.pomodecklauncher.data.LayoutStore
import com.ajstudio.pomodecklauncher.data.Resolved
import com.ajstudio.pomodecklauncher.domain.AppRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutSuggestTest {
    private val caps = Reorder.Caps(first = 4, rest = 4)
    private val hour = 60 * 60_000L
    // page 1: a b feed c, page 2: d work e f, page 3: g
    private val grid = listOf("a", "b", "feed", "c", "d", "work", "e", "f", "g")
    private val roles = mapOf("feed" to AppRole.DISTRACTION, "work" to AppRole.FOCUS, "clips" to AppRole.DISTRACTION)
    private fun role(p: String) = roles[p] ?: AppRole.NEUTRAL
    private fun propose(g: List<String> = grid, usage: Map<String, Long>) =
        LayoutSuggest.propose(g, caps, { it }, { it }, { it.uppercase() }, usage, ::role)

    @Test fun `a time sink leaves page 1 and a work app joins it, every move in words`() {
        val s = propose(usage = mapOf("feed" to 5 * hour, "work" to 2 * hour))!!
        assertEquals(listOf("a", "b", "c", "work", "d", "e", "f", "g", "feed"), s.grid)
        assertEquals(listOf("Move WORK from page 2 to page 1.", "Move G from page 3 to page 2.", "Move FEED from page 1 to page 3."), s.moves.map { it.words })
        assertTrue(s.text.startsWith("Want a calmer page 1? Move WORK from page 2 to page 1."))
        assertFalse(s.text.contains('\u2014') || s.text.contains("->") || s.text.contains('\u2192'))
    }

    @Test fun `it never hides or removes an app`() {
        val s = propose(usage = mapOf("feed" to 5 * hour, "work" to 2 * hour))!!
        assertEquals(grid.sorted(), s.grid.sorted())
    }

    @Test fun `little use or no second page means no suggestion`() {
        assertNull(propose(usage = mapOf("feed" to 10 * 60_000L)))
        assertNull(propose(listOf("a", "feed", "work"), mapOf("feed" to 5 * hour, "work" to 2 * hour)))
        assertNull(propose(usage = emptyMap()))
    }

    @Test fun `work apps already on page 1 and sinks further back are left alone`() {
        val g = listOf("work", "a", "b", "c", "feed", "d")
        assertNull(propose(g, mapOf("feed" to 9 * hour, "work" to 9 * hour)))
    }

    @Test fun `the preview stays short`() {
        val big = (1..30).map { "x$it" }
        val g = listOf("feed", "clips") + big.take(2) + big.drop(2) + listOf("work")
        val s = propose(g, mapOf("feed" to 5 * hour, "clips" to 4 * hour, "work" to hour))
        if (s != null) assertTrue(s.moves.size <= LayoutSuggest.MAX_MOVES)
    }

    @Test fun `one a day`() {
        assertTrue(LayoutSuggest.dueToday(null, 100))
        assertFalse(LayoutSuggest.dueToday(100, 100))
        assertTrue(LayoutSuggest.dueToday(99, 100))
    }

    @Test fun `apply goes through the store and can be undone`() {
        val m = HashMap<String, String>()
        val st = object : LayoutStorage {
            override fun layoutGet(k: String) = m[k]
            override fun layoutPut(k: String, v: String) { m[k] = v }
            override fun layoutRemove(k: String) { m.remove(k) }
        }
        val store = LayoutStore<String>(st, { it }, { 1_000L })
        val before = store.resolve(grid, emptyList())
        val s = propose(usage = mapOf("feed" to 5 * hour, "work" to 2 * hour))!!
        store.commit(before, Resolved(s.grid, before.dock, Essential.default()))
        assertEquals(s.grid, store.resolve(grid, emptyList()).grid)
        assertTrue(store.undo())
        assertEquals(grid.sorted(), store.resolve(grid, emptyList()).grid.sorted())
        assertEquals(before, store.resolve(grid, emptyList()))
    }
}
