package com.ajstudio.pomodecklauncher.ai

/** Pomo's character. Short on purpose: it is sent with every on-device prompt. */
object Pomo {
    private val CHARACTER = com.ajstudio.pomodecklauncher.domain.Persona.TEXT

    fun partOfDay(hour: Int) = com.ajstudio.pomodecklauncher.domain.PartOfDay.of(hour)

    /** [usage] is the opt-in summary for a question the person chose to send to the cloud. Null keeps usage out. */
    fun askPrompt(userText: String, remembered: String, name: String = "", usage: com.ajstudio.pomodecklauncher.domain.CloudUsage? = null): String =
        CHARACTER + (if (name.isNotBlank() && name != "Pomo") "\nThe person calls you $name." else "") + (if (remembered.isBlank()) "" else "\n$remembered") +
            (if (usage == null) "" else "\n" + usage.text) +
            "\nThe user typed: \"$userText\"\nReply in at most 2 short sentences."
}
