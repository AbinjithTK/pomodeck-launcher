package com.ajstudio.pomodecklauncher.chat

import com.ajstudio.pomodecklauncher.domain.PrivacyCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseV14FixesTest {
    @Test fun `drag over a quarter of the width toward the edge closes`() {
        assertTrue(PeekSwipe.closes(dx = 100f, velocityX = 0f, panelWidth = 400f, rightSide = true))
        assertFalse(PeekSwipe.closes(dx = 99f, velocityX = 0f, panelWidth = 400f, rightSide = true))
        assertTrue(PeekSwipe.closes(dx = -100f, velocityX = 0f, panelWidth = 400f, rightSide = false))
    }

    @Test fun `a fling toward the edge closes and a fling away does not`() {
        assertTrue(PeekSwipe.closes(10f, 1500f, 400f, rightSide = true))
        assertFalse(PeekSwipe.closes(10f, -1500f, 400f, rightSide = true))
        assertTrue(PeekSwipe.closes(-10f, -1500f, 400f, rightSide = false))
    }

    @Test fun `the panel follows the newest pomo line after the asked one`() {
        val msgs = listOf(1L to "user", 2L to "pomo", 3L to "pomo")
        assertEquals(3L, PeekFollow.newest(msgs, 2L))
        assertEquals(2L, PeekFollow.newest(listOf(1L to "user", 2L to "pomo"), 2L))
        assertNull(PeekFollow.newest(listOf(1L to "user"), 2L))
    }

    @Test fun `a line the card already draws is not shown twice`() {
        val note = CardJson.parse(Cards.note("Okay, I left it as it was.", "on phone"))
        assertFalse(PeekAnswer("Okay, I left it as it was.", note, 1L).showText)
        assertTrue(PeekAnswer("Something else", note, 1L).showText)
        assertTrue(PeekAnswer("Hello", null, null).showText)
        val confirm = CardJson.parse(Cards.confirm("Set goal", "finish", "Set", "set_goal", "{}", "on phone"))
        assertFalse(PeekAnswer("Set goal", confirm, null).showText)
    }

    @Test fun `a round started from the panel shows as running for 25 minutes`() {
        val meta = { k: String -> if (k == PeekSettings.ROUND) "1000" else null }
        assertTrue(PeekSettings.roundRunning(meta, 1000L + 60_000L))
        assertFalse(PeekSettings.roundRunning(meta, 1000L + PeekSettings.ROUND_MS))
        assertFalse(PeekSettings.roundRunning({ null }, 5L))
        val c = PeekCards.pick("Finish report", null, 10, emptySet(), roundRunning = true)
        assertNull(c.first().primary)
        assertTrue(c.first().body.contains("running"))
        assertEquals("a quiet round is running", PeekCards.headerFacts(c, 10)["cards"])
    }

    @Test fun `header matches the cards left after Not now`() {
        val all = PeekCards.pick("Finish report", null, 10, emptySet())
        assertEquals("a goal is ready to start", PeekCards.headerFacts(all, 10)["cards"])
        val left = all.filter { it.kind != PeekKind.FOCUS }
        assertEquals("nothing is waiting", PeekCards.headerFacts(left, 10)["cards"])
    }

    @Test fun `delete everything text names the side panel settings`() {
        assertTrue(PrivacyCopy.DELETE_WARNING.contains("side panel settings"))
    }
}
