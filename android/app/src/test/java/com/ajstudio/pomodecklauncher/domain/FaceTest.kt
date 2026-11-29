package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceTest {
    @Test fun moodIdsMatchTheContract() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), FaceMood.values().map { it.id })
        assertEquals(FaceMood.SPOOKY, FaceMoods.pick(Mood.SPOOKY, false, false))
        assertEquals(FaceMood.CONCERNED, FaceMoods.pick(Mood.CONCERNED, false, false))
        assertEquals(FaceMood.SLEEPY, FaceMoods.pick(Mood.SLEEPY, false, false))
        assertEquals(FaceMood.HAPPY, FaceMoods.pick(Mood.HAPPY, false, false))
    }

    @Test fun plainLinesAndNoLineAreNeutral() {
        assertEquals(FaceMood.NEUTRAL, FaceMoods.pick(null, false, false))
        assertEquals(FaceMood.NEUTRAL, FaceMoods.pick(Mood.CALM, false, false))
        assertEquals(FaceMood.NEUTRAL, FaceMoods.pick(Mood.TALK, false, false))
    }

    @Test fun thinkingWhileWaitingAndListeningWhileVoiceIsOn() {
        assertEquals(FaceMood.THINKING, FaceMoods.pick(Mood.HAPPY, asking = true, listening = false))
        assertEquals(FaceMood.LISTENING, FaceMoods.pick(Mood.HAPPY, asking = true, listening = true))
    }

    @Test fun oldFaceMapsEveryLookToAClip() {
        val clips = FaceMood.values().map { FaceMoods.oldClip(it) }.toSet()
        assertTrue(clips.all { it in setOf("sleep", "wake", "done", "work") })
        assertEquals("sleep", FaceMoods.oldClip(FaceMood.SLEEPY))
        assertEquals("work", FaceMoods.oldClip(FaceMood.THINKING))
    }

    @Test fun visemesFollowLetters() {
        assertEquals(listOf(Visemes.MMM, Visemes.AAH, Visemes.LLL, Visemes.AAH), Visemes.forWord("mala").let { listOf(it[0], it[1], it[2], it[3]) })
        assertEquals(listOf(Visemes.THH, Visemes.EEE, Visemes.EEE), Visemes.forWord("the").let { listOf(it[0], it[1], it[1]) })
        assertEquals(listOf(Visemes.FFF, Visemes.OOO), Visemes.forWord("Fo"))
    }

    @Test fun repeatsMergeAndSymbolsAreSkipped() {
        assertEquals(listOf(Visemes.MMM, Visemes.AAH), Visemes.forWord("mmaa"))
        assertEquals(listOf(Visemes.AAH), Visemes.forWord("a-1!"))
        assertTrue(Visemes.forWord("123").isEmpty())
    }

    @Test fun everyShapeIsInsideTheEightValueRange() {
        val all = "The quick brown fox jumps over the lazy dog, five wizards".let(Visemes::words).flatMap(Visemes::forWord)
        assertTrue(all.all { it in 0..7 })
        assertFalse(all.isEmpty())
    }

    @Test fun wordsSplitOnSpacesAndPunctuation() {
        assertEquals(listOf("Hi", "I'm", "Pomo"), Visemes.words("Hi, I'm Pomo."))
    }

    @Test fun resetClosesTheMouth() {
        FaceSignal.mouth.value = Visemes.AAH; FaceSignal.talking.value = true
        FaceSignal.reset()
        assertEquals(Visemes.REST, FaceSignal.mouth.value)
        assertFalse(FaceSignal.talking.value)
    }

    @Test fun liveVoicePromptIsThePersonaAndNothingElse() {
        assertTrue(LivePrompt.TEXT.startsWith(Persona.TEXT))
        assertEquals(Persona.TEXT + LivePrompt.SUFFIX, LivePrompt.TEXT)
        val lower = LivePrompt.TEXT.lowercase()
        // The persona itself says it holds no usage; the suffix adds no data placeholders.
        assertFalse(LivePrompt.SUFFIX.lowercase().contains("goal"))
        assertFalse(LivePrompt.SUFFIX.lowercase().contains("memor"))
        assertFalse(LivePrompt.SUFFIX.lowercase().contains("usage"))
        assertFalse(lower.contains("$"))
        assertTrue(Persona.tokens(LivePrompt.TEXT) <= Persona.MAX_TOKENS + 40)
    }

    @Test fun switchesAreOffByDefault() {
        assertFalse(VoiceSwitch.speakOn { null })
        assertTrue(VoiceSwitch.speakOn { "1" })
    }

    @Test fun copyHasNoEmDashesOrArrows() {
        val all = listOf(VoiceCopy.SPEAK_ON, VoiceCopy.SPEAK_OFF, VoiceCopy.LIVE_ON, VoiceCopy.LIVE_OFF, VoiceCopy.LIVE_NEEDS_MIC,
            VoiceCopy.LIVE_CANT, VoiceCopy.LIVE_NOT_SET_UP, VoiceCopy.CHIP_LINE, LivePrompt.SUFFIX)
        assertTrue(all.none { it.contains('\u2014') || it.contains("->") || it.contains('\u2192') })
        assertTrue(VoiceCopy.LIVE_OFF.contains("cloud") && VoiceCopy.LIVE_ON.contains("cloud"))
    }
}
