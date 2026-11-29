package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HauntTrackerTest {
    @Test fun `two dodges then open`() {
        val t = HauntTracker(restMs = 0)
        assertEquals(HauntTracker.Result.Dodge(1), t.tap("a", 0))
        assertEquals(HauntTracker.Result.Dodge(2), t.tap("a", 1_000))
        assertEquals(HauntTracker.Result.Open, t.tap("a", 2_000))
        // Without resting, the next tap starts a new run.
        assertEquals(HauntTracker.Result.Dodge(1), t.tap("a", 3_000))
    }

    @Test fun `waiting too long starts over and counts as giving up`() {
        val t = HauntTracker(windowMs = 8_000)
        t.tap("a", 0)
        assertEquals(listOf("a"), t.expire(9_000))
        assertEquals(HauntTracker.Result.Dodge(1), t.tap("a", 9_500))
    }

    @Test fun `apps are tracked separately`() {
        val t = HauntTracker()
        t.tap("a", 0); t.tap("a", 100)
        assertEquals(HauntTracker.Result.Dodge(1), t.tap("b", 200))
        assertEquals(HauntTracker.Result.Open, t.tap("a", 300))
    }

    @Test fun `after opening the app rests, then dodges again`() {
        val t = HauntTracker(restMs = 60_000)
        t.tap("a", 0); t.tap("a", 100); t.tap("a", 200) // opens at 200
        assertEquals(HauntTracker.Result.Resting(50_200), t.tap("a", 10_000))
        assertEquals(HauntTracker.Result.Dodge(1), t.tap("a", 61_000))
    }

    @Test fun `opening another way also rests, and wake ends it`() {
        val t = HauntTracker(restMs = 60_000)
        t.opened("a", 0)
        assertTrue(t.tap("a", 1_000) is HauntTracker.Result.Resting)
        t.wake("a")
        assertEquals(HauntTracker.Result.Dodge(1), t.tap("a", 2_000))
    }
}
