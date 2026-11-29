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

    fun lineFor(hour: Int, goal: String): String {
        val goalPart = if (goal.isBlank()) "The user has not set a goal." else "The user's goal: $goal."
        return CHARACTER + "\nIt is ${partOfDay(hour)}. $goalPart\n" +
            "Write ONE sentence (max 20 words) Pomo would say on the home screen right now. Text only."
    }

    fun askPrompt(userText: String, goal: String): String =
        CHARACTER + (if (goal.isBlank()) "" else "\nThe user's goal: $goal.") +
            "\nThe user typed: \"$userText\"\nReply in at most 2 short sentences."

    fun rephrasePrompt(fact: String): String =
        CHARACTER + "\nRewrite this observation as one friendly sentence (max 25 words). " +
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
