package com.ajstudio.pomodecklauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class MapStorage : LayoutStorage {
    val m = HashMap<String, String>()
    override fun layoutGet(k: String) = m[k]
    override fun layoutPut(k: String, v: String) { m[k] = v }
    override fun layoutRemove(k: String) { m.remove(k) }
}

class LayoutStoreTest {
    private val all = listOf("a", "b", "c", "d", "e", "f")
    private var clock = 1_000L
    private fun store(m: MapStorage = MapStorage()) = LayoutStore<String>(m, { it }, { clock })

    @Test fun `with nothing saved the grid is the sorted list and the default dock`() {
        val r = store().resolve(all, listOf("a", "b"))
        assertEquals(listOf("c", "d", "e", "f"), r.grid); assertEquals(listOf("a", "b"), r.dock)
        assertEquals(Essential.default(), r.essentials)
    }

    @Test fun `a saved arrangement survives a restart`() {
        val m = MapStorage()
        val s = store(m)
        val before = s.resolve(all, listOf("a"))
        val next = Resolved(listOf("f", "e", "d", "c", "b"), listOf("a"), Essential.shift(Essential.default(), "deck", -2))
        s.commit(before, next)
        val again = store(m).resolve(all, listOf("zzz"))
        assertEquals(next, again)
    }

    @Test fun `new apps go to the end and removed apps drop out without a write`() {
        val m = MapStorage()
        val s = store(m)
        s.commit(s.resolve(all, listOf("a")), Resolved(listOf("c", "b", "d"), listOf("a"), Essential.default()))
        val saved = m.m.toMap()
        val r = s.resolve(listOf("a", "b", "c", "e", "g", "h"), listOf("a"))
        assertEquals(listOf("c", "b", "e", "g", "h"), r.grid)
        assertEquals(saved, m.m.toMap())
        // d comes back after an update: it has its old place again
        assertEquals(listOf("c", "b", "d", "e", "f"), s.resolve(all, listOf("a")).grid)
    }

    @Test fun `an uninstalled dock app leaves the dock and an app never shows twice`() {
        val m = MapStorage()
        val s = store(m)
        s.commit(s.resolve(all, listOf("a")), Resolved(listOf("c", "d"), listOf("a", "b"), Essential.default()))
        val r = s.resolve(listOf("b", "c", "d"), listOf("zz"))
        assertEquals(listOf("b"), r.dock); assertEquals(listOf("c", "d"), r.grid)
    }

    @Test fun `the dock is capped at five`() {
        val m = MapStorage()
        m.layoutPut(LayoutStore.CURRENT, Layout(emptyList(), listOf("a", "b", "c", "d", "e", "f"), Essential.default()).encode())
        assertEquals(5, store(m).resolve(all, emptyList()).dock.size)
    }

    @Test fun `undo brings back the last arrangement once`() {
        val m = MapStorage()
        val s = store(m)
        val first = s.resolve(all, listOf("a"))
        val second = Resolved(listOf("f", "e", "d", "c", "b"), listOf("a"), Essential.default())
        s.commit(first, second)
        assertTrue(s.undoAvailable())
        assertTrue(s.undo())
        assertEquals(first, s.resolve(all, listOf("a")))
        assertFalse(s.undoAvailable()); assertFalse(s.undo())
    }

    @Test fun `undo is kept for 24 hours and survives a restart`() {
        val m = MapStorage()
        val s = store(m)
        s.commit(s.resolve(all, listOf("a")), Resolved(listOf("b"), listOf("a"), Essential.default()))
        clock += LayoutStore.UNDO_MS
        assertTrue(store(m).undoAvailable())
        clock += 1
        assertFalse(store(m).undoAvailable())
        assertFalse(store(m).undo())
        assertEquals(listOf("b", "c", "d", "e", "f"), store(m).resolve(all, listOf("a")).grid)
    }

    @Test fun `a clock set back counts as expired, not as fresh`() {
        assertFalse(LayoutStore.isFresh(at = 5_000, now = 1_000))
        assertTrue(LayoutStore.isFresh(at = 1_000, now = 1_000))
    }

    @Test fun `search and deck can never be hidden`() {
        val hidden = Essential.toggle(Essential.default(), "ask")
        assertFalse(hidden.first { it.id == "ask" }.shown)
        assertEquals(hidden, Essential.toggle(hidden, "search").let { Essential.toggle(it, "deck") })
        assertTrue(Essential.normalize(listOf(Essential("search", false), Essential("deck", false))).all { it.shown })
    }

    @Test fun `essentials keep their order, drop unknown ids and gain missing ones`() {
        val moved = Essential.shift(Essential.default(), "deck", -2)
        assertEquals(listOf("deck", "search", "ask"), moved.map { it.id })
        assertEquals(listOf("ask", "search", "deck"), Essential.normalize(listOf(Essential("ask"), Essential("nope"), Essential("ask"))).map { it.id })
        val round = Layout.decode(Layout(listOf("x/y"), null, moved.map { if (it.id == "ask") it.copy(shown = false) else it }).encode())!!
        assertEquals(listOf("deck", "search", "ask"), round.essentials.map { it.id }); assertFalse(round.essentials.last().shown)
        assertNull(round.dock)
    }

    @Test fun `bad or empty saved text is ignored`() {
        assertNull(Layout.decode(null)); assertNull(Layout.decode("")); assertNull(Layout.decode("garbage"))
        assertEquals(emptyList<String>(), Layout.decode("g\t")!!.grid)
    }

    @Test fun `the app never reorders on its own`() {
        val s = store()
        val a = s.resolve(all, listOf("a"))
        assertEquals(a, s.resolve(all, listOf("a")))
        s.commit(a, Resolved(listOf("f", "c"), listOf("a"), Essential.default()))
        val x = s.resolve(all, listOf("a"))
        assertEquals(x, s.resolve(all, listOf("a")))
        assertEquals(listOf("f", "c", "b", "d", "e"), x.grid)
    }
}