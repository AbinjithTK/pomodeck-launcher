package com.ajstudio.pomodecklauncher.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The prompt size, the cloud guard, the summary check and the words. */
class NotifGuardTest {
    private val now = 1_000_000_000_000L
    private fun item(id: Long, pkg: String, at: Long, title: String = "T$id", text: String = "x") = NotifItem(id, pkg, title, text, at)
    private val label = { p: String -> p.substringAfterLast('.').replaceFirstChar { it.uppercase() } }

    private fun many(): List<NotifGroup> {
        val rows = (1L..400L).map { item(it, "a.app${it % 12}", now - it, "Title ".repeat(30), "Body text ".repeat(60)) }
        return NotifDigest.groups(rows, (0..11).map { "a.app$it" }.toSet(), now)
    }

    @Test fun `the prompt stays under the on-device limit for a flood of long notifications`() {
        val p = NotifPrompt.build(many(), label)!!
        assertTrue("prompt chars=${p.text.length}", p.text.length / 4 <= 2500)
        assertTrue(p.text.contains("35 words at most"))
    }

    @Test fun `no groups means no prompt, and only chosen apps appear in it`() {
        assertNull(NotifPrompt.build(emptyList(), label))
        val g = NotifDigest.groups(listOf(item(1, "a.chat", now, "Sam", "dinner at 8"), item(2, "a.bank", now, "Secret", "balance")), setOf("a.chat"), now)
        val t = NotifPrompt.build(g, label)!!.text
        assertTrue(t.contains("dinner at 8"))
        assertFalse(t.contains("balance"))
    }

    @Test fun `the digest prompt is the on-phone type`() {
        val p = NotifPrompt.build(many(), label)
        assertNotNull(p)
        assertTrue(p is DevicePrompt)
        val m = NotifPrompt::class.java.declaredMethods.single { it.name.startsWith("build") }
        assertFalse(m.returnType.name.contains("CloudPrompt"))
    }

    @Test fun `no cloud prompt builder or usage type can take a notification`() {
        val bad = setOf(NotifItem::class.java, NotifGroup::class.java, DigestView::class.java, NotifPrompt::class.java)
        val classes = listOf(CloudPromptBuilder::class.java, CloudContext::class.java, CloudUsage::class.java, CloudSummary::class.java, CloudPrompt::class.java)
        for (c in classes) {
            val sigs = c.declaredMethods.flatMap { it.parameterTypes.toList() + it.returnType } + c.declaredConstructors.flatMap { it.parameterTypes.toList() }
            for (s in sigs) assertFalse("${c.simpleName} touches ${s.simpleName}", s in bad)
        }
    }

    @Test fun `the summary maker takes only an on-phone function and never feeds the cloud lane`() {
        val calls = ArrayList<String>()
        val g = NotifDigest.groups(listOf(item(1, "a.chat", now, "Sam", "canary-text-7")), setOf("a.chat"), now)
        val out = runBlocking { NotifSummary.make(g, label) { p, n -> calls += p.text; assertEquals(NotifPrompt.OUT_TOKENS, n); "Sam wrote to you. It can wait." } }
        assertEquals("Sam wrote to you. It can wait.", out)
        assertEquals(1, calls.size)
        assertTrue(calls.single().contains("canary-text-7"))
        for (k in LineKind.values().filter { it.cloud != CloudMode.NEVER }) {
            assertFalse(CloudPromptBuilder.build(CloudContext(k, "evening", "weekday", "goal")).text.contains("canary-text-7"))
        }
        val types = NotifSummary::class.java.declaredMethods.filter { it.name == "make" }.flatMap { it.parameterTypes.toList() }.map { it.simpleName }
        assertFalse(types.any { it.contains("Cloud") })
        assertNull(runBlocking { NotifSummary.make(g, label) { _, _ -> null } })
    }

    private val one = NotifDigest.groups(listOf(item(1, "a.chat", now, "Sam", "call me at 5"), item(2, "a.chat", now - 1, "Sam", "ok")), setOf("a.chat"), now)
    private val facts = NotifPrompt.facts(one, label)

    @Test fun `a short plain summary passes`() {
        assertEquals("Sam asked you to call at 5. The rest can wait.", NotifSummaryCheck.clean("Sam asked you to call at 5. The rest can wait.", facts, one))
        assertEquals("2 messages from Sam.", NotifSummaryCheck.clean(" 2 messages from Sam. ", facts, one))
    }

    @Test fun `a summary with invented numbers, dashes, arrows, braces or too many sentences is dropped`() {
        assertNull(NotifSummaryCheck.clean("Sam wants you at 9.", facts, one))
        assertNull(NotifSummaryCheck.clean("Sam wrote \u2014 it can wait.", facts, one))
        assertNull(NotifSummaryCheck.clean("Sam wrote \u2192 reply.", facts, one))
        assertNull(NotifSummaryCheck.clean("Sam wrote {app}.", facts, one))
        assertNull(NotifSummaryCheck.clean("One. Two. Three.", facts, one))
        assertNull(NotifSummaryCheck.clean("", facts, one))
        assertNull(NotifSummaryCheck.clean(null, facts, one))
        assertNull(NotifSummaryCheck.clean("x".repeat(300), facts, one))
    }

    @Test fun `the words are plain, with no dashes, arrows or brand names`() {
        val fields = NotifCopy::class.java.declaredFields.filter { it.type == String::class.java }.onEach { it.isAccessible = true }.map { it.get(null) as String } +
            NotifCopy.ASK_WORDS + listOf(ClockBlock.HIDE_LINE, ClockBlock.HIDE_DATE_LINE, ClockBlock.HIDE_BUTTON_LABEL, ClockBlock.UNDO)
        assertTrue(fields.size > 20)
        val banned = listOf("\u2014", "\u2013", "\u2192", "\u2190", "->", "=>", "<-", " - ", "google", "gemini", "firebase", "whatsapp", "gmail", "instagram", "android")
        for (w in fields) for (b in banned) assertFalse("'$w' has '$b'", w.lowercase().contains(b))
    }
}
