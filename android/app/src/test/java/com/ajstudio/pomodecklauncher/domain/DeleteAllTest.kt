package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.data.LayoutStorage
import com.ajstudio.pomodecklauncher.data.LayoutStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteAllTest {
    private class MapLayout : LayoutStorage {
        val m = HashMap<String, String>()
        override fun layoutGet(k: String) = m[k]
        override fun layoutPut(k: String, v: String) { m[k] = v }
        override fun layoutRemove(k: String) { m.remove(k) }
    }

    @Test fun `every meta prefix is wiped, other keys and app order stay`() {
        val u = InMemoryStore()
        val prefixes = listOf("launch.", "peek.", "live.", "ob.", "w.", "chat.", "tidy.", "haunt.", "notif.", "pomo.", "voice.")
        assertEquals(prefixes, DeleteAll.META_PREFIXES)
        prefixes.forEach { u.setMeta(it + "x", "1") }
        // Quick menu keys: Quiet and the Focus round.
        listOf(Quiet.META_KEY, "pomo.focus_until", "pomo.focus_task").forEach { u.setMeta(it, "1") }
        u.setMeta("checkin.enabled", "1")
        val layout = MapLayout()
        layout.layoutPut(LayoutStore.CURRENT, "order")
        layout.layoutPut(LayoutStore.HIDDEN, "a\nb")

        DeleteAll.run(InMemoryMemoryStore(), u, InMemoryHelperStore(), InMemoryTaskStore(), layout)

        prefixes.forEach { assertNull(it, u.meta(it + "x")) }
        listOf(Quiet.META_KEY, "pomo.focus_until", "pomo.focus_task").forEach { assertNull(it, u.meta(it)) }
        assertEquals("1", u.meta("checkin.enabled"))
        assertEquals("order", layout.layoutGet(LayoutStore.CURRENT))
        assertNull(layout.layoutGet(LayoutStore.HIDDEN))
    }

    @Test fun `v9 widget chat meta keys are wiped and the widget tables list covers the v9 tables`() {
        val u = InMemoryStore()
        val keys = listOf("chat.wcloud.7", "w.changes.2026-11-30", "w.docs.2026-11-30", "w.bg.w_ab12cd")
        keys.forEach { u.setMeta(it, "1") }
        DeleteAll.run(InMemoryMemoryStore(), u, InMemoryHelperStore(), InMemoryTaskStore(), MapLayout())
        keys.forEach { assertNull(it, u.meta(it)) }
        // v9 adds columns and an index only, so the table list that wipe() clears is unchanged and still has both tables
        assertTrue("widget" in Schema.WIDGET_TABLES && "widget_old" in Schema.WIDGET_TABLES)
        assertTrue(Schema.upgrade(8, 9).none { it.startsWith("CREATE TABLE") })
    }

    @Test fun `pomo and voice meta keys are wiped`() {
        val u = InMemoryStore()
        val keys = listOf("pomo.quiet_until", "pomo.voice_seen", "pomo.menu_tip", VoiceSwitch.KEY_SPEAK)
        keys.forEach { u.setMeta(it, "1") }
        DeleteAll.run(InMemoryMemoryStore(), u, InMemoryHelperStore(), InMemoryTaskStore(), MapLayout())
        keys.forEach { assertNull(it, u.meta(it)) }
    }

    @Test fun `warning names widgets connections keys and tidy history`() {
        val w = PrivacyCopy.DELETE_WARNING
        assertTrue(w.contains("widgets") && w.contains("connections") && w.contains("keys") && w.contains("tidy history"))
    }
}
