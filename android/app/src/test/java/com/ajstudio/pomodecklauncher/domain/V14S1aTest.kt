package com.ajstudio.pomodecklauncher.domain

import androidx.compose.ui.unit.dp
import com.ajstudio.pomodecklauncher.ui.HauntCopy
import com.ajstudio.pomodecklauncher.ui.Tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V14S1aTest {
    @Test fun `clearMeta removes only keys with the prefix`() {
        val s = InMemoryStore()
        s.setMeta("peek.last", "1"); s.setMeta("peek.cards", "2"); s.setMeta("checkin.enabled", "1"); s.setMeta("peeky", "x")
        s.clearMeta("peek.")
        assertNull(s.meta("peek.last")); assertNull(s.meta("peek.cards"))
        assertEquals("1", s.meta("checkin.enabled")); assertEquals("x", s.meta("peeky"))
    }

    @Test fun `delete all clears peek keys and keeps checkin enabled`() {
        val u = InMemoryStore(); u.setMeta("peek.dismissed", "1"); u.setMeta("checkin.enabled", "1")
        DeleteAll.run(InMemoryMemoryStore(), u, InMemoryHelperStore(), InMemoryTaskStore())
        assertNull(u.meta("peek.dismissed")); assertEquals("1", u.meta("checkin.enabled"))
    }

    /** m3: Stop haunting one app leaves the other haunted app, its saved spot and its drawing alone. */
    @Test fun `stopping one haunt keeps the other`() {
        val u = InMemoryStore(); val spots = InMemoryHauntSpots()
        u.setHaunted("b", true); u.setHaunted("f", true); spots.setSpot("b", 2); spots.setSpot("f", 6)
        HauntStop.one("b", u, spots)
        assertEquals(setOf("f"), u.haunted()); assertEquals(mapOf("f" to 6), spots.spots())
        val page = listOf("a", "b", "c", "d", "e", "f", "g", "h")
        assertEquals(mapOf("f" to 6), HauntSpots.valid(page, 0, 4, u.haunted(), spots.spots()))
    }

    @Test fun `privacy names the per chat switch and delete lists chats and limits`() {
        assertTrue(PrivacyCopy.CLOUD.contains("per chat"))
        assertTrue(PrivacyCopy.DELETE_WARNING.contains("chats") && PrivacyCopy.DELETE_WARNING.contains("limits"))
    }

    /** m6: the haunt line warns that the ghost moves after the first tap. */
    @Test fun `haunt line mentions the ghost moves`() {
        assertTrue(HauntCopy.on("Maps").contains("moves"))
        assertFalse(HauntCopy.on("Maps").contains("\u2014"))
    }

    @Test fun `tokens match the research sheet`() {
        assertEquals(listOf(4.dp, 8.dp, 12.dp, 16.dp, 24.dp, 32.dp), Tokens.Space.all)
        assertEquals(listOf(8.dp, 12.dp, 16.dp, 28.dp), listOf(Tokens.Radius.S, Tokens.Radius.M, Tokens.Radius.L, Tokens.Radius.XL))
        assertEquals(listOf(22, 16, 14, 14, 12, 11), Tokens.Type.all.map { it.sp })
        assertEquals(48.dp, Tokens.MinTouch); assertEquals(8.dp, Tokens.TouchGap)
        assertEquals(360.dp, Tokens.PanelMaxWidth); assertEquals(0.88f, Tokens.PanelWidthFraction); assertEquals(3, Tokens.MaxCards)
        assertEquals(listOf(300, 200, 200, 250, 150, 100, 250, 150),
            listOf(Tokens.Motion.PANEL_IN, Tokens.Motion.PANEL_OUT, Tokens.Motion.SCRIM, Tokens.Motion.CARD_IN,
                Tokens.Motion.CARD_OUT, Tokens.Motion.PRESS, Tokens.Motion.BUBBLE_IN, Tokens.Motion.PAUSE_IN))
        assertEquals(50, Tokens.Motion.CARD_STAGGER)
        assertEquals(listOf(0.05f, 0.7f, 0.1f, 1f), Tokens.Ease.EMPHASIZED_DECELERATE.toList())
        assertEquals(listOf(0.3f, 0f, 0.8f, 0.15f), Tokens.Ease.EMPHASIZED_ACCELERATE.toList())
        assertEquals(listOf(0.2f, 0f, 0f, 1f), Tokens.Ease.STANDARD.toList())
    }
}
