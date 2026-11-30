package com.ajstudio.pomodecklauncher.ai

import com.ajstudio.pomodecklauncher.domain.Persona
import org.junit.Assert.assertTrue
import org.junit.Test

class PomoPromptTest {
    @Test fun `the typed ask prompt starts with the persona and stays under budget`() {
        val mem = "What Pomo remembers:\n" + "- goal text ".repeat(20)
        val prompts = listOf(
            Pomo.askPrompt("x".repeat(500), mem),
        )
        for (p in prompts) {
            assertTrue(p.startsWith(Persona.TEXT))
            assertTrue(Persona.tokens(p) < Persona.PROMPT_MAX_TOKENS)
        }
    }
}
