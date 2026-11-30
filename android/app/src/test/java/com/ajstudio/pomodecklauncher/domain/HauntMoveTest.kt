package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.home.Reorder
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

    @Test fun `a fleeing app lands on its own page and only two apps change places`() {
        repeat(200) { seed ->
            val f = HauntMove.flee(grid, "c", caps, 4, Random(seed))!!
            assertEquals(2, f.from); assertTrue(f.to in 0..7 && f.to != 2)
            assertEquals(grid.size, f.grid.size); assertEquals(grid.toSet(), f.grid.toSet())
            assertEquals("c", f.grid[f.to]); assertEquals(grid[f.to], f.grid[2])
            assertEquals(2, grid.indices.count { grid[it] != f.grid[it] })
        }
    }

    @Test fun `it prefers a cell two or more steps away`() {
        repeat(100) { seed ->
            val f = HauntMove.flee(grid, "a", caps, 4, Random(seed))!!
            val d = f.to % 4 + f.to / 4 // from cell 0
            assertTrue("to ${f.to}", d >= 2)
        }
    }

    @Test fun `second page uses its own cells`() {
        repeat(100) { seed ->
            val f = HauntMove.flee(grid, "k", caps, 4, Random(seed))!!
            assertTrue(f.to in 8..19)
        }
    }

    @Test fun `a short last page works and a lone app has nowhere to go`() {
        val g = (1..9).map { "p$it" } // page 0 holds 8, page 1 holds just p9
        assertNull(HauntMove.flee(g, "p9", caps, 4, Random(1)))
        assertNull(HauntMove.flee(g, "zz", caps, 4, Random(1)))
        val two = HauntMove.flee(listOf("x", "y"), "x", caps, 4, Random(1))!!
        assertEquals(listOf("y", "x"), two.grid)
    }

    @Test fun `different seeds give different cells`() {
        val cells = (0 until 60).map { HauntMove.flee(grid, "c", caps, 4, Random(it))!!.to }.toSet()
        assertTrue(cells.size >= 3)
    }

    @Test fun `stop haunting puts the app back in its first cell`() {
        var g = grid
        val origin = g.indexOf("c")
        repeat(5) { g = HauntMove.flee(g, "c", caps, 4, Random(it))!!.grid }
        assertNotEquals(origin, g.indexOf("c"))
        val back = HauntMove.restore(g, "c", origin)!!
        assertEquals(origin, back.indexOf("c"))
        assertEquals(grid.toSet(), back.toSet())
        // One flee and back is exact.
        val one = HauntMove.flee(grid, "c", caps, 4, Random(3))!!
        assertEquals(grid, HauntMove.restore(one.grid, "c", origin))
    }

    @Test fun `restore does nothing when already home, unknown or past the end goes last`() {
        assertNull(HauntMove.restore(grid, "c", 2))
        assertNull(HauntMove.restore(grid, "zz", 2))
        assertNull(HauntMove.restore(grid, "c", -1))
        assertEquals("c", HauntMove.restore(grid, "c", 99)!!.last())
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
