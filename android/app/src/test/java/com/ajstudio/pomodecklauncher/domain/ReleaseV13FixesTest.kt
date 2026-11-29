package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.chat.ChatMessage
import com.ajstudio.pomodecklauncher.chat.ChatStore
import com.ajstudio.pomodecklauncher.chat.ChatThread
import com.ajstudio.pomodecklauncher.chat.dropEmptyThreads
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseV13FixesTest {
    private val zone = ZoneId.of("UTC")
    private val min = 60_000L

    // m1
    @Test fun `a long session with no label says an app, never the package name`() {
        val now = 10_000 * min
        val s = listOf(Session("com.example.mystery", now - 60 * min, now - 5 * min))
        val hit = TimeWaste.longSession(s, now, { AppRole.NEUTRAL }, { it })!!
        assertTrue(hit.line, hit.line.startsWith("An app has been open"))
        assertFalse(hit.line.contains("com.example"))
    }

    @Test fun `home launchers are skipped`() {
        val now = 10_000 * min
        val s = listOf(Session("com.google.android.apps.nexuslauncher", now - 60 * min, now - 5 * min))
        assertNull(TimeWaste.longSession(s, now, { AppRole.NEUTRAL }, { it }))
        assertTrue(TimeWaste.evaluate(s, now, zone, { AppRole.NEUTRAL }, { it }).isEmpty())
    }

    @Test fun `a real label is kept`() {
        val now = 10_000 * min
        val s = listOf(Session("com.example.video", now - 60 * min, now - 5 * min))
        val hit = TimeWaste.longSession(s, now, { AppRole.NEUTRAL }, { "Videos" })!!
        assertTrue(hit.line.startsWith("Videos has been open"))
    }

    // m3
    @Test fun `clearing one haunt spot leaves the others`() {
        val spots = InMemoryHauntSpots()
        spots.setSpot("a", 1); spots.setSpot("b", 7)
        spots.clearSpot("a")
        assertEquals(mapOf("b" to 7), spots.spots())
        // And with one app no longer haunted, the other still keeps its ghost spot.
        val page = listOf("w", "a", "x", "y", "z", "q", "b", "r")
        val kept = HauntSpots.valid(page, 0, 4, setOf("b"), spots.spots())
        assertNotNull(kept["b"])
    }

    // m4
    private class FakeChats : ChatStore {
        val t = LinkedHashMap<Long, String>()
        val m = HashMap<Long, MutableList<String>>()
        override fun threads() = t.map { ChatThread(it.key, it.value, 0) }
        override fun createThread(title: String, now: Long): Long { val id = (t.keys.maxOrNull() ?: 0) + 1; t[id] = title; return id }
        override fun renameThread(id: Long, title: String) { t[id] = title }
        override fun deleteThread(id: Long) { t.remove(id); m.remove(id) }
        override fun deleteAllThreads() { t.clear(); m.clear() }
        override fun messages(threadId: Long) = (m[threadId] ?: emptyList<String>()).mapIndexed { i, s -> ChatMessage(i.toLong(), threadId, "user", s, null, 0) }
        override fun addMessage(threadId: Long, role: String, text: String, cardJson: String?, now: Long): Long { m.getOrPut(threadId) { mutableListOf() }.add(text); return 1 }
        override fun updateMessage(id: Long, text: String, cardJson: String?) {}
    }

    @Test fun `an empty New chat is dropped, a used one or a renamed one stays`() {
        val s = FakeChats()
        val empty = s.createThread(ChatStore.NEW_CHAT, 0)
        val used = s.createThread(ChatStore.NEW_CHAT, 0); s.addMessage(used, "user", "hi", null, 0)
        val named = s.createThread("Maps", 0)
        assertEquals(1, s.dropEmptyThreads())
        assertEquals(setOf(used, named), s.t.keys)
        assertFalse(empty in s.t.keys)
    }

    @Test fun `the thread being opened is kept even when empty`() {
        val s = FakeChats()
        val a = s.createThread(ChatStore.NEW_CHAT, 0)
        assertEquals(0, s.dropEmptyThreads(keep = a))
        assertTrue(a in s.t.keys)
    }
}
