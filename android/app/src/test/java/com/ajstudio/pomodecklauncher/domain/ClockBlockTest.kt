package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockBlockTest {
    @Test fun `both on is the original block, each part off gives the space back`() {
        assertEquals(156, ClockBlock.heightDp(true, true))
        assertTrue(ClockBlock.heightDp(true, false) < 156)
        assertTrue(ClockBlock.heightDp(false, true) < ClockBlock.heightDp(true, false))
        assertEquals(0, ClockBlock.heightDp(false, false))
    }

    @Test fun `every combination stays within the original block`() {
        for (c in listOf(true, false)) for (d in listOf(true, false)) assertTrue(ClockBlock.heightDp(c, d) in 0..156)
    }

    @Test fun `both are on by default and survive an empty store`() {
        val d = LookPrefs()
        assertTrue(d.showClock && d.showDate)
        assertEquals(d, LookPrefs.from { null })
    }

    @Test fun `hidden clock and date are saved and read back`() {
        val l = LookPrefs(showClock = false, showDate = false)
        assertEquals(l, LookPrefs.from(l.toMap()::get))
        assertEquals("0", l.toMap()["look.clock"]); assertEquals("0", l.toMap()["look.date"])
        val onlyDate = LookPrefs(showClock = false)
        assertEquals(onlyDate, LookPrefs.from(onlyDate.toMap()::get))
        assertTrue("look.clock" in LookPrefs.KEYS && "look.date" in LookPrefs.KEYS)
    }

    @Test fun `an older backup without the new keys keeps both on`() {
        val old = LookPrefs().toMap() - "look.clock" - "look.date"
        val l = LookPrefs.from(old::get)
        assertTrue(l.showClock && l.showDate)
    }

    @Test fun `hiding the clock leaves the rest of the look alone and undo is one setting`() {
        val l = LookPrefs(columns = 5, side = Side.LEFT)
        val h = l.copy(showClock = false)
        assertEquals(l.columns, h.columns); assertEquals(l.side, h.side); assertFalse(h.showClock)
        assertTrue(h.copy(showClock = true).showClock)
    }
}
