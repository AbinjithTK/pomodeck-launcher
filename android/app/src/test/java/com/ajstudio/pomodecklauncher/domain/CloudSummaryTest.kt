package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.ai.Pomo
import com.ajstudio.pomodecklauncher.chat.ChatPrompts
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private class RecordingModel : LiveModel {
    val cloudPrompts = mutableListOf<String>()
    var cloudReply: String? = "Good evening. How is the day going?"
    override suspend fun device(p: DevicePrompt, maxTokens: Int): String? = null
    override suspend fun cloud(p: CloudPrompt, maxTokens: Int): String? { cloudPrompts += p.text; return cloudReply }
}

/** The opt-in usage summary: off means the digest is in no cloud prompt, on means only the digest fields, Delete everything resets it. */
class CloudSummaryTest {
    // Canary values: none of them may appear anywhere unless the switch is on, and then only through the digest.
    private val digest = UsageDigest(
        todayMin = 4242, usualMin = 140, deltaPct = 51, lateMin = 38, lateNights = 3, nightCount = 7, repeat = null,
        checks = 31, opens = 64, longest = "CanaryApp" to 54, top = listOf("CanaryApp" to 77, "OtherApp" to 55, "ThirdApp" to 31),
        pickups = 64, pickupsUsual = 48, sinceAddedMin = 25, sinceTopSame = true, partOfDay = "evening", dayType = "weekday",
    )
    private val secretNote = "canary note about the blue scarf"
    private val secretEvent = "canary event 9191"
    private val canaries = listOf("CanaryApp", "OtherApp", "ThirdApp", "4242", "usual=140", "quick_checks", "pickups", "canary")

    private fun request(kind: LineKind, share: CloudUsage?) = LiveRequest(
        kind, "evening", "weekday", digestText = digest.text(), facts = mapOf("label" to "CanaryApp", "min" to "9191", "text" to secretEvent),
        remembered = "What Pomo remembers:\n- $secretNote", cloudGoal = "What Pomo remembers:\n- Finish the thesis",
        allowedLabels = digest.labels(), knownLabels = digest.labels(), shareUsage = share, fills = mapOf("{app}" to "CanaryApp"),
    )

    private fun engine(model: LiveModel, store: HashMap<String, String> = HashMap(), cfg: LiveCfg = LiveCfg(hauntCloud = true)) =
        LiveEngine(model, store::get, { k, v -> store[k] = v }, { 1_000_000L }, { "2026-11-30" }, { cfg })

    // --- the switch is off by default ---

    @Test fun `the switch is off by default and only the value one turns it on`() {
        assertFalse(CloudSummary.isOn { null })
        assertFalse(CloudSummary.isOn { "0" })
        assertTrue(CloudSummary.isOn { if (it == CloudSummary.KEY) "1" else null })
    }

    @Test fun `share gives nothing while the switch is off or the digest is empty`() {
        assertNull(CloudSummary.share(false, digest))
        assertNull(CloudSummary.share(true, null))
        assertNull(CloudSummary.share(true, UsageDigest.empty(1_000_000L, java.time.ZoneOffset.UTC)))
    }

    // --- off: the digest is in no cloud prompt, on every path ---

    @Test fun `off means no cloud prompt from any line kind holds the digest`() = runTest {
        for (kind in LineKind.values()) {
            val m = RecordingModel()
            engine(m).request(request(kind, CloudSummary.share(false, digest)))
            for (p in m.cloudPrompts) {
                canaries.forEach { assertFalse("$kind leaks $it with the switch off", p.contains(it)) }
                assertFalse("$kind sent the notes", p.contains("scarf"))
            }
        }
    }

    @Test fun `off means usage kinds make no cloud call at all`() = runTest {
        for (kind in LineKind.values().filter { it.cloud == CloudMode.NEVER }) {
            val m = RecordingModel()
            val line = engine(m).request(request(kind, null))
            assertTrue("$kind", m.cloudPrompts.isEmpty())
            if (kind.fact) assertTrue(line == null || line.lane == Lane.FACTS)
        }
    }

    @Test fun `off means the chat prompts and the typed ask prompt hold no usage`() {
        val off = CloudSummary.share(false, digest)
        val prompts = listOf(
            ChatPrompts.cloud("how is my day", listOf("hi"), "What Pomo remembers:\n- Finish the thesis", off),
            ChatPrompts.cloudText("how is my day", listOf("hi"), "What Pomo remembers:\n- Finish the thesis", off),
            Pomo.askPrompt("how is my day", "What Pomo remembers:\n- Finish the thesis", usage = off),
        )
        for (p in prompts) canaries.forEach { assertFalse("leaks $it", p.contains(it)) }
        assertEquals(ChatPrompts.cloud("x", emptyList(), "GOALX"), ChatPrompts.cloud("x", emptyList(), "GOALX", null))
    }

    // --- on: only the digest fields ---

    @Test fun `on means a usage kind with no on phone model sends exactly the digest and nothing else of the person's`() = runTest {
        for (kind in LineKind.values().filter { it.takesUsage }) {
            val m = RecordingModel()
            val share = CloudSummary.share(true, digest)!!
            engine(m).request(request(kind, share))
            val p = m.cloudPrompts.single()
            assertTrue("$kind lacks the digest", p.contains(share.text))
            assertTrue(share.text.startsWith(CloudSummary.HEADER))
            assertEquals(CloudSummary.HEADER + digest.text(), share.text)
            // Nothing else of the person's: no notes or facts, no event facts, no earlier lines.
            assertFalse("$kind sent a note", p.contains("scarf"))
            assertFalse("$kind sent event facts", p.contains("9191") || p.contains(secretEvent))
            assertFalse("$kind sent an app that is not in the digest", p.contains("UnlistedApp"))
        }
    }

    @Test fun `on still never reaches the haunt lines or kinds that may not carry it`() = runTest {
        for (kind in LineKind.values().filter { !it.takesUsage }) {
            val m = RecordingModel()
            engine(m).request(request(kind, CloudSummary.share(true, digest)))
            for (p in m.cloudPrompts) canaries.forEach { assertFalse("$kind leaks $it", p.contains(it)) }
        }
        try { CloudPromptBuilder.withUsage(CloudContext(LineKind.HAUNT_DODGE, "evening", "weekday"), CloudSummary.share(true, digest)!!); error("should refuse") } catch (e: IllegalArgumentException) { }
    }

    @Test fun `on adds the digest to chat and typed ask prompts and nothing else`() {
        val on = CloudSummary.share(true, digest)
        val base = ChatPrompts.cloud("how is my day", listOf("hi"), "GOALX")
        val with = ChatPrompts.cloud("how is my day", listOf("hi"), "GOALX", on)
        assertEquals(base.replace("GOALX\n", "GOALX\n" + on!!.text + "\n"), with)
        assertTrue(ChatPrompts.cloudText("q", emptyList(), "g", on).contains(on.text))
        assertEquals(Pomo.askPrompt("q", "g").replace("\nThe user typed", "\n" + on.text + "\nThe user typed"), Pomo.askPrompt("q", "g", usage = on))
    }

    @Test fun `a cloud reply may only use numbers and app names that were sent`() = runTest {
        val m = RecordingModel()
        m.cloudReply = "Chat is at 99 minutes today. Want a break?"
        val line = engine(m).request(request(LineKind.PAUSE, CloudSummary.share(true, digest)))
        assertEquals(Lane.FACTS, line!!.lane)
        m.cloudReply = "About 4242 minutes today. Want a break from CanaryApp?"
        val ok = engine(m).request(request(LineKind.USAGE_REPLY, CloudSummary.share(true, digest)))
        assertEquals(Lane.CLOUD, ok!!.lane)
        assertEquals("cloud", ok.lane.chip)
    }

    @Test fun `see what is sent is exactly what goes`() {
        val shown = CloudSummary.preview(digest)
        assertEquals(CloudSummary.share(true, digest)!!.text, shown)
        assertEquals(CloudSummary.SEE_EMPTY, CloudSummary.preview(null))
    }

    // --- Delete everything, and the one-time offer ---

    @Test fun `delete everything turns the switch off and clears its keys`() {
        val u = InMemoryStore()
        u.setMeta(CloudSummary.KEY, "1"); u.setMeta(CloudSummary.OFFERED, "1"); u.setMeta(CloudSummary.SHOWN, "2")
        assertTrue(CloudSummary.isOn(u::meta))
        DeleteAll.run(InMemoryMemoryStore(), u, InMemoryHelperStore(), InMemoryTaskStore())
        assertFalse(CloudSummary.isOn(u::meta))
        assertNull(u.meta(CloudSummary.KEY)); assertNull(u.meta(CloudSummary.OFFERED)); assertNull(u.meta(CloudSummary.SHOWN))
    }

    @Test fun `pomo offers the switch at most twice, never when on, never without usage access, never after an answer`() {
        val m = HashMap<String, String>()
        assertTrue(CloudSummary.shouldOffer(m::get, true))
        assertFalse(CloudSummary.shouldOffer(m::get, false))
        m[CloudSummary.SHOWN] = "1"; assertTrue(CloudSummary.shouldOffer(m::get, true))
        m[CloudSummary.SHOWN] = "2"; assertFalse(CloudSummary.shouldOffer(m::get, true))
        m.clear(); m[CloudSummary.OFFERED] = "1"; assertFalse(CloudSummary.shouldOffer(m::get, true))
        m.clear(); m[CloudSummary.KEY] = "1"; assertFalse(CloudSummary.shouldOffer(m::get, true))
    }

    @Test fun `copy has no em dash, arrow or brand name`() {
        val t = File("src/main/java/com/ajstudio/pomodecklauncher/domain/CloudSummary.kt").readText()
        assertFalse(t.contains('\u2014')); assertFalse(t.contains('\u2192')); assertFalse(t.contains("->\""))
        val words = listOf(CloudSummary.TITLE, CloudSummary.OFF, CloudSummary.ON, CloudSummary.PRIMER, CloudSummary.SEE_NOTE, PrivacyCopy.CLOUD)
        for (w in words) for (b in listOf("google", "gemini", "firebase", "openai")) assertFalse("$w $b", w.lowercase().contains(b))
        assertTrue(PrivacyCopy.CLOUD.contains("usage summary switch"))
        assertTrue(CloudSummary.PRIMER_NO == "Not now")
    }
}
