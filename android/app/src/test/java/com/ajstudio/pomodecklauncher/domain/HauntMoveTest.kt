package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.home.Reorder
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HauntMoveTest {
    private val caps = Reorder.Caps(first = 8, rest = 12)
    private val grid = ('a'..'t').map { it.toString() } // 20 apps: page 0 = a..h, page 1 = i..t

    private fun inserted(seed: Int, item: String = "c") = HauntMove.flee(grid, item, caps, Random(seed))!!

    @Test fun `a fleeing app is inserted in a gap on its own page and the apps between shift one place`() {
        repeat(200) { seed ->
            val (p, g) = inserted(seed)
            assertEquals(2, p.from); assertTrue(p.to in 0..7 && p.to != 2)
            assertEquals(grid.toSet(), g.toSet()); assertEquals(grid.size, g.size)
            assertEquals("c", g[p.to])
            // Not a swap: the others keep their order, so removing the app from both lists leaves the same list.
            assertEquals(grid - "c", g - "c")
            // Only the apps between the old and the new place moved, each by one place.
            val lo = minOf(p.from, p.to); val hi = maxOf(p.from, p.to)
            for (i in grid.indices) if (i !in lo..hi) assertEquals(grid[i], g[i])
            assertTrue(abs(p.to - p.from) >= 2)
        }
    }

    @Test fun `it stays on its page and looks over one or two other spots first`() {
        repeat(200) { seed ->
            val p = HauntMove.plan(grid.size, 10, caps, Random(seed))!! // page 1 is 8..19
            assertTrue(p.to in 8..19 && p.to != 10)
            assertTrue(p.peeks.size in 1..2)
            assertTrue(p.peeks.all { it in 8..19 && it != 10 && it != p.to })
            assertEquals(p.peeks.toSet().size, p.peeks.size)
        }
    }

    @Test fun `the same seed picks the same place, other seeds pick other places`() {
        assertEquals(HauntMove.plan(20, 2, caps, Random(7)), HauntMove.plan(20, 2, caps, Random(7)))
        assertTrue((0 until 60).map { HauntMove.plan(20, 2, caps, Random(it))!!.to }.toSet().size >= 3)
    }

    @Test fun `a short last page works and a lone app has nowhere to go`() {
        val g = (1..9).map { "p$it" } // page 0 holds 8, page 1 holds just p9
        assertNull(HauntMove.flee(g, "p9", caps, Random(1)))
        assertNull(HauntMove.flee(g, "zz", caps, Random(1)))
        val two = HauntMove.flee(listOf("x", "y"), "x", caps, Random(1))!!
        assertEquals(listOf("y", "x"), two.second); assertTrue(two.first.peeks.isEmpty())
    }

    @Test fun `insertMove clamps, ignores a missing item and moves both ways`() {
        assertEquals(listOf("b", "c", "a"), HauntMove.insertMove(listOf("a", "b", "c"), 0, 2))
        assertEquals(listOf("c", "a", "b"), HauntMove.insertMove(listOf("a", "b", "c"), 2, 0))
        assertEquals(listOf("b", "c", "a"), HauntMove.insertMove(listOf("a", "b", "c"), 0, 99))
        assertEquals(listOf("a", "b"), HauntMove.insertMove(listOf("a", "b"), 5, 0))
        assertEquals(listOf("a", "b"), HauntMove.insertMove(listOf("a", "b"), 1, 1))
    }

    @Test fun `stop haunting restores the exact original order after many moves`() {
        var g = grid
        repeat(12) { g = HauntMove.flee(g, "c", caps, Random(it))!!.second }
        assertNotEquals(grid, g)
        assertEquals(grid, HauntMove.restoreAll(g, grid))
        assertEquals(grid, HauntMove.restoreOne(g, grid, "c", emptySet()))
    }

    @Test fun `two haunted apps do not corrupt each other and the last stop is exact`() {
        var g = grid
        repeat(6) { g = HauntMove.flee(g, "c", caps, Random(it))!!.second; g = HauntMove.flee(g, "f", caps, Random(100 + it))!!.second }
        // Stop one: the other stays where it hid, nothing is lost, the stopped app sits after its old neighbour.
        val one = HauntMove.restoreOne(g, grid, "c", setOf("f"))
        assertEquals(grid.toSet(), one.toSet()); assertEquals(grid.size, one.size)
        assertEquals(grid[grid.indexOf("c") - 1], one[one.indexOf("c") - 1])
        // Stop the last one: exact.
        assertEquals(grid, HauntMove.restoreOne(one, grid, "f", emptySet()))
    }

    @Test fun `restore copes with apps that came or went and with a missing item`() {
        val g = listOf("b", "z", "a") // z is new, c was uninstalled
        assertEquals(listOf("a", "b", "z"), HauntMove.restoreAll(g, listOf("a", "b", "c")))
        assertEquals(g, HauntMove.restoreOne(g, listOf("a", "b"), "nope", emptySet()))
        assertEquals(listOf("a", "b"), HauntMove.decodeBase(HauntMove.encodeBase(listOf("a", "b"))))
        assertNull(HauntMove.decodeBase("")); assertNull(HauntMove.decodeBase(null))
    }
    @Test fun `roams are capped at 3 a day with a gap`() {
        val h = 60 * 60 * 1000L
        val now = 100 * h
        assertTrue(HauntMove.roamDue(emptyList(), now))
        assertFalse("too soon", HauntMove.roamDue(listOf(now - h), now))
        assertTrue(HauntMove.roamDue(listOf(now - 3 * h), now))
        assertFalse("three today", HauntMove.roamDue(listOf(now - 20 * h, now - 10 * h, now - 3 * h), now))
        assertTrue("old ones expire", HauntMove.roamDue(listOf(now - 30 * h, now - 29 * h, now - 28 * h), now))
        val s = HauntMove.encode(listOf(now - 30 * h, now - 3 * h), now)
        assertEquals(listOf(now - 3 * h, now), HauntMove.decode(s))
        assertEquals(emptyList<Long>(), HauntMove.decode(null))
    }
}
