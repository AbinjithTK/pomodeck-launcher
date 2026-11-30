package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SayTypingTest {
    @Test fun typingTimeFollowsTextLength() {
        val s = Say("Hi, I'm Pomo.", Kind.IDLE, at = 1_000L)
        assertEquals(13 * TYPE_MS, s.typingMs())
    }
}
