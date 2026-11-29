package com.ajstudio.pomodecklauncher.home

import com.ajstudio.pomodecklauncher.home.Reorder.Arrangement
import com.ajstudio.pomodecklauncher.home.Reorder.Caps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReorderTest {
    private val caps = Caps(first = 4, rest = 6)

    @Test fun `move puts an icon at a place and the others ease aside`() {
        assertEquals(listOf("b", "c", "a", "d"), Reorder.move(listOf("a", "b", "c", "d"), 0, 2))
        assertEquals(listOf("d", "a", "b", "c"), Reorder.move(listOf("a", "b", "c", "d"), 3, 0))
        assertEquals(listOf("a", "b"), Reorder.move(listOf("a", "b"), 0, 0))
        assertEquals(listOf("a", "b"), Reorder.move(listOf("a", "b"), 5, 0))
        assertEquals(listOf("b", "a"), Reorder.move(listOf("a", "b"), 0, 9))
    }

    @Test fun `pages are cut by capacity with a shorter first page`() {
        val p = Reorder.pages((1..12).toList(), caps)
        assertEquals(listOf(4, 6, 2), p.map { it.size })
        assertEquals(0, Reorder.pageStart(0, caps)); assertEquals(4, Reorder.pageStart(1, caps)); assertEquals(10, Reorder.pageStart(2, caps))
        assertEquals(listOf(0, 0, 1, 1, 2), listOf(0, 3, 4, 9, 10).map { Reorder.pageOf(it, caps) })
    }

    @Test fun `moving to the next page is a move in the list`() {
        val list = (1..12).toList()
        val to = Reorder.indexFor(page = 1, slot = 2, caps = caps, size = list.size)
        assertEquals(6, to)
        val moved = Reorder.move(list, 0, to)
        assertEquals(1, Reorder.pageOf(moved.indexOf(1), caps))
        assertEquals(listOf(2, 3, 4, 5, 6, 7, 1), moved.take(7))
    }

    @Test fun `a drop never leaves a gap past the last icon`() {
        assertEquals(11, Reorder.indexFor(2, 5, caps, 12))
        assertEquals(12, Reorder.indexFor(2, 5, caps, 12, dragging = false))
        assertEquals(0, Reorder.indexFor(0, 0, caps, 0))
    }

    @Test fun `slot lookup follows rows and columns and ignores the clock`() {
        assertEquals(0, Reorder.slotAt(10f, 160f, 4, 100f, 100f, 150f, 3))
        assertEquals(5, Reorder.slotAt(150f, 270f, 4, 100f, 100f, 150f, 3))
        assertNull(Reorder.slotAt(150f, 100f, 4, 100f, 100f, 150f, 3))
        assertNull(Reorder.slotAt(450f, 200f, 4, 100f, 100f, 150f, 3))
        assertNull(Reorder.slotAt(50f, 460f, 4, 100f, 100f, 150f, 3))
    }

    @Test fun `side edges turn the page`() {
        assertEquals(-1, Reorder.edge(10f, 400f, 44f))
        assertEquals(1, Reorder.edge(390f, 400f, 44f))
        assertEquals(0, Reorder.edge(200f, 400f, 44f))
    }

    @Test fun `dropping on a full dock slot swaps, on an empty slot adds`() {
        val a = Arrangement(listOf("g1", "g2", "g3"), listOf("d1", "d2"))
        val swap = Reorder.gridToDock(a, 1, 0)
        assertEquals(listOf("g1", "d1", "g3"), swap.grid); assertEquals(listOf("g2", "d2"), swap.dock)
        val add = Reorder.gridToDock(a, 2, 4)
        assertEquals(listOf("g1", "g2"), add.grid); assertEquals(listOf("d1", "d2", "g3"), add.dock)
    }

    @Test fun `the dock holds at most five`() {
        val full = Arrangement(listOf("g"), listOf("a", "b", "c", "d", "e"))
        assertEquals(full, Reorder.gridToDock(full, 0, 5))
        assertEquals(listOf("g", "b", "c", "d", "e"), Reorder.gridToDock(full, 0, 0).dock)
    }

    @Test fun `a dock icon dragged out takes a grid place and leaves the dock`() {
        val a = Arrangement(listOf("g1", "g2"), listOf("d1", "d2"))
        val out = Reorder.dockToGrid(a, 0, 1)
        assertEquals(listOf("g1", "d1", "g2"), out.grid); assertEquals(listOf("d2"), out.dock)
        assertEquals(listOf("d2", "d1"), Reorder.inDock(a, 0, 1).dock)
    }

    @Test fun `a haunted app slips to another place on its own page`() {
        repeat(50) { seed ->
            val r = kotlin.random.Random(seed)
            val to = Reorder.randomSlot(1, 12, caps, r)!!
            assert(to in 0..3 && to != 1)
            val later = Reorder.randomSlot(6, 12, caps, r)!!
            assert(later in 4..9 && later != 6)
        }
        assertNull(Reorder.randomSlot(10, 11, caps, kotlin.random.Random(1)))
        assertNull(Reorder.randomSlot(5, 3, caps, kotlin.random.Random(1)))
    }

    @Test fun `usage line and red outline`() {
        assertEquals(0.5f, UsageMeter.share(30 * 60_000L), 0.001f)
        assertEquals(1f, UsageMeter.share(5 * UsageMeter.HOUR_MS), 0.001f)
        assert(UsageMeter.heavy(50 * 60_000L, com.ajstudio.pomodecklauncher.domain.AppRole.DISTRACTION))
        assert(!UsageMeter.heavy(50 * 60_000L, com.ajstudio.pomodecklauncher.domain.AppRole.NEUTRAL))
        assert(!UsageMeter.heavy(3 * UsageMeter.HOUR_MS, com.ajstudio.pomodecklauncher.domain.AppRole.FOCUS))
    }

    @Test fun `an ask places an app the way a drag would`() {
        val a = Arrangement((1..12).map { "g$it" }, listOf("d1"))
        val id = { s: String -> s }
        assertEquals(listOf("d1", "g3"), Reorder.place(a, "g3", Reorder.Spot.Dock, caps, id)!!.dock)
        assertEquals("g9", Reorder.place(a, "g9", Reorder.Spot.First, caps, id)!!.grid[0])
        assertEquals(4, Reorder.place(a, "g1", Reorder.Spot.Page(2), caps, id)!!.grid.indexOf("g1"))
        assertEquals(11, Reorder.place(a, "g1", Reorder.Spot.Page(20), caps, id)!!.grid.indexOf("g1"))
        val beside = Reorder.place(a, "g1", Reorder.Spot.Beside("G5"), caps, id)!!.grid
        assertEquals(beside.indexOf("g5") + 1, beside.indexOf("g1"))
        val out = Reorder.place(a, "d1", Reorder.Spot.First, caps, id)!!
        assertEquals("d1", out.grid[0]); assertEquals(emptyList<String>(), out.dock)
        assertNull(Reorder.place(Arrangement(listOf("x"), (1..5).map { "d$it" }), "x", Reorder.Spot.Dock, caps, id))
        assertNull(Reorder.place(a, "nope", Reorder.Spot.First, caps, id))
        assertNull(Reorder.place(a, "g1", Reorder.Spot.Beside("missing"), caps, id))
    }
}