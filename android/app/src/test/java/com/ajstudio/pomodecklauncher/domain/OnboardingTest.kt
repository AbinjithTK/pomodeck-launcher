package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingTest {
    private fun meta(vararg kv: Pair<String, String>): (String) -> String? = mapOf(*kv)::get
    private val all = ObStep.values().toList()

    @Test fun shouldShowOnFreshStore() = assertTrue(Onboarding.shouldShow(meta(), false, false, false))

    @Test fun shouldShowFalseForExistingUsers() {
        assertFalse(Onboarding.shouldShow(meta("ob.done" to "1"), false, false, false))
        assertFalse(Onboarding.shouldShow(meta("layout.fav_seeded" to "1"), false, false, false))
        assertFalse(Onboarding.shouldShow(meta("home.asked" to "1"), false, false, false))
        assertFalse(Onboarding.shouldShow(meta(), true, false, false))
        assertFalse(Onboarding.shouldShow(meta(), false, true, false))
    }

    @Test fun replayShowsEvenWhenDone() = assertTrue(Onboarding.shouldShow(meta("ob.done" to "1", "layout.fav_seeded" to "1"), true, true, true))

    @Test fun stepsAreNineWithApps() {
        val s = Onboarding.steps(emptySet(), 6, listOf(Primer.HOME))
        assertEquals(9, s.size)
        assertEquals(all, s)
    }

    @Test fun hauntNeedsThreeApps() {
        assertFalse(ObStep.HAUNT in Onboarding.steps(emptySet(), 2, listOf(Primer.HOME)))
        assertTrue(ObStep.HAUNT in Onboarding.steps(emptySet(), 3, listOf(Primer.HOME)))
    }

    @Test fun askLeavesWhenNoPrimer() = assertFalse(ObStep.ASK in Onboarding.steps(emptySet(), 6, emptyList()))

    @Test fun nextAndPrevSkipMissingSteps() {
        val s = Onboarding.steps(emptySet(), 2, emptyList())
        assertNull(Onboarding.prev(ObStep.HELLO, s))
        assertNull(Onboarding.next(ObStep.HOME, s))
        assertEquals(ObStep.ANSWER, Onboarding.prev(ObStep.HOME, s))
        assertEquals(ObStep.HOME, Onboarding.next(ObStep.ANSWER, s))
    }

    @Test fun jumpOnlyToReached() {
        assertFalse(Onboarding.canJump(ObStep.APPS, ObStep.HELP, all))
        assertTrue(Onboarding.canJump(ObStep.HELP, ObStep.HELP, all))
        assertTrue(Onboarding.canJump(ObStep.NAME, ObStep.HELP, all))
        assertTrue(all.all { Onboarding.canJump(it, ObStep.HOME, all) })
        assertFalse(Onboarding.canJump(ObStep.HAUNT, ObStep.HOME, all - ObStep.HAUNT))
    }

    @Test fun reachedNeverGoesBack() {
        assertEquals(ObStep.APPS, Onboarding.reached(ObStep.APPS, ObStep.NAME))
        assertEquals(ObStep.APPS, Onboarding.reached(ObStep.NAME, ObStep.APPS))
    }

    private fun primers(goals: Set<String> = emptySet(), isHome: Boolean = false, usage: Boolean = false, overlay: Boolean = false,
                        notif: Boolean = false, sdk: Int = 34, mic: Boolean = false, skipped: Set<String> = emptySet()) =
        Onboarding.primers(goals, isHome, usage, overlay, notif, sdk, mic, skipped)

    @Test fun primerRules() {
        assertEquals(listOf(Primer.HOME, Primer.OVERLAY), primers())
        assertFalse(Primer.HOME in primers(isHome = true))
        assertTrue(Primer.USAGE in primers(setOf("time")))
        assertTrue(Primer.USAGE in primers(setOf("scroll")))
        assertTrue(Primer.USAGE in primers(setOf("focus")))
        assertFalse(Primer.USAGE in primers(setOf("tasks")))
        assertFalse(Primer.USAGE in primers(setOf("time"), usage = true))
        assertTrue(Primer.NOTIF in primers(setOf("sleep")))
        assertFalse(Primer.NOTIF in primers(setOf("sleep"), sdk = 32))
        assertFalse(Primer.NOTIF in primers(setOf("sleep"), notif = true))
        assertTrue(Primer.MIC in primers(setOf("find")))
        assertFalse(Primer.MIC in primers(setOf("scroll")))
        assertFalse(Primer.MIC in primers(setOf("tasks"), mic = true))
        assertEquals(listOf(Primer.HOME, Primer.USAGE, Primer.OVERLAY, Primer.NOTIF, Primer.MIC), primers(setOf("time", "tasks")))
        assertFalse(Primer.HOME in primers(skipped = setOf("home")))
        assertFalse(Primer.OVERLAY in primers(overlay = true))
    }

    @Test fun cleanNameRules() {
        assertEquals("Pomo", Onboarding.cleanName(""))
        assertEquals("Pomo", Onboarding.cleanName("  123 \uD83D\uDE00 "))
        assertEquals("Moss Kit", Onboarding.cleanName("  Moss    Kit  "))
        assertEquals("Moss", Onboarding.cleanName("Mo7ss"))
        assertEquals(16, Onboarding.cleanName("Abcdefghijklmnopqrstuvwxyz").length)
        assertEquals("O'Neil", Onboarding.cleanName("O'Neil"))
        assertEquals("Mary-Jane", Onboarding.cleanName("Mary-Jane"))
        assertEquals("Pomo", Onboarding.cleanName("--"))
    }

    @Test fun pickLimitRules() {
        val full = (1..24).map { "p$it" }
        assertEquals(full, Onboarding.pickLimit(full, "p25"))
        assertEquals(listOf("a", "b"), Onboarding.pickLimit(listOf("a", "b"), "a"))
        assertEquals(listOf("b", "a", "c"), Onboarding.pickLimit(listOf("b", "a"), "c"))
    }

    private val dashes = listOf("\u2014", "\u2013", "\u2192", "->")

    @Test fun fallbackLines() {
        assertEquals("Nice to meet you.", Onboarding.fallbackLine(ObLine.NAME, "Pomo"))
        assertEquals("Nice to meet you, Moss.", Onboarding.fallbackLine(ObLine.NAME, "Moss"))
        assertFalse(Onboarding.fallbackLine(ObLine.GOALS, "Moss").contains("Moss"))
        assertEquals("Told you.", Onboarding.fallbackLine(ObLine.HAUNT, "Moss"))
        ObLine.values().forEach { k -> dashes.forEach { d -> assertFalse(Onboarding.fallbackLine(k, "Moss", "focus").contains(d)) } }
    }

    @Test fun moodFollowsLastTapped() {
        assertEquals(Mood.CALM, Onboarding.moodFor(emptyList()))
        assertEquals(Mood.CONCERNED, Onboarding.moodFor(listOf("scroll")))
        assertEquals(Mood.SLEEPY, Onboarding.moodFor(listOf("scroll", "sleep")))
        assertEquals(Mood.CONCERNED, Onboarding.moodFor(listOf("scroll", "sleep").dropLast(1)))
        assertEquals(Mood.HAPPY, Onboarding.moodFor(listOf("tasks")))
        assertEquals(Mood.TALK, Onboarding.moodFor(listOf("find")))
    }

    @Test fun cleanLineRules() {
        assertEquals("Nice name. I like it.", Onboarding.cleanLine("Nice name. I like it. And a third one."))
        assertNull(Onboarding.cleanLine(null))
        assertNull(Onboarding.cleanLine("   "))
        assertNull(Onboarding.cleanLine("a".repeat(161)))
        assertNull(Onboarding.cleanLine("Well \u2014 hello there."))
        assertNull(Onboarding.cleanLine("Go this way \u2192 now."))
        assertNull(Onboarding.cleanLine("Open Instagram for me."))
        assertNull(Onboarding.cleanLine("You have a condition."))
        assertNull(Onboarding.cleanLine("Hello there \uD83D\uDE00."))
    }

    @Test fun linePickUsesModelOnlyWhenClean() {
        val fb = "Told you."
        assertEquals(Picked("Nice to meet you, Moss.", true), OnboardingLine.pick(true, "Nice to meet you, Moss.", false, false, fb))
        assertEquals(Picked(fb, false), OnboardingLine.pick(false, "Anything at all.", false, false, fb))
        assertEquals(Picked(fb, false), OnboardingLine.pick(true, "Anything at all.", true, false, fb))
        assertEquals(Picked(fb, false), OnboardingLine.pick(true, "Anything at all.", false, true, fb))
        assertEquals(Picked(fb, false), OnboardingLine.pick(true, "Bad \u2014 line here.", false, false, fb))
        assertEquals(Picked(fb, false), OnboardingLine.pick(true, null, false, false, fb))
    }

    @Test fun lateLineNeverReplacesShownOne() {
        assertEquals("first", OnboardingLine.keepShown("first", "late"))
        assertEquals("late", OnboardingLine.keepShown(null, "late"))
    }

    @Test fun promptHoldsOnlyNameAndGoalPhrases() {
        val p = OnboardingPrompt.build(ObLine.NAME, "Moss", listOf("focus", "sleep")).text
        assertTrue(p.contains("Moss"))
        assertTrue(p.contains("focusing"))
        assertTrue(p.contains("sleeping better"))
        assertFalse(p.contains("scrolling less"))
        assertTrue(Persona.tokens(p) < Persona.PROMPT_MAX_TOKENS)
        assertTrue(p.contains("two short sentences"))
        dashes.forEach { assertFalse(p.substringAfter("Moment:").contains(it)) }
    }

    @Test fun promptCleansOddName() {
        assertTrue(OnboardingPrompt.build(ObLine.HOME, "12 \uD83D\uDE00", emptyList()).text.contains("calls you Pomo"))
    }

    @Test fun everyPromptKindFitsOnPhone() {
        ObLine.values().forEach { k ->
            val t = OnboardingPrompt.build(k, "Moss", OnboardingCopy.GOALS.map { it.id }, "Help me focus for 25 minutes").text
            assertTrue(k.name, Persona.tokens(t) < 1_500)
        }
    }

    private val icons = (0 until 6).map { HauntChase.P(50f + (it % 3) * 90f, 50f + (it / 3) * 90f) }

    @Test fun chaseIgnoresFarTouch() = assertTrue(HauntChase.run(icons, 1, HauntChase.P(500f, 500f), 70f, 300f, 200f).isEmpty())

    @Test fun chaseKeepsEveryOffsetInsideStageAndMoversCapped() {
        for (touch in listOf(HauntChase.P(100f, 50f), HauntChase.P(140f, 80f), HauntChase.P(140f, 20f), HauntChase.P(60f, 60f))) {
            val r = HauntChase.run(icons, 1, touch, 70f, 300f, 200f)
            assertTrue(r.size <= HauntChase.MAX_MOVERS)
            r.forEach { (i, o) ->
                val x = icons[i].x + o.x; val y = icons[i].y + o.y
                assertTrue("x $x", x in 35f..265f)
                assertTrue("y $y", y in 35f..165f)
            }
        }
    }

    @Test fun chaseRunsAwayFromFinger() {
        val r = HauntChase.run(icons, 1, HauntChase.P(110f, 50f), 70f, 300f, 200f)
        assertTrue(r.getValue(1).x > 0f)
    }

    @Test fun chaseHandlesBadIndex() = assertTrue(HauntChase.run(icons, 9, HauntChase.P(0f, 0f), 70f, 300f, 200f).isEmpty())

    @Test fun checklistRules() {
        val base = ChecklistState(true, true, false, 0, 0, false, false)
        val items = Onboarding.checklist(base)
        assertEquals(5, items.size)
        assertEquals(2, items.count { it.done })
        assertEquals(6, Onboarding.checklist(base.copy(homeSkipped = true)).size)
        assertTrue(Onboarding.checklist(base.copy(hauntedCount = 1)).first { it.id == "haunt" }.done)
        assertTrue(Onboarding.checklist(base.copy(limitsCount = 2)).first { it.id == "limit" }.done)
        assertTrue(Onboarding.checklist(base.copy(answered = true)).first { it.id == "ask" }.done)
        assertTrue(Onboarding.checklist(base.copy(homeSkipped = true, homeHeld = true)).first { it.id == "home" }.done)
    }

    @Test fun resumeRules() {
        assertEquals(ObStep.HELLO, Onboarding.resumeStep(meta(), all))
        assertEquals(ObStep.HELLO, Onboarding.resumeStep(meta("ob.step" to "x"), all))
        assertEquals(ObStep.HELLO, Onboarding.resumeStep(meta("ob.step" to "12"), all))
        assertEquals(ObStep.LOOK, Onboarding.resumeStep(meta("ob.step" to "4"), all))
        assertEquals(ObStep.ANSWER, Onboarding.resumeStep(meta("ob.step" to "7"), all - ObStep.HAUNT))
    }

    @Test fun goalsStoredInFixedOrder() = assertEquals(listOf("scroll", "sleep", "time"), Onboarding.storeGoals(listOf("time", "scroll", "sleep")))

    @Test fun chipsFollowGoals() {
        assertEquals(listOf("What can you do?"), OnboardingCopy.chipsFor(emptyList()).map { it.text })
        assertEquals(3, OnboardingCopy.chipsFor(listOf("scroll", "focus", "sleep", "tasks")).size)
        assertTrue(OnboardingCopy.chipsFor(listOf("find")).first().local)
    }

    @Test fun copyHasNoDashesArrowsOrBrands() {
        val brands = listOf("google", "gemini", "firebase", "chatgpt", "openai", "instagram", "whatsapp", "youtube", "tiktok", "facebook", "snapchat", "netflix", "twitter", "samsung", "xiaomi", "redmi", "pixel")
        OnboardingCopy.all().forEach { s ->
            dashes.forEach { assertFalse(s, s.contains(it)) }
            brands.forEach { assertFalse(s, s.lowercase().contains(it)) }
        }
    }

    @Test fun deleteAllClearsOnboardingKeys() {
        val store = InMemoryStore()
        store.setMeta("ob.done", "1"); store.setMeta("ob.pomo_name", "Moss"); store.setMeta("ob.skip.mic", "1"); store.setMeta("other", "keep")
        DeleteAll.run(InMemoryMemoryStore(), store, InMemoryHelperStore(), InMemoryTaskStore())
        assertNull(store.meta("ob.done")); assertNull(store.meta("ob.pomo_name")); assertNull(store.meta("ob.skip.mic"))
        assertEquals("keep", store.meta("other"))
    }

    @Test fun devicePromptCarriesTheNameOnlyWhenChosen() {
        val named = DevicePromptBuilder.build(LineKind.PEEK, "morning", "weekday", "", "today=5", "", emptyList(), "Moss").text
        assertTrue(named.contains("calls you Moss"))
        assertFalse(DevicePromptBuilder.build(LineKind.PEEK, "morning", "weekday", "", "today=5", "", emptyList(), "Pomo").text.contains("calls you"))
    }

    @Test fun peekAndUsageReplyAreLiveOrPlainFacts() {
        assertEquals("Today 12 min.", FactLines.of(LineKind.PEEK, mapOf("today" to "12")))
        assertNull(FactLines.of(LineKind.PEEK, mapOf("cards" to "nothing is waiting")))
        assertEquals("Today 90 min.", FactLines.of(LineKind.USAGE_REPLY, mapOf("today" to "90")))
        assertEquals(CloudMode.NEVER, LineKind.PEEK.cloud)
        assertEquals(CloudMode.NEVER, LineKind.USAGE_REPLY.cloud)
        assertEquals("Screen time today", com.ajstudio.pomodecklauncher.chat.USAGE_HEAD)
    }}
