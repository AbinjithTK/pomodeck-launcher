package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechQueueTest {
    @Test fun `higher priority wins the bubble`() {
        val q = SpeechQueue()
        q.say(Say("hi", Kind.IDLE, at = 0))
        q.say(Say("noticed", Kind.NOTICE, at = 1))
        q.say(Say("boo", Kind.REACTION, at = 2))
        assertEquals("boo", q.current(3)?.text)
        q.dismiss(Kind.REACTION)
        assertEquals("noticed", q.current(3)?.text)
    }

    @Test fun `a line runs out after its ttl and the next one shows`() {
        val q = SpeechQueue()
        q.say(Say("hi", Kind.IDLE, at = 0))
        q.say(Say("boo", Kind.REACTION, at = 0, ttlMs = 3_000))
        assertEquals("boo", q.current(2_999)?.text)
        assertEquals("hi", q.current(3_000)?.text)
    }

    @Test fun `each kind keeps only its newest line`() {
        val q = SpeechQueue()
        q.say(Say("one", Kind.REACTION, at = 0))
        q.say(Say("two", Kind.REACTION, at = 1))
        assertEquals("two", q.current(2)?.text)
        q.dismiss(Kind.REACTION)
        assertNull(q.current(2))
    }

    @Test fun `next expiry is the earliest ttl still ahead`() {
        val q = SpeechQueue()
        q.say(Say("a", Kind.IDLE, at = 0, ttlMs = 10_000))
        q.say(Say("b", Kind.REACTION, at = 0, ttlMs = 3_000))
        assertEquals(3_000L, q.nextExpiry(1_000))
        assertNull(SpeechQueue().nextExpiry(0))
    }

    @Test fun `haunt lines stay short and plain`() {
        val lines = (0..2).flatMap { listOf(HauntLines.dodge(1, it), HauntLines.dodge(2, it)) } +
            HauntLines.resting("Reels", 61_000) + HauntLines.opened("Reels") + HauntLines.gaveUp("Reels")
        lines.forEach {
            assertTrue(it, it.length <= 60)
            assertTrue(it, !it.contains('\u2014') && !it.contains("->"))
        }
        assertEquals("Reels is resting for 2 more min. Open it anyway?", HauntLines.resting("Reels", 61_000))
    }
}
