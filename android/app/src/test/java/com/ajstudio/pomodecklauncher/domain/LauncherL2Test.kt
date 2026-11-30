package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.data.Essential
import com.ajstudio.pomodecklauncher.data.LayoutStorage
import com.ajstudio.pomodecklauncher.data.LayoutStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class Map2 : LayoutStorage {
    val m = HashMap<String, String>()
    override fun layoutGet(k: String) = m[k]
    override fun layoutPut(k: String, v: String) { m[k] = v }
    override fun layoutRemove(k: String) { m.remove(k) }
}

class LauncherL2Test {
    // --- 1. default-home prompt ---
    @Test fun `asks once, only when not home, and not on the first visit`() {
        assertFalse(HomePrompt.shouldAsk(isHome = false, asked = false, visits = 1))
        assertTrue(HomePrompt.shouldAsk(isHome = false, asked = false, visits = 2))
        assertFalse(HomePrompt.shouldAsk(isHome = true, asked = false, visits = 5))
        assertFalse(HomePrompt.shouldAsk(isHome = false, asked = true, visits = 5))
    }

    @Test fun `the deck row shows until PomoDeck is home`() {
        assertTrue(HomePrompt.deckRow(false)); assertFalse(HomePrompt.deckRow(true))
    }

    // --- 2. hidden set ---
    @Test fun `the hidden set is saved, read back and emptied`() {
        val m = Map2(); val s = LayoutStore<String>(m, { it })
        assertEquals(emptySet<String>(), s.hidden())
        s.setHidden(setOf("b/B", "a/A"))
        assertEquals(setOf("a/A", "b/B"), LayoutStore<String>(m, { it }).hidden())
        s.setHidden(emptySet())
        assertNull(m.m[LayoutStore.HIDDEN])
    }

    @Test fun `hiding never touches the saved arrangement or its undo`() {
        val m = Map2(); var now = 1000L; val s = LayoutStore<String>(m, { it }, { now })
        s.commit(s.resolve(listOf("a", "b", "c"), emptyList()), com.ajstudio.pomodecklauncher.data.Resolved(listOf("c", "b", "a"), emptyList(), Essential.default()))
        val before = m.m.toMap().filterKeys { it != LayoutStore.HIDDEN }
        s.setHidden(setOf("b"))
        assertEquals(before, m.m.filterKeys { it != LayoutStore.HIDDEN })
        assertTrue(s.undoAvailable())
    }

    @Test fun `an app hidden then shown again keeps its place when the grid is resolved without it`() {
        val s = LayoutStore<String>(Map2(), { it })
        s.commit(s.resolve(listOf("a", "b", "c"), emptyList()), com.ajstudio.pomodecklauncher.data.Resolved(listOf("c", "b", "a"), emptyList(), Essential.default()))
        assertEquals(listOf("c", "a"), s.resolve(listOf("a", "c"), emptyList()).grid)
        assertEquals(listOf("c", "b", "a"), s.resolve(listOf("a", "b", "c"), emptyList()).grid)
    }

    @Test fun `delete everything clears launch counts and the hidden set`() {
        val usage = InMemoryStore(); val lay = Map2()
        usage.setMeta(LaunchCounts.KEY, "a/A\t3"); usage.setMeta("look.columns", "5")
        lay.layoutPut(LayoutStore.HIDDEN, "a/A"); lay.layoutPut(LayoutStore.CURRENT, "g\ta")
        DeleteAll.run(InMemoryMemoryStore(), usage, InMemoryHelperStore(), InMemoryTaskStore(), lay)
        assertNull(usage.meta(LaunchCounts.KEY)); assertNull(lay.layoutGet(LayoutStore.HIDDEN))
        assertEquals("5", usage.meta("look.columns"))
    }

    // --- 3. work profile keys ---
    @Test fun `the person's own apps keep the old saved name`() {
        assertEquals("com.x/.Main", AppKey.of("com.x/.Main", null))
        assertNull(AppKey.work("com.x/.Main")); assertEquals("com.x/.Main", AppKey.flat("com.x/.Main"))
    }

    @Test fun `a work profile app has its own name and round trips`() {
        val k = AppKey.of("com.x/.Main", 10L)
        assertTrue(k != "com.x/.Main")
        assertEquals("com.x/.Main", AppKey.flat(k)); assertEquals(10L, AppKey.work(k))
    }

    @Test fun `an old layout still resolves next to a work copy of the same app`() {
        val s = LayoutStore<String>(Map2(), { it })
        s.commit(s.resolve(listOf("com.x/.Main"), emptyList()), com.ajstudio.pomodecklauncher.data.Resolved(listOf("com.x/.Main"), emptyList(), Essential.default()))
        val r = s.resolve(listOf("com.x/.Main", AppKey.of("com.x/.Main", 10L)), emptyList())
        assertEquals(listOf("com.x/.Main", "com.x/.Main@10"), r.grid)
    }

    // --- 4. start-up order and cache ---
    @Test fun `dock first, then page one, then the rest, each once`() {
        val o = StartupOrder.order(listOf("d1", "d2"), listOf("a", "b", "c", "d", "e"), 2)
        assertEquals(listOf("d1", "d2", "a", "b", "c", "d", "e"), o)
        assertEquals(listOf("d1", "a"), StartupOrder.order(listOf("d1"), listOf("d1", "a"), 1))
    }

    @Test fun `the saved list round trips and skips damaged lines`() {
        val items = listOf("Maps" to "com.m/.A", "Odd name" to "com.o/.B@10")
        assertEquals(items, StartupOrder.decodeCache(StartupOrder.encodeCache(items)))
        assertEquals(listOf("A" to "k"), StartupOrder.decodeCache("junk\nA\tk\n\t\nB\t"))
        assertTrue(StartupOrder.decodeCache(null).isEmpty())
    }

    // --- 5. launch counts ---
    @Test fun `counts add up and round trip`() {
        var m = emptyMap<String, Int>()
        m = LaunchCounts.bump(m, "a"); m = LaunchCounts.bump(m, "a"); m = LaunchCounts.bump(m, "b")
        assertEquals(mapOf("a" to 2, "b" to 1), LaunchCounts.decode(LaunchCounts.encode(m)))
        assertTrue(LaunchCounts.decode("bad\nx\t0\ny\tz").isEmpty())
    }

    @Test fun `counts stay under the cap and keep the app just opened`() {
        var m = emptyMap<String, Int>()
        for (i in 0 until LaunchCounts.MAX_APPS + 20) m = LaunchCounts.bump(m, "app$i")
        assertEquals(LaunchCounts.MAX_APPS, m.size)
        assertTrue("app${LaunchCounts.MAX_APPS + 19}" in m)
    }

    @Test fun `search puts the app you open more first within the same match`() {
        val items = listOf("Maps", "Mail", "Market")
        val uses = mapOf("Market" to 5, "Mail" to 1)
        assertEquals(listOf("Market", "Mail", "Maps"), Finder.search(items, "ma", { uses[it] ?: 0 }) { it })
        // A better match still wins over a higher count: "ma" starts "Mail" but only sits inside "Camera".
        assertEquals(listOf("Mail", "Camera"), Finder.search(listOf("Camera", "Mail"), "ma", { if (it == "Camera") 99 else 0 }) { it })
        // Without counts the order is the old one.
        assertEquals(listOf("Mail", "Maps", "Market"), Finder.search(items, "ma") { it })
    }
}

class LayoutBackupTest {
    private val look = LookPrefs(columns = 5).toMap()
    private val b = LayoutBackup(
        favs = true, grid = listOf("a/A", "b/B"), dock = listOf("c/C"), essentials = Essential.default(), hidden = listOf("h/H"), look = look,
        widgets = listOf(BackupWidget("w1", "Notes", """{"v":1,"name":"Notes","connectors":[],"calls":[]}""", 1, 0, 0, 2, 2, "plain")),
    )

    @Test fun `a backup round trips`() {
        val r = LayoutBackup.parse(b.toJson()) as LayoutBackup.Parsed.Ok
        assertEquals(b, r.backup)
    }

    @Test fun `the file holds only layout names, no usage, chat, connection or key fields`() {
        val keys = org.json.JSONObject(b.toJson()).keys().asSequence().toSet()
        assertEquals(setOf("kind", "v", "favs", "grid", "dock", "hidden", "essentials", "look", "widgets"), keys)
    }

    @Test fun `a widget that needs a connection is not safe to export`() {
        assertTrue(LayoutBackup.widgetSafe("""{"connectors":[],"calls":[]}"""))
        assertFalse(LayoutBackup.widgetSafe("""{"connectors":[{"id":"x","ref":"y"}]}"""))
        assertFalse(LayoutBackup.widgetSafe("""{"calls":[{"id":"x"}]}"""))
        assertFalse(LayoutBackup.widgetSafe("not json"))
    }

    @Test fun `bad files are refused with a plain line`() {
        for (t in listOf("", "{", "[]", """{"kind":"other","v":1}""", """{"kind":"pomodeck-layout","v":2}""",
            """{"kind":"pomodeck-layout","v":1,"grid":[1],"dock":[]}""", """{"kind":"pomodeck-layout","v":1}""", """{"kind":"pomodeck-layout","v":1,"grid":[],"dock":[],"essentials":[{"id":"search","shown":"yes"}]}""", """{"kind":"pomodeck-layout","v":1,"grid":[""]}""",
            """{"kind":"pomodeck-layout","v":1,"essentials":[{"id":"x"}]}""",
            """{"kind":"pomodeck-layout","v":1,"widgets":[{"id":"../x","name":"n","spec":"{}","page":0,"x":0,"y":0,"w":1,"h":1}]}""",
            """{"kind":"pomodeck-layout","v":1,"widgets":[{"id":"w","name":"n","spec":"{\"calls\":[{\"id\":\"a\"}]}","page":0,"x":0,"y":0,"w":1,"h":1}]}""")) {
            assertTrue("should refuse: $t", LayoutBackup.parse(t) is LayoutBackup.Parsed.Bad)
        }
    }

    @Test fun `too big a file is refused`() {
        assertTrue(LayoutBackup.parse(" ".repeat(LayoutBackup.MAX_BYTES + 1)) is LayoutBackup.Parsed.Bad)
    }

    @Test fun `unknown look values and buttons fall back to safe ones`() {
        val r = LayoutBackup.parse("""{"kind":"pomodeck-layout","v":1,"grid":[],"dock":[],"look":{"look.columns":"99","look.side":"NOPE","evil":"x"},"essentials":[{"id":"zzz","shown":false}]}""") as LayoutBackup.Parsed.Ok
        assertEquals(LookPrefs().toMap(), r.backup.look)
        assertEquals(Essential.default(), r.backup.essentials)
    }
}
