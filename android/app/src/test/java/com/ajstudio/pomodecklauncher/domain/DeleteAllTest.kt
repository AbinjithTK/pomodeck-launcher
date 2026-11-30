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
        val prefixes = listOf("launch.", "peek.", "live.", "ob.", "w.", "chat.", "tidy.", "haunt.", "notif.")
        assertEquals(prefixes, DeleteAll.META_PREFIXES)
        prefixes.forEach { u.setMeta(it + "x", "1") }
        u.setMeta("checkin.enabled", "1")
        val layout = MapLayout()
        layout.layoutPut(LayoutStore.CURRENT, "order")
        layout.layoutPut(LayoutStore.HIDDEN, "a\nb")

        DeleteAll.run(InMemoryMemoryStore(), u, InMemoryHelperStore(), InMemoryTaskStore(), layout)

        prefixes.forEach { assertNull(it, u.meta(it + "x")) }
        assertEquals("1", u.meta("checkin.enabled"))
        assertEquals("order", layout.layoutGet(LayoutStore.CURRENT))
        assertNull(layout.layoutGet(LayoutStore.HIDDEN))
    }

    @Test fun `warning names widgets connections keys and tidy history`() {
        val w = PrivacyCopy.DELETE_WARNING
        assertTrue(w.contains("widgets") && w.contains("connections") && w.contains("keys") && w.contains("tidy history"))
    }
}
