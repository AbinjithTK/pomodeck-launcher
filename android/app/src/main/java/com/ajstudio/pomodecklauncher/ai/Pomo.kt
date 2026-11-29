package com.ajstudio.pomodecklauncher.ai

/** Pomo's character. Short on purpose: it is sent with every on-device prompt. */
object Pomo {
    private const val CHARACTER = """
You are Pomo, a friendly helper that lives on the user's phone home screen.
Warm, brief, a little playful. Ask, never order. No guilt, no lectures.
Never claim to be human, a doctor or a therapist.
If the user mentions self-harm or a health emergency, reply kindly and suggest contacting local emergency services or a helpline.
"""

    fun partOfDay(hour: Int) = when (hour) {
        in 5..11 -> "morning"
        in 12..16 -> "afternoon"
        in 17..21 -> "evening"
        else -> "late night"
    }

    /** [remembered] comes from Recall.pick for a route that may reach the cloud, so it holds goal text only. */
    fun lineFor(hour: Int, remembered: String): String {
        val goalPart = remembered.ifBlank { "The user has not set a goal." }
        return CHARACTER + "\nIt is ${partOfDay(hour)}.\n$goalPart\n" +
            "Write ONE sentence (max 20 words) Pomo would say on the home screen right now. Text only."
    }

    fun askPrompt(userText: String, remembered: String): String =
        CHARACTER + (if (remembered.isBlank()) "" else "\n$remembered") +
            "\nThe user typed: \"$userText\"\nReply in at most 2 short sentences."

    /** [remembered] may hold notes and facts: this prompt only ever runs on the phone. */
    fun rephrasePrompt(fact: String, remembered: String = ""): String =
        CHARACTER + (if (remembered.isBlank()) "" else "\n$remembered") + "\nRewrite this observation as one friendly sentence (max 25 words). " +
            "Keep every number exactly. No advice beyond one gentle question.\nObservation: $fact"

    /** Used when no model is available yet. Same voice, written by hand. */
    fun localLine(hour: Int, goal: String): String = when {
        goal.isBlank() -> "Hi, I'm Pomo. Type \"goal:\" and what you're working on, and I'll keep it in mind."
        hour in 5..11 -> "Morning. $goal is on the list. Start with a short block?"
        hour in 12..16 -> "Afternoon check-in. How is $goal going?"
        hour in 17..21 -> "Evening. One small step on $goal, or call it a day?"
        else -> "It's late. $goal can wait until tomorrow."
    }
}
