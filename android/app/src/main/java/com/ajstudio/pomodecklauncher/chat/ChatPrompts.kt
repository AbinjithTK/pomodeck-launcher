package com.ajstudio.pomodecklauncher.chat

import com.ajstudio.pomodecklauncher.domain.CloudUsage
import com.ajstudio.pomodecklauncher.domain.Persona

/**
 * What a model call is built from: the new message, at most two short lines the person typed earlier, and goal text.
 * Threads are for reading only. Nothing from usage, the app list, limits or Pomo's own earlier replies goes in.
 */
object ChatPrompts {
    const val MAX_CONTEXT = 2
    const val CONTEXT_CHARS = 120
    const val MESSAGE_CHARS = 600

    /** The person's last typed lines before this one, newest last, trimmed. Pomo's replies are never used (they can hold usage numbers). */
    fun context(previousUserLines: List<String>): List<String> =
        previousUserLines.map { it.replace('\n', ' ').trim().take(CONTEXT_CHARS) }.filter { it.isNotEmpty() }.takeLast(MAX_CONTEXT)

    /** [usage] is the person's opt-in summary; null while the switch is off, which is the only way it stays out. */
    private fun body(message: String, previousUserLines: List<String>, goalText: String, usage: CloudUsage? = null): String {
        val ctx = context(previousUserLines)
        return (if (goalText.isBlank()) "" else goalText.trim() + "\n") +
            (if (usage == null) "" else usage.text + "\n") +
            (if (ctx.isEmpty()) "" else "Earlier the person typed:\n" + ctx.joinToString("\n") { "- $it" } + "\n") +
            "The person now typed: \"" + message.replace('\n', ' ').trim().take(MESSAGE_CHARS) + "\""
    }

    /** Lane 2: ask Nano for one JSON object. [goalText] comes from memory that may be used on the phone. */
    fun onDevice(message: String, previousUserLines: List<String>, goalText: String, registry: ToolRegistry): String =
        Persona.TEXT + "\nChoose one tool for the request, or just talk.\nTools:\n" + registry.promptList() +
            "\n- say(text): answer in at most 2 short sentences\n" +
            "Reply with ONE JSON object only, like {\"tool\":\"open_app\",\"args\":{\"app\":\"Maps\"}}. No other text.\n" +
            body(message, previousUserLines, goalText)

    /** Lane 3: the cloud picks a function call itself, so the prompt only needs the message and goal text. */
    fun cloud(message: String, previousUserLines: List<String>, goalText: String, usage: CloudUsage? = null): String =
        Persona.TEXT + "\nIf the request matches one of the functions, call it. Otherwise answer in at most 2 short sentences.\n" +
            body(message, previousUserLines, goalText, usage)

    /** The side panel never opens a web search. When the cloud asks for one, the same message is asked again as plain text. */
    fun cloudText(message: String, previousUserLines: List<String>, goalText: String, usage: CloudUsage? = null): String =
        Persona.TEXT + "\nAnswer in at most 2 short sentences.\n" + body(message, previousUserLines, goalText, usage)

    /** Tool names, descriptions and argument names sent as function declarations. Static text: no installed apps, no usage. */
    fun cloudDeclarations(registry: ToolRegistry): List<Triple<String, String, List<Param>>> =
        registry.tools.map { Triple(it.name, it.description, it.params) }

    fun tokens(prompt: String) = Persona.tokens(prompt)
}
