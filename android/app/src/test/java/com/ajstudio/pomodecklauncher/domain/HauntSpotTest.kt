package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.data.Layout
import com.ajstudio.pomodecklauncher.home.Reorder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HauntSpotTest {
    private val page = listOf("a", "b", "c", "d", "e", "f", "g", "h")

    @Test fun `a spot is a neighbour cell and is chosen once`() {
        val spots = InMemoryHauntSpots()
        val s = HauntSpots.choose(page, 0, 4, setOf("b"), spots.spots(), "b")!!
        assertTrue(s in listOf(0, 2, 5))   // left, right or below, never itself
        spots.setSpot("b", s)
        // Asking again, even with more apps haunted, returns the same cell.
        assertEquals(s, HauntSpots.choose(page, 0, 4, setOf("b", "c"), spots.spots(), "b"))
        assertEquals(mapOf("b" to s), spots.spots())
    }

    @Test fun `the ghost and its neighbour swap in the drawing only`() {
        val shown = HauntSpots.arrange(page, mapOf(1 to 2))
        assertEquals(listOf("a", "c", "b", "d", "e", "f", "g", "h"), shown)
        assertEquals("the real list is untouched", listOf("a", "b", "c", "d", "e", "f", "g", "h"), page)
    }

    @Test fun `a spot never changes the stored order or Undo`() {
        val m = HashMap<String, String>()
        val store = com.ajstudio.pomodecklauncher.data.LayoutStore<String>(
            object : com.ajstudio.pomodecklauncher.data.LayoutStorage {
                override fun layoutGet(k: String) = m[k]
                override fun layoutPut(k: String, v: String) { m[k] = v }
                override fun layoutRemove(k: String) { m.remove(k) }
            }, key = { it })
        val legacy = store.resolve(page, listOf("a"))
        store.commit(legacy, com.ajstudio.pomodecklauncher.data.Resolved(listOf("c", "b"), listOf("a"), legacy.essentials, favs = true))
        val saved = m.toMap()
        val spots = InMemoryHauntSpots()
        val grid = store.resolve(page, listOf("a")).grid
        HauntSpots.choose(grid, 0, 4, setOf("c"), spots.spots(), "c")?.let { spots.setSpot("c", it) }
        HauntSpots.valid(grid, 0, 4, setOf("c"), spots.spots())
        assertEquals(saved, m.toMap())
        assertEquals(grid, store.resolve(page, listOf("a")).grid)
        assertTrue(store.undoAvailable())
    }

    @Test fun `a spot that no longer fits falls back to the real cell`() {
        val haunted = setOf("b")
        val spots = mapOf("b" to 2)
        assertEquals(mapOf("b" to 2), HauntSpots.valid(page, 0, 4, haunted, spots))
        // b moved far away from cell 2: not a neighbour any more.
        val moved = listOf("a", "c", "d", "e", "f", "g", "h", "b")
        assertTrue(HauntSpots.valid(moved, 0, 4, haunted, spots).isEmpty())
        // The grid got shorter than the spot.
        assertTrue(HauntSpots.valid(listOf("a", "b"), 0, 4, haunted, mapOf("b" to 5)).isEmpty())
        // Not on the same page: spot 4 is in the next page of a 4 cell page.
        assertTrue(HauntSpots.valid(listOf("a", "b", "c", "d"), 0, 4, haunted, mapOf("b" to 4)).isEmpty())
    }

    @Test fun `at most 3 ghosts take a spot on one page and swaps never share a cell`() {
        val all = page.toSet()
        val spots = HashMap<String, Int>()
        for (p in page) HauntSpots.choose(page, 0, 4, all, spots, p)?.let { spots[p] = it }
        val ok = HauntSpots.valid(page, 0, 4, all, spots)
        assertTrue(ok.size <= HauntSpots.MAX_PER_PAGE)
        assertEquals(HauntSpots.MAX_PER_PAGE, spots.size)
        val cells = ok.flatMap { listOf(page.indexOf(it.key), it.value) }
        assertEquals(cells.size, cells.toSet().size)
        assertNull(HauntSpots.choose(page, 0, 4, all, spots, page.first { it !in spots }))
    }

    @Test fun `the second page counts from its own first cell`() {
        val p2 = listOf("i", "j", "k", "l")
        val s = HauntSpots.choose(p2, 8, 4, setOf("j"), emptyMap(), "j")!!
        assertTrue(s in 8..11 && s != 9)
    }

    @Test fun `tile names stay on one line and long names are cut`() {
        assertTrue(TileText.MIN_SP >= 12f)
        assertEquals(1, TileText.MAX_LINES)
        assertEquals("Maps Go", TileText.clean("  Maps\n  Go "))
        val long = TileText.clean("A very long application name that would never fit under one icon on any phone screen")
        assertFalse(long.contains("\n"))
        assertTrue(long.length <= 48 && long.endsWith("\u2026"))
        assertEquals("Mail", TileText.clean("Mail"))
    }

    @Test fun `spots are not part of the layout or the page maths`() {
        val caps = Reorder.Caps(8, 16)
        assertEquals(listOf(page), Reorder.pages(page, caps))
        assertTrue(Layout.MAX_DOCK >= 4)
    }
}
