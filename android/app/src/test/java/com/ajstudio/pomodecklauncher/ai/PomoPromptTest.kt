package com.ajstudio.pomodecklauncher.ai

import com.ajstudio.pomodecklauncher.domain.Persona
import org.junit.Assert.assertTrue
import org.junit.Test

class PomoPromptTest {
    @Test fun `home line, ask and rephrase prompts start with the persona and stay under budget`() {
        val mem = "What Pomo remembers:\n" + "- goal text ".repeat(20)
        val prompts = listOf(
            Pomo.lineFor(9, mem),
            Pomo.askPrompt("x".repeat(500), mem),
            Pomo.rephrasePrompt("y".repeat(300), mem),
        )
        for (p in prompts) {
            assertTrue(p.startsWith(Persona.TEXT))
            assertTrue(Persona.tokens(p) < Persona.PROMPT_MAX_TOKENS)
        }
    }
}
