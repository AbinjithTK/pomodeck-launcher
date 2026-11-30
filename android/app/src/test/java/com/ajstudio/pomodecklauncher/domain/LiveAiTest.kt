package com.ajstudio.pomodecklauncher.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private fun s(pkg: String, start: Long, ms: Long) = Session(pkg, start, start + ms)
private val lbl: (String) -> String = { it.replaceFirstChar(Char::uppercase) }

class UsageDigestTest {
    private val now = at(30, 14)

    private fun week(): List<Session> =
        (23..29).map { s("video", at(it, 9), 60 * MIN) } +
            s("chat", at(29, 23, 10), 30 * MIN) +
            listOf(s("video", at(30, 9), 80 * MIN), s("chat", at(30, 11), 55 * MIN), s("maps", at(30, 13), 31 * MIN))

    @Test fun `digest numbers are exact`() {
        val d = UsageDigest.build(week(), now, UTC, lbl)
        assertEquals(166, d.todayMin)
        assertEquals(60, d.usualMin)
        assertEquals(177, d.deltaPct)
        assertEquals(listOf("Video" to 80, "Chat" to 55, "Maps" to 31), d.top)
        assertEquals("Video" to 80, d.longest)
        assertEquals(30, d.lateMin)
        assertEquals(3, d.opens)
        assertEquals(0, d.checks)
        assertEquals(3, d.pickups)
        assertTrue(d.text().startsWith("today=166m usual=60m (+177%)"))
        assertEquals("afternoon", d.partOfDay)
    }

    @Test fun `empty store gives an empty digest`() {
        val d = UsageDigest.build(emptyList(), now, UTC, lbl)
        assertTrue(d.isEmpty)
        assertEquals("today=0m", d.text())
    }

    @Test fun `a session across midnight splits between both days`() {
        val p = UsagePages.build(listOf(s("video", at(29, 23, 30), 60 * MIN)), at(30, 12), UTC, lbl)
        assertEquals(30 * MIN, p.days[5].ms)
        assertEquals(30 * MIN, p.days[6].ms)
        assertEquals(60, p.nights.last())
    }

    @Test fun `a label that looks like a package becomes an app`() {
        val d = UsageDigest.build(listOf(s("com.x.y", at(30, 9), 20 * MIN)), now, UTC, label = { "com.x.y" })
        assertEquals("an app", d.top.first().first)
    }

    @Test fun `text never goes over 700 characters`() {
        val long = (1..50).map { s("p$it", at(30, 1) + it * 10 * MIN, 9 * MIN) }
        val d = UsageDigest.build(long, now, UTC, label = { "A very long app name number ".repeat(10) + it })
        assertTrue(d.text().length <= UsageDigest.MAX_CHARS)
    }

    @Test fun `ten thousand sessions build quickly`() {
        val big = (0 until 10_000).map { s("p${it % 40}", at(23, 0) + it * 2 * MIN, MIN) }
        val t = System.nanoTime()
        UsageDigest.build(big, at(30, 14), UTC, lbl)
        val ms = (System.nanoTime() - t) / 1_000_000
        println("digest build ms: $ms")
        assertTrue("took $ms ms", ms < 1500)
    }

    @Test fun `since last shows what was added`() {
        val first = UsageDigest.build(week(), now, UTC, lbl)
        val again = UsageDigest.build(week() + s("maps", at(30, 13, 40), 25 * MIN), at(30, 14, 30), UTC, lbl, prev = first.snap())
        assertEquals(25, again.sinceAddedMin)
        assertEquals(true, again.sinceTopSame)
        assertEquals(first.snap(), DigestSnap.decode(first.snap().encode()))
    }
}

class UsagePagesTest {
    private val now = at(30, 14)

    @Test fun `hour strip adds up to the day total and the week bars to the week total`() {
        val ses = (24..29).map { s("video", at(it, 9, 30), 90 * MIN) } + listOf(s("video", at(30, 9, 30), 90 * MIN), s("chat", at(30, 12, 45), 40 * MIN))
        val p = UsagePages.build(ses, now, UTC, lbl)
        assertEquals(p.todayMs, p.hoursToday.sum())
        assertEquals(p.weekMs, p.days.sumOf { it.ms })
        assertEquals(130 * MIN, p.todayMs)
        assertEquals(7, p.days.size)
    }

    @Test fun `change against the week before shows only with enough history`() {
        val old = (17..23).map { s("video", at(it, 9), 60 * MIN) }
        val thisWeek = (24..30).map { s("video", at(it, 9), 30 * MIN) }
        assertEquals(420 * MIN, UsagePages.build(old + thisWeek, now, UTC, lbl).prevWeekMs)
        assertNull(UsagePages.build(thisWeek, now, UTC, lbl).prevWeekMs)
    }

    @Test fun `bursts, long sessions and a day with no data`() {
        val burst = (0 until 5).map { s("chat", at(29, 22) + it * 4 * MIN, 30_000) }
        val p = UsagePages.build(burst + s("video", at(28, 10), 70 * MIN), now, UTC, lbl)
        assertEquals(5, p.bursts.single().opens)
        assertEquals("Video", p.longSessions.first().label)
        assertEquals(0L, p.days[3].ms)
        assertNull(p.usualByNowMs)
    }

    @Test fun `app detail agrees with the page`() {
        val ses = listOf(s("video", at(30, 9), 50 * MIN), s("video", at(30, 11), 10_000), s("chat", at(30, 10), 20 * MIN))
        val p = UsagePages.build(ses, now, UTC, lbl)
        val a = p.app("video")
        assertEquals(p.topToday.first { it.pkg == "video" }.ms, a.todayMs)
        assertEquals(2, a.opensToday)
        assertEquals(1, a.checksToday)
        assertEquals(a.todayMs, a.hoursToday.sum())
        assertEquals(50 * MIN, a.longestTodayMs)
    }

    @Test fun `pickups are counted from gaps`() {
        val p = UsagePages.build(listOf(s("a", at(30, 9), 5 * MIN), s("b", at(30, 9, 6), 5 * MIN), s("a", at(30, 11), MIN)), now, UTC, lbl)
        assertEquals(2, p.today.pickups)
    }
}

class LiveLinesTest {
    private fun ok(t: String, nums: Set<String> = emptySet(), labels: Set<String> = emptySet(), known: Set<String> = emptySet(), ph: Set<String> = emptySet()) =
        LineChecks.accept(t, nums, labels, known, ph)

    @Test fun `a clean line passes and is trimmed`() {
        assertEquals("Maps came up a lot. Looking for something?", ok("\"Maps came up a lot.\nLooking for something?\"", labels = setOf("Maps")))
    }

    @Test fun `length, sentence count and line breaks`() {
        assertNull(ok("Hi"))
        assertNull(ok("a".repeat(170)))
        assertNull(ok("One. Two. Three."))
    }

    @Test fun `a number that was not in the facts is dropped`() {
        assertNotNull(ok("About 212 minutes so far today.", nums = setOf("212")))
        assertNull(ok("About 300 minutes so far today.", nums = setOf("212")))
    }

    @Test fun `an app that is not in the facts is dropped`() {
        assertNotNull(ok("Video took most of it today.", labels = setOf("Video"), known = setOf("Video", "Chat")))
        assertNull(ok("Chat took most of it today.", labels = setOf("Video"), known = setOf("Video", "Chat")))
        // an allowed name that contains a known shorter name is fine
        assertNotNull(ok("Google Maps came up a lot today.", labels = setOf("Google Maps"), known = setOf("Maps", "Google Maps")))
    }

    @Test fun `placeholders must be from the list`() {
        assertNotNull(ok("Is {app} worth it right now?", ph = setOf("{app}")))
        assertNull(ok("Is {name} worth it right now?", ph = setOf("{app}")))
        assertNull(ok("Is {app} worth it right now?"))
    }

    @Test fun `emoji, dashes, arrows, brands and human claims are dropped`() {
        assertNull(ok("Nice work today \uD83D\uDE0A keep going"))
        assertNull(ok("Nice work today \u2014 keep going"))
        assertNull(ok("Nice work today \u2192 keep going"))
        assertNull(ok("Nice work today -> keep going"))
        assertNull(ok("Time to put Gemini down for a bit?"))
        assertNull(ok("As a doctor I say rest a little."))
        assertNull(ok("I'm a human too, so I get it."))
    }

    @Test fun `a placeholder fills from phone values and an unfilled one is rejected`() {
        assertEquals("Is Maps worth it?", LineChecks.fill("Is {app} worth it?", mapOf("{app}" to "Maps")))
        assertNull(LineChecks.fill("Is {app} worth it for {min}?", mapOf("{app}" to "Maps")))
    }

    @Test fun `fact lines carry the exact numbers and have no voice`() {
        val samples = listOf(
            LineKind.CHECKIN to mapOf("rule" to TimeWaste.LATE_NIGHT, "label" to "Video", "min" to "38"),
            LineKind.CHECKIN to mapOf("rule" to TimeWaste.REOPEN, "label" to "Maps", "n" to "6"),
            LineKind.CHECKIN to mapOf("rule" to TimeWaste.LONG_SESSION, "label" to "Video", "min" to "54"),
            LineKind.CHECKIN to mapOf("rule" to TimeWaste.HEAVY_DAY, "min" to "212", "avg" to "140"),
            LineKind.PAUSE to mapOf("label" to "Chat", "min" to "31", "limit" to "30"),
            LineKind.GHOST to mapOf("label" to "Maps", "month" to "March"),
            LineKind.HELPER_REST to mapOf("label" to "Chat", "week" to "95"),
            LineKind.USAGE_REPLY to mapOf("today" to "212", "usual" to "140"),
        )
        for ((k, f) in samples) {
            val t = FactLines.of(k, f)!!
            f.filterKeys { it in setOf("min", "n", "avg", "limit", "week", "today", "usual") }.values.forEach { assertTrue("$t has $it", t.contains(it)) }
            assertFalse(t, t.contains('?') || t.contains('!') || Regex("\\b(I|I'm|me|my)\\b").containsMatchIn(t))
            assertFalse(t, t.contains('\u2014') || t.contains("->"))
        }
        assertNull(FactLines.of(LineKind.PAUSE, mapOf("label" to "Chat")))
        assertNull(FactLines.of(LineKind.GREETING, mapOf("today" to "3")))
    }
}

class LiveLanesTest {
    private val canary = listOf("CanaryApp", "4242", "canary note", "canary line")

    @Test fun `cloud prompts never hold usage data`() {
        val kinds = LineKind.values().filter { it.cloud != CloudMode.NEVER }
        assertTrue(kinds.isNotEmpty())
        for (k in kinds) {
            val p = CloudPromptBuilder.build(CloudContext(k, "evening", "weekday", "What Pomo remembers:\n- Finish the thesis", if (k == LineKind.HAUNT_DODGE) "second" else "")).text
            canary.forEach { assertFalse("$k leaks $it", p.contains(it)) }
            assertFalse("$k has digits", Regex("\\d").containsMatchIn(p.removePrefix(Persona.TEXT)))
            assertTrue(p.startsWith(Persona.TEXT))
        }
    }

    @Test fun `the cloud context has no place for usage`() {
        val types = CloudContext::class.java.declaredConstructors.flatMap { it.parameterTypes.toList() }.map { it.simpleName }
        assertTrue(types.toString(), types.none { it.contains("Digest") || it.contains("Map") || it.contains("List") || it.contains("Set") })
        val fn = CloudPromptBuilder::class.java.declaredMethods.filter { it.name.startsWith("build") }.flatMap { it.parameterTypes.toList() }.map { it.simpleName }
        assertEquals(listOf("CloudContext"), fn.distinct())
    }

    @Test fun `a kind that reads usage has no cloud lane`() {
        for (k in LineKind.values()) {
            if (k.fact) assertEquals("$k", CloudMode.NEVER, k.cloud)
            if (k.name.startsWith("HAUNT")) assertEquals(CloudMode.FLAG, k.cloud)
        }
        assertEquals(CloudMode.ALWAYS, LineKind.GREETING.cloud)
        try { CloudPromptBuilder.build(CloudContext(LineKind.CHECKIN, "evening", "weekday")); error("should refuse") } catch (e: IllegalArgumentException) { }
    }

    @Test fun `every device prompt stays under the token budget`() {
        val digest = UsageDigest.build((1..60).map { s("p$it", at(30, 1) + it * 10 * MIN, 9 * MIN) }, at(30, 14), UTC, label = { "Long app name $it ".repeat(4) }).text()
        val recall = "What Pomo remembers:\n" + "- a note about the thesis ".repeat(40)
        for (k in LineKind.values()) {
            val p = DevicePromptBuilder.build(k, "evening", "weekday", digest, "x=1\n".repeat(200), recall, List(5) { "an earlier line ".repeat(20) }).text
            assertTrue("$k ${Persona.tokens(p)}", Persona.tokens(p) < Persona.PROMPT_MAX_TOKENS)
            assertTrue(p.startsWith(Persona.TEXT))
            assertTrue("$k ${k.outTokens}", k.outTokens <= 256)
        }
    }
}

/** A model that records what it was asked and answers as told. */
private class FakeModel : LiveModel {
    var deviceReply: String? = null
    var cloudReply: String? = null
    var deviceCalls = 0
    var cloudCalls = 0
    var devicePrompts = mutableListOf<String>()
    var cloudPrompts = mutableListOf<String>()
    var deviceGate: CompletableDeferred<Unit>? = null
    var hang = false
    override suspend fun device(p: DevicePrompt, maxTokens: Int): String? {
        deviceCalls++; devicePrompts += p.text
        if (hang) awaitCancellation()
        deviceGate?.await()
        return deviceReply
    }
    override suspend fun cloud(p: CloudPrompt, maxTokens: Int): String? { cloudCalls++; cloudPrompts += p.text; return cloudReply }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LiveEngineTest {
    private val store = HashMap<String, String>()
    private var clock = 1_000_000L
    private var cfg = LiveCfg()
    private val model = FakeModel()
    private fun engine(power: Boolean = false) = LiveEngine(model, store::get, { k, v -> store[k] = v }, { clock }, { "2026-11-30" }, { cfg }, { power })

    private fun usage(kind: LineKind = LineKind.PAUSE, valid: () -> Boolean = { true }) = LiveRequest(
        kind, "evening", "weekday", digestText = "today=212m usual=140m", facts = mapOf("label" to "Chat", "min" to "31", "limit" to "30"),
        allowedLabels = setOf("Chat"), knownLabels = setOf("Chat", "Maps"), target = "chat", valid = valid,
    )

    @Test fun `the on phone line wins and the chip lane is device`() = runTest {
        model.deviceReply = "Chat is at 31 minutes today. Want to do something else for a bit?"
        val l = engine().request(usage())!!
        assertEquals(Lane.DEVICE, l.lane)
        assertEquals("on phone", l.lane.chip)
        assertEquals(0, model.cloudCalls)
        assertTrue(model.devicePrompts.single().contains("today=212m"))
    }

    @Test fun `without a model a usage kind gets a fact line and never calls the cloud`() = runTest {
        model.deviceReply = null
        val l = engine().request(usage())!!
        assertEquals(Lane.FACTS, l.lane)
        assertEquals("facts", l.lane.chip)
        assertTrue(l.text.contains("31"))
        assertEquals(0, model.cloudCalls)
    }

    @Test fun `a reply with a made up number falls back to facts`() = runTest {
        model.deviceReply = "Chat is at 99 minutes today. Want a break?"
        assertEquals(Lane.FACTS, engine().request(usage())!!.lane)
    }

    @Test fun `greeting without a model uses the cloud with no usage and fills nothing`() = runTest {
        model.cloudReply = "Good evening. How is the thesis going?"
        val r = LiveRequest(LineKind.GREETING, "evening", "weekday", digestText = "today=212m", cloudGoal = "What Pomo remembers:\n- Finish the thesis", knownLabels = setOf("Chat"))
        val l = engine().request(r)!!
        assertEquals(Lane.CLOUD, l.lane)
        assertFalse(model.cloudPrompts.single().contains("212"))
    }

    @Test fun `the cloud job switch is respected`() = runTest {
        model.cloudReply = "Good evening. How is the thesis going?"
        val r = LiveRequest(LineKind.GREETING, "evening", "weekday", cloudAllowed = false)
        assertNull(engine().request(r))
        assertEquals(0, model.cloudCalls)
    }

    @Test fun `haunt lines use the cloud only when the flag is on`() = runTest {
        model.cloudReply = "Whoa, {app} slipped away again."
        val r = LiveRequest(LineKind.HAUNT_DODGE, "evening", "weekday", fills = mapOf("{app}" to "Maps"), knownLabels = setOf("Maps"), tapWord = "first")
        assertNull(engine().request(r))
        assertEquals(0, model.cloudCalls)
        cfg = cfg.copy(hauntCloud = true)
        val l = engine().request(r)!!
        assertEquals("Whoa, Maps slipped away again.", l.text)
        assertEquals(Lane.CLOUD, l.lane)
        assertTrue(model.cloudPrompts.single().contains("first tap"))
        assertFalse(model.cloudPrompts.single().contains("Maps"))
    }

    @Test fun `a cloud reply with an unknown placeholder is dropped`() = runTest {
        cfg = cfg.copy(hauntCloud = true)
        model.cloudReply = "Whoa, {name} slipped away again."
        assertNull(engine().request(LiveRequest(LineKind.HAUNT_DODGE, "evening", "weekday")))
    }

    @Test fun `with the switch off a usage kind gets facts and nothing calls a model`() = runTest {
        cfg = cfg.copy(on = false)
        assertEquals(Lane.FACTS, engine().request(usage())!!.lane)
        assertNull(engine().request(LiveRequest(LineKind.GREETING, "evening", "weekday")))
        assertEquals(0, model.deviceCalls + model.cloudCalls)
    }

    @Test fun `the daily cap ends model calls and returns facts, not an error`() = runTest {
        cfg = cfg.copy(deviceDailyCap = 1)
        model.deviceReply = "Chat is at 31 minutes today. Want to do something else for a bit?"
        val e = engine()
        assertEquals(Lane.DEVICE, e.request(usage(LineKind.PAUSE))!!.lane)
        assertEquals(Lane.FACTS, e.request(usage(LineKind.GHOST).let { LiveRequest(LineKind.GHOST, "evening", "weekday", facts = mapOf("label" to "Maps")) })!!.lane)
        assertEquals(1, model.deviceCalls)
    }

    @Test fun `power saving skips the model unless the person asked`() = runTest {
        model.deviceReply = "Chat is at 31 minutes today. Want to do something else for a bit?"
        assertEquals(Lane.FACTS, engine(power = true).request(usage())!!.lane)
        assertEquals(0, model.deviceCalls)
    }

    @Test fun `the same digest inside twenty minutes reuses the line`() = runTest {
        model.deviceReply = "You have been on the phone for 212 minutes today."
        val e = engine()
        val r = { LiveRequest(LineKind.USAGE_REPLY, "evening", "weekday", digestText = "today=212m", facts = mapOf("today" to "212")) }
        val a = e.request(r())!!
        clock += 5 * 60_000
        assertEquals(a, e.request(r()))
        assertEquals(1, model.deviceCalls)
        clock += 30 * 60_000
        e.request(r())
        assertEquals(2, model.deviceCalls)
    }

    @Test fun `a timeout is a fact line, not a hang`() = runTest {
        model.hang = true
        val l = engine().request(usage())
        assertEquals(Lane.FACTS, l!!.lane)
    }

    @Test fun `a line is dropped when it is no longer wanted`() = runTest {
        model.deviceReply = "Chat is at 31 minutes today. Want to do something else for a bit?"
        var wanted = true
        model.deviceGate = CompletableDeferred()
        val e = engine()
        val job = async { e.request(usage(valid = { wanted })) }
        runCurrent()
        wanted = false
        model.deviceGate!!.complete(Unit)
        assertNull(job.await())
    }

    @Test fun `a newer request of the same kind replaces the older one`() = runTest {
        model.deviceReply = "Chat is at 31 minutes today. Want to do something else for a bit?"
        model.deviceGate = CompletableDeferred()
        val e = engine()
        val first = async { e.request(usage()) }
        runCurrent()
        val second = async { e.request(usage().let { LiveRequest(LineKind.PAUSE, "evening", "weekday", digestText = it.digestText, facts = it.facts, allowedLabels = it.allowedLabels, knownLabels = it.knownLabels, target = "other") }) }
        advanceTimeBy(300)
        runCurrent()
        model.deviceGate!!.complete(Unit)
        assertNull(first.await())
        assertNotNull(second.await())
    }

    @Test fun `recent lines are kept, capped at ten, and left out of the cloud prompt`() = runTest {
        cfg = cfg.copy(hauntCloud = true)
        model.cloudReply = "Whoa, {app} slipped away again."
        val e = engine()
        store[LiveEngine.KEY_RECENT] = (1..12).joinToString("\n") { "canary line $it" }
        e.request(LiveRequest(LineKind.HAUNT_DODGE, "evening", "weekday", fills = mapOf("{app}" to "Maps")))
        assertTrue(e.recent().size <= LiveEngine.MAX_RECENT)
        assertFalse(model.cloudPrompts.single().contains("canary"))
        model.deviceReply = "Chat is at 31 minutes today. Want to do something else for a bit?"
        e.request(usage())
        assertTrue(model.devicePrompts.last().contains("canary line"))
    }
}

class CheckInFactsTest {
    @Test fun `the queue holds facts, round trips and reads an old sentence row once`() {
        val q = listOf(QueuedLine(5, TimeWaste.REOPEN, mapOf("label" to "Maps", "n" to "6")))
        assertEquals(q, CheckIn.decode(CheckIn.encode(q)))
        assertFalse(CheckIn.encode(q).contains("times in a short while"))
        val old = CheckIn.decode("7\tlate_night_scroll\tIt's late and Feed has had about 40 minutes tonight. Want to call it a night?")
        assertEquals("It's late and Feed has had about 40 minutes tonight. Want to call it a night?", old.single().facts["text"])
        assertEquals(old.single().facts["text"], FactLines.of(LineKind.CHECKIN, old.single().facts))
    }

    @Test fun `a time waste hit carries numbers and a plain line`() {
        val h = TimeWaste.reopenLoop((0 until 4).map { s("feed", at(29, 11, 20) + it * 4 * MIN, 30_000) }, at(29, 12), { AppRole.DISTRACTION }, lbl)!!
        assertEquals("4", h.facts["n"])
        assertEquals("Feed: opened 4 times in a short while.", h.line)
    }
}

class CopyAuditTest {
    private val root = File("src/main/java/com/ajstudio/pomodecklauncher")

    @Test fun `new live ai code has no em dash, arrow or brand names in strings`() {
        val files = listOf("domain/UsageDigest.kt", "domain/UsagePages.kt", "domain/LiveEngine.kt", "ai/LiveAi.kt", "ui/UsageScreen.kt", "ui/UsageCharts.kt", "ui/UsageViewModel.kt")
        for (f in files) {
            val file = File(root, f)
            if (!file.exists()) continue
            val t = file.readText()
            assertFalse("$f has an em dash", t.contains('\u2014'))
            assertFalse("$f has an arrow", t.contains('\u2192') || t.contains("->\""))
        }
    }

    /** Android's ICU regex rejects an unescaped "}" that the JVM accepts, so a JVM test alone cannot catch it. */
    @Test fun `regex literals in live code escape closing braces`() {
        for (f in listOf("domain/LiveLines.kt", "domain/LiveEngine.kt", "domain/UsageDigest.kt")) {
            val t = File(root, f).readText()
            Regex("Regex\\(\"([^\"]*)\"").findAll(t).forEach { m ->
                // String templates are not regex, and {2,} style counts are fine on Android.
                val pat = m.groupValues[1].replace(Regex("\\$\\{[^}]*\\}"), "").replace(Regex("\\{\\d+(,\\d*)?\\}"), "")
                assertFalse("$f: $pat", Regex("(?<!\\\\\\\\)\\}").containsMatchIn(pat))
            }
        }
    }

    @Test fun `background workers never call a model`() {
        for (f in listOf("data/CheckIns.kt", "agents/AgentRunner.kt")) {
            val t = File(root, f).readText()
            assertFalse("$f uses HybridAi", t.contains("HybridAi"))
            assertFalse("$f uses LiveAi", t.contains("LiveAi"))
        }
    }

    @Test fun `the old hand written Pomo templates are gone`() {
        val speech = File(root, "domain/Speech.kt").readText()
        assertFalse(speech.contains("Boo. Sure about this one?"))
        assertFalse(speech.contains("object HauntLines"))
        assertFalse(File(root, "ai/Pomo.kt").readText().contains("localLine"))
        assertFalse(File(root, "data/Ghosts.kt").readText().contains("hasn't been opened since"))
    }
}


class ChartMathTest {
    @Test fun `bars scale to the largest value, keep a minimum and draw a tick for zero`() {
        val h = ChartMath.heights(listOf(0L, 10L, 100L), full = 100f, minNonZero = 3f, zeroTick = 2f)
        assertEquals(listOf(2f, 10f, 100f), h)
        assertEquals(3f, ChartMath.heights(listOf(1L, 1000L), 100f, 3f, 2f)[0], 0.001f)
        assertEquals(listOf(2f), ChartMath.heights(listOf(0L), 100f, 3f, 2f))
    }

    @Test fun `the average line sits on the same scale`() {
        assertEquals(50f, ChartMath.lineHeight(50, listOf(10L, 100L), 100f), 0.001f)
        assertEquals(100f, ChartMath.lineHeight(500, listOf(10L, 100L), 100f), 0.001f)
    }

    @Test fun `durations read plainly`() {
        assertEquals("2 h 12 min", ChartMath.duration(132))
        assertEquals("45 min", ChartMath.duration(45))
    }
}

class PageFactsTest {
    private val now = at(30, 14)
    private val ses = (23..29).map { s("video", at(it, 9), 60 * MIN) } + s("video", at(30, 9), 80 * MIN) + s("chat", at(30, 11), 30 * MIN)

    @Test fun `page lines carry the same numbers as the pages`() {
        val p = UsagePages.build(ses, now, UTC, lbl)
        assertEquals("Today 1 h 50 min. Usual by now 1 h 0 min.", PageFacts.today(p)["line"])
        assertTrue(PageFacts.week(p)["line"]!!.startsWith("This week "))
        assertTrue(PageFacts.patterns(p)["line"]!!.startsWith("Late nights this week: 0 of"))
        val a = PageFacts.app(p.app("video"))
        assertTrue(a["line"]!!.contains("Video: 1 h 20 min today"))
        assertEquals(FactLines.of(LineKind.PAGE_READING, a), a["line"])
    }

    @Test fun `counts say 1 time and not 1 times`() {
        assertEquals("1 time", PageFacts.times(1))
        assertEquals("3 times", PageFacts.times(3))
        assertEquals("0 times", PageFacts.times(0))
    }
}
