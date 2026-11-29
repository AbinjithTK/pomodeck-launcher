package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.ui.SpeakCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakCueTest {
    @Test fun restDoesNotSwellAndOpenVowelsDo() {
        assertEquals(1f, SpeakCue.scale(Visemes.REST), 0f)
        assertTrue(SpeakCue.scale(Visemes.AAH) > SpeakCue.scale(Visemes.LLL))
        assertTrue(SpeakCue.scale(Visemes.AAH) <= 1.1f)
    }

    @Test fun typingTimeFollowsTextLength() {
        val s = Say("Hi, I'm Pomo.", Kind.IDLE, at = 1_000L)
        assertEquals(13 * TYPE_MS, s.typingMs())
    }
}
