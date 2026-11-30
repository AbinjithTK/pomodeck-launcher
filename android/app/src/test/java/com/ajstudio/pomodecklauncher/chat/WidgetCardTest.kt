package com.ajstudio.pomodecklauncher.chat

import com.ajstudio.pomodecklauncher.ui.WidgetCardState
import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetRec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetCardTest {
    @Test fun `a widget card stores only the id and parses`() {
        val json = Cards.widget("c123", "cloud")
        assertFalse(json.contains("spec")); assertFalse(json.contains("components\":[{\"id\":\"c0\",\"component\":\"Widget\",\"wid\":\"c123\",\"spec"))
        val s = CardJson.parse(json)!!
        assertEquals(CardJson.WIDGET, s.nodes[s.root]!!.component); assertEquals("c123", s.nodes[s.root]!!.props.getString("wid")); assertEquals("cloud", s.chip)
    }

    @Test fun `a widget card with no id is dropped`() {
        val bad = """{"root":"c0","components":[{"id":"c0","component":"Widget"}]}"""
        assertTrue(CardJson.parse(bad)!!.isEmpty)
    }

    @Test fun `the send card carries the exact words and both buttons`() {
        val s = CardJson.parse(Cards.widgetSend("change", "w1", "add a weekly total", "Send this change to Pomo?", "\"add a weekly total\"\nYour widget's layout is included. Your entries are not."))!!
        val n = s.nodes[s.root]!!
        assertEquals(CardJson.CONFIRM, n.component)
        assertEquals(Cards.WIDGET_SEND, CardJson.action(n.props.getJSONObject("confirm"))!!.name)
        assertEquals("add a weekly total", CardJson.action(n.props.getJSONObject("confirm"))!!.context["text"])
        assertEquals(Cards.KEEP_HERE, CardJson.action(n.props.getJSONObject("cancel"))!!.name)
        assertTrue(n.props.getString("detail").contains("Your entries are not."))
    }

    @Test fun `the hides card asks before entries are hidden`() {
        val s = CardJson.parse(Cards.widgetHides("w1", 2, "entries (14)"))!!
        assertTrue(s.nodes[s.root]!!.props.getString("title").contains("entries (14)"))
        assertEquals("1", CardJson.action(s.nodes[s.root]!!.props.getJSONObject("confirm"))!!.context["ack"])
    }

    private fun rec(deleted: Long = 0, err: String = "", updated: Long = 1000) =
        WidgetRec("w1", "n", "{}", 1, WidgetRec.DRAFT, "t", -1, Cells(0, 0, 2, 2), "card", err = err, deletedAt = deleted, created = 0, updated = updated)

    @Test fun `card kinds follow the row`() {
        fun k(r: WidgetRec?, now: Long) = WidgetCardState(r, null, WState(), emptyList(), now = now).kind
        assertEquals(WidgetCardState.Kind.GONE, k(null, 0))
        assertEquals(WidgetCardState.Kind.BUILDING, k(rec(), 2000))
        assertEquals(WidgetCardState.Kind.FAILED, k(rec(), 1000 + WidgetCardState.STALE_MS + 1))
        assertEquals(WidgetCardState.Kind.FAILED, k(rec(err = "INVALID"), 2000))
        assertEquals(WidgetCardState.Kind.REMOVED, k(rec(deleted = 5000), 6000))
        assertEquals(WidgetCardState.Kind.GONE, k(rec(deleted = 5000), 5000 + WidgetCardState.REMOVED_MS + 1))
    }
}
