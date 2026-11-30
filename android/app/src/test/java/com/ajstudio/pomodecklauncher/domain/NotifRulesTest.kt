package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotifRulesTest {
    private val H = 60 * 60 * 1000L
    private val now = 1_000_000_000_000L
    private fun item(id: Long, pkg: String, at: Long, title: String = "T$id", text: String = "x") = NotifItem(id, pkg, title, text, at)
    private val label = { p: String -> p.substringAfterLast('.').replaceFirstChar { it.uppercase() } }

    @Test fun `rows older than 48 hours are dropped, the edge is kept`() {
        val rows = listOf(item(1, "a.one", now - 48 * H), item(2, "a.one", now - 48 * H - 1), item(3, "a.one", now))
        assertEquals(listOf(3L, 1L), NotifRules.keep(rows, now).map { it.id })
    }

    @Test fun `at most 500 rows are kept and the newest win`() {
        val rows = (1L..650L).map { item(it, "a.one", now - 1_000_000 + it) }
        val kept = NotifRules.keep(rows, now)
        assertEquals(500, kept.size)
        assertEquals(650L, kept.first().id)
        assertEquals(151L, kept.last().id)
    }

    @Test fun `the in memory store applies both caps on every save`() {
        val s = InMemoryNotifStore()
        for (i in 1..520) s.add(item(0, "a.one", now - 10_000 + i, "t$i"), now)
        assertEquals(500, s.size)
        s.add(item(0, "a.one", now - 49 * H), now)
        assertEquals(500, s.recent(now).size)
        assertEquals(0, s.recent(now + 49 * H).size)
        s.clear()
        assertEquals(0, s.size)
    }

    @Test fun `nothing is saved while no app is chosen`() {
        assertFalse(NotifRules.accept(emptySet(), "a.one", "me", "Title", "Text"))
        assertEquals(emptySet<String>(), NotifRules.decodeApps(null))
        assertEquals(emptySet<String>(), NotifRules.decodeApps(""))
    }

    @Test fun `only a chosen app with something to read is saved, never this app`() {
        val sel = setOf("a.one")
        assertTrue(NotifRules.accept(sel, "a.one", "me", "Title", ""))
        assertTrue(NotifRules.accept(sel, "a.one", "me", "", "Text"))
        assertFalse(NotifRules.accept(sel, "a.one", "me", " ", ""))
        assertFalse(NotifRules.accept(sel, "a.two", "me", "Title", "Text"))
        assertFalse(NotifRules.accept(setOf("me"), "me", "me", "Title", "Text"))
        val s = setOf("b.two", "a.one")
        assertEquals(s, NotifRules.decodeApps(NotifRules.encodeApps(s)))
    }

    @Test fun `a repeat within a minute is one notification`() {
        val existing = listOf(item(1, "a.one", now - 30_000, "Sam", "hi"))
        assertTrue(NotifRules.isDuplicate(existing, "a.one", "Sam", "hi", now))
        assertFalse(NotifRules.isDuplicate(existing, "a.one", "Sam", "hi again", now))
        assertFalse(NotifRules.isDuplicate(existing, "a.one", "Sam", "hi", now + 60_000))
    }

    @Test fun `text is clipped to one tidy line`() {
        assertEquals("a b c", NotifRules.clip("  a\n b \t c ", 80))
        assertEquals(80, NotifRules.clip("x".repeat(500), NotifRules.TITLE_MAX).length)
        assertEquals("", NotifRules.clip(null, 10))
    }

    @Test fun `the enabled listener list is read by package`() {
        assertTrue(NotifRules.listenerEnabled("a.b/a.b.Svc:me.app/me.app.data.DigestListener", "me.app"))
        assertFalse(NotifRules.listenerEnabled("a.b/a.b.Svc", "me.app"))
        assertFalse(NotifRules.listenerEnabled(null, "me.app"))
    }

    @Test fun `busiest apps are suggested and chosen ones are not`() {
        var s: String? = null
        repeat(5) { s = NotifSeen.bump(s, "a.chat") }
        repeat(3) { s = NotifSeen.bump(s, "a.mail") }
        s = NotifSeen.bump(s, "a.shop")
        assertEquals(listOf("a.chat", "a.mail", "a.shop"), NotifSeen.suggest(s, emptySet()))
        assertEquals(listOf("a.mail", "a.shop"), NotifSeen.suggest(s, setOf("a.chat")))
        assertEquals(1, NotifSeen.suggest(s, emptySet(), 1).size)
    }

    @Test fun `the count list is capped and holds only names and numbers`() {
        var s: String? = null
        for (i in 1..100) repeat(i % 3 + 1) { s = NotifSeen.bump(s, "a.app$i") }
        assertTrue(NotifSeen.decode(s).size <= NotifRules.SEEN_MAX)
        assertTrue(s!!.all { it.isLetterOrDigit() || it == '.' || it == '=' || it == ',' })
    }

    @Test fun `groups count per app, newest first, leaving out unchosen and expired`() {
        val rows = listOf(
            item(1, "a.chat", now - 5_000, "Sam"), item(2, "a.chat", now - 1_000, "Sam", "where are you"),
            item(3, "a.mail", now - 2_000, "Bill"), item(4, "a.other", now, "Ad"), item(5, "a.chat", now - 49 * H, "Old"),
        )
        val g = NotifDigest.groups(rows, setOf("a.chat", "a.mail"), now)
        assertEquals(listOf("a.chat", "a.mail"), g.map { it.pkg })
        assertEquals(2, g[0].count)
        assertEquals(2L, g[0].latest.id)
        assertEquals(3, NotifDigest.total(g))
        assertEquals("3 new from 2 apps", NotifDigest.headline(g))
        assertEquals("2 new. Latest: Sam", NotifDigest.rowText(g[0]))
    }

    @Test fun `nothing chosen means no groups, and the title falls back to the text`() {
        val none = NotifDigest.groups(listOf(item(1, "a.chat", now)), emptySet(), now)
        assertTrue(none.isEmpty())
        assertEquals(NotifCopy.NOTHING, NotifDigest.headline(none))
        val g = NotifDigest.groups(listOf(item(1, "a.chat", now, "", "Your code is ready")), setOf("a.chat"), now).single()
        assertEquals("Your code is ready", NotifDigest.latestLine(g))
    }

    @Test fun `the bubble names apps and counts, with the sentence first when there is one`() {
        val g = NotifDigest.groups(listOf(item(1, "a.chat", now), item(2, "a.mail", now - 1)), setOf("a.chat", "a.mail"), now)
        assertEquals("Chat: 1. Mail: 1.", NotifDigest.bubbleText(g, label, null))
        assertEquals("Nothing urgent. Chat: 1. Mail: 1.", NotifDigest.bubbleText(g, label, "Nothing urgent."))
        assertEquals(NotifCopy.NOTHING, NotifDigest.bubbleText(emptyList(), label, "x"))
    }

    @Test fun `asking for the digest is spotted and other questions are not`() {
        assertTrue(NotifCopy.asksForDigest("What did I miss?"))
        assertTrue(NotifCopy.asksForDigest("any notifications"))
        assertFalse(NotifCopy.asksForDigest("set a timer for ten minutes"))
    }

    @Test fun `delete everything covers the digest settings`() {
        assertTrue(DeleteAll.META_PREFIXES.any { NotifRules.KEY_ON.startsWith(it) && NotifRules.KEY_APPS.startsWith(it) && NotifRules.KEY_SEEN.startsWith(it) })
    }
}
