package com.ajstudio.pomodecklauncher.domain

/** Whether a kind of line may ever use the cloud lane. Usage lines never do. */
enum class CloudMode { NEVER, ALWAYS, FLAG }

/**
 * Every moment where Pomo speaks in its own voice. [fact] says a plain fact line from real numbers may stand in when no model can run.
 * [cloud] says whether the cloud lane (time of day, day type and goal only, never usage) may write it.
 */
enum class LineKind(
    val fact: Boolean, val cloud: CloudMode, val moment: String, val cloudMoment: String,
    val words: Int = 25, val outTokens: Int = 96, val cache: Boolean = false,
) {

    GREETING(false, CloudMode.ALWAYS, "the person just opened the home screen", "the person just opened the home screen", cache = true),
    CHECKIN(true, CloudMode.NEVER, "a gentle check-in about a pattern in how the phone was used", "", cache = true),
    INSIGHT(true, CloudMode.NEVER, "something Pomo noticed about how the phone is used", "", cache = true),
    LAYOUT(true, CloudMode.NEVER, "an offer to move a few apps so page 1 is calmer; the moves are shown separately", "", cache = true),
    PAUSE(true, CloudMode.NEVER, "the person opened an app after passing the daily limit they set; ask if they want to do something else", ""),
    PEEK(true, CloudMode.NEVER, "a short header for the small floating panel", "", cache = true),
    GHOST(true, CloudMode.NEVER, "the person tapped an app they have not opened for a long time", ""),
    HELPER_REST(true, CloudMode.NEVER, "the person's own reminder asks whether to give an app a rest", ""),
    USAGE_REPLY(true, CloudMode.NEVER, "the person asked how much time they spent on the phone", "", cache = true),
    PAGE_READING(true, CloudMode.NEVER, "a short reading of the usage page the person is looking at", "", words = 40, outTokens = 160, cache = true),
    HAUNT_DODGE(false, CloudMode.FLAG, "the person tapped a haunted app and its icon ran away", "the person tapped a haunted app and its icon ran away"),
    HAUNT_OFFER(false, CloudMode.FLAG, "the person long-pressed an app; ask if they want it haunted so it slips away before opening", "the person long-pressed an app; ask if they want it haunted"),
    HAUNT_HAUNTED(false, CloudMode.FLAG, "the person long-pressed an app that is haunted; ask whether to open it or leave it", "the person long-pressed a haunted app; ask whether to open it"),
    HAUNT_RESTING(false, CloudMode.FLAG, "the person tapped a haunted app that is resting; ask if they want to open it anyway", "the person tapped a haunted app that is resting; ask if they want to open it anyway"),
    HAUNT_OPENED(false, CloudMode.FLAG, "the haunted app is opening after the third tap", "the haunted app is opening after the third tap"),
    HAUNT_GAVE_UP(false, CloudMode.FLAG, "the person tapped a haunted app and then walked away without opening it", "the person walked away from a haunted app without opening it"),
    HAUNT_ON(false, CloudMode.FLAG, "the person just turned haunting on for an app", "the person just turned haunting on for an app"),
    HAUNT_OFF(false, CloudMode.FLAG, "the person just turned haunting off for an app", "the person just turned haunting off for an app");

    /** May carry the opt-in usage summary to the cloud: the usage kinds and the greeting. Haunt lines never do. */
    val takesUsage get() = fact || this == GREETING
}

/** A prompt that may hold usage data. Only the on-phone call takes it. */
@JvmInline value class DevicePrompt(val text: String)

/** A prompt for the cloud call. Only [CloudPromptBuilder] makes one, and it has no way to carry usage data. */
@JvmInline value class CloudPrompt(val text: String)

object DevicePromptBuilder {
    const val RECALL_CAP = 600
    const val FACTS_CAP = 300

    fun build(
        kind: LineKind, partOfDay: String, dayType: String, digestText: String, factsText: String,
        remembered: String, recent: List<String>, pomoName: String = "",
    ): DevicePrompt {
        val sb = StringBuilder(Persona.TEXT)
        // The name the person gave Pomo in setup. Only the name, never anything else from setup.
        if (pomoName.isNotBlank() && pomoName != "Pomo") sb.append("\nThe person calls you ").append(pomoName.take(16)).append(".")
        sb.append("\nIt is $partOfDay. $dayType.\n")
        if (digestText.isNotBlank() || factsText.isNotBlank()) {
            sb.append("Use only these facts. They stay on this phone.\n")
            if (digestText.isNotBlank()) sb.append(digestText.take(UsageDigest.MAX_CHARS)).append('\n')
            if (factsText.isNotBlank()) sb.append(factsText.take(FACTS_CAP)).append('\n')
        }
        if (remembered.isNotBlank()) sb.append(remembered.take(RECALL_CAP)).append('\n')
        val rec = recent.takeLast(3).map { it.replace('\n', ' ').take(100) }
        if (rec.isNotEmpty()) sb.append("Pomo said recently (do not repeat): ").append(rec.joinToString(" / ") { "\"$it\"" }).append('\n')
        sb.append("Moment: ${kind.moment}.\n")
        sb.append("Write ONE sentence, ${kind.words} words at most. Keep every number exactly as given. Mention at most one number. ")
        sb.append("Ask, never order. No medical or guilt wording. Text only.")
        return DevicePrompt(sb.toString())
    }
}

/** The only things the cloud lane may know. There is deliberately no field for a number, an app name, a note or an earlier line. */
class CloudContext(val kind: LineKind, val partOfDay: String, val dayType: String, val goal: String = "", val tapWord: String = "")

object CloudPromptBuilder {
    val PLACEHOLDERS = setOf("{app}", "{min}")

    /** The same prompt with the person's opt-in usage summary added. Only the usage kinds and the greeting take it. */
    fun withUsage(c: CloudContext, u: CloudUsage): CloudPrompt {
        require(c.kind.takesUsage) { "${c.kind} never takes a usage summary" }
        val sb = StringBuilder(Persona.TEXT)
        sb.append("\nIt is ${c.partOfDay}. ${c.dayType}.\n")
        sb.append(c.goal.ifBlank { "The user has not set a goal." }).append('\n')
        sb.append(u.text).append('\n')
        sb.append("Moment: ${c.kind.cloudMoment.ifBlank { c.kind.moment }}.\n")
        sb.append("Write ONE short sentence. Mention at most one number, exactly as given. Ask, never order. Text only.")
        return CloudPrompt(sb.toString())
    }

    fun build(c: CloudContext): CloudPrompt {
        require(c.kind.cloud != CloudMode.NEVER) { "${c.kind} has no cloud lane" }
        val sb = StringBuilder(Persona.TEXT)
        sb.append("\nIt is ${c.partOfDay}. ${c.dayType}.\n")
        sb.append(c.goal.ifBlank { "The user has not set a goal." }).append('\n')
        sb.append("Moment: ${c.kind.cloudMoment}")
        if (c.tapWord.isNotBlank()) sb.append(" (the ${c.tapWord} tap)")
        sb.append(".\n")
        if (c.kind != LineKind.GREETING) sb.append("You may write {app} where the app name goes. Do not write any other braces and no digits.\n")
        sb.append("Write ONE short sentence. Ask, never order. Text only.")
        return CloudPrompt(sb.toString())
    }
}

/** The checks every reply must pass before it is shown. A failing reply is dropped, never patched. */
object LineChecks {
    private val NUM = Regex("\\d+")
    // Both braces escaped: Android's regex engine rejects a bare "}" that the desktop JVM accepts.
    private val BRACES = Regex("\\{[a-z]+\\}")
    private val BANNED_PUNCT = listOf("\u2014", "\u2013", "\u2192", "\u2190", "->", "=>", "<-")
    private val HUMAN = Regex("\\b(i am|i'm|as) (a |an )?(human|doctor|therapist|nurse|person)\\b", RegexOption.IGNORE_CASE)
    private val BRANDS = listOf("google", "gemini", "firebase", "chatgpt", "openai", "instagram", "whatsapp", "youtube", "tiktok", "facebook", "snapchat", "netflix", "twitter", "samsung", "xiaomi", "redmi")

    fun numbersIn(s: String): Set<String> = NUM.findAll(s).map { it.value.trimStart('0').ifEmpty { "0" } }.toSet()

    private fun hasEmoji(s: String) = s.codePoints().anyMatch { it >= 0x1F000 || it in 0x2600..0x27BF || it in 0x2B00..0x2BFF || it == 0xFE0F }

    private fun sentences(s: String) = s.split(Regex("(?<=[.!?])\\s+")).count { it.isNotBlank() }

    /**
     * Returns the cleaned text, or null when any check fails.
     * [allowedNumbers] are the numbers in the facts that were sent. [allowedLabels] are the app names in them.
     * [knownLabels] are every app name on the phone: one that is not allowed and shows up in the reply is a made-up detail.
     */
    fun accept(
        raw: String, allowedNumbers: Set<String>, allowedLabels: Set<String> = emptySet(), knownLabels: Set<String> = emptySet(),
        allowedPlaceholders: Set<String> = emptySet(), maxChars: Int = 160, maxSentences: Int = 2,
    ): String? {
        val t = raw.trim().trim('"', '\u201C', '\u201D').replace(Regex("\\s*\\n+\\s*"), " ").replace(Regex(" {2,}"), " ").trim()
        if (t.length !in 8..maxChars) return null
        if (sentences(t) > maxSentences) return null
        if (BANNED_PUNCT.any { t.contains(it) } || hasEmoji(t)) return null
        if (HUMAN.containsMatchIn(t)) return null
        val ph = BRACES.findAll(t).map { it.value }.toSet()
        if (!allowedPlaceholders.containsAll(ph)) return null
        // Digits are checked on the text with placeholders and allowed app names taken out (a name can hold a number).
        var rest = t
        allowedLabels.filter { it.isNotBlank() }.sortedByDescending { it.length }.forEach { rest = rest.replace(it, " ", ignoreCase = true) }
        if (!allowedNumbers.containsAll(numbersIn(rest))) return null
        val lower = rest.lowercase()
        if (BRANDS.any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(lower) }) return null
        for (k in knownLabels) {
            if (k.length < 3 || allowedLabels.any { it.equals(k, true) }) continue
            if (Regex("\\b${Regex.escape(k)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(rest)) return null
        }
        return t
    }

    /** Fills {app} and {min} from the phone's own values. Null when one is left unfilled. */
    fun fill(text: String, fills: Map<String, String>): String? {
        var out = text
        fills.forEach { (k, v) -> out = out.replace(k, v) }
        return if (BRACES.containsMatchIn(out)) null else out
    }
}

/**
 * Plain facts, stated with the real numbers and nothing else. Used when no model can write the line.
 * They have no personality: no first person, no question, no exclamation. This is option (a) of the spec.
 */
object FactLines {
    private fun cap(s: String?) = s.orEmpty().replaceFirstChar { it.uppercase() }

    fun of(kind: LineKind, f: Map<String, String>): String? {
        fun g(k: String) = f[k]?.takeIf { it.isNotBlank() }
        return when (kind) {
            LineKind.CHECKIN -> when (g("rule")) {
                TimeWaste.LATE_NIGHT -> if (g("label") != null && g("min") != null) "${cap(g("label"))}: about ${g("min")} min tonight." else null
                TimeWaste.REOPEN -> if (g("label") != null && g("n") != null) "${cap(g("label"))}: opened ${g("n")} times in a short while." else null
                TimeWaste.LONG_SESSION -> if (g("label") != null && g("min") != null) "${cap(g("label"))}: open about ${g("min")} min in one go." else null
                TimeWaste.HEAVY_DAY -> if (g("min") != null && g("avg") != null) "Today ${g("min")} min. Usual ${g("avg")} min." else null
                else -> g("text")
            }
            LineKind.INSIGHT -> g("text")
            LineKind.LAYOUT -> g("moves")
            LineKind.PAUSE -> if (g("label") != null && g("min") != null) "${g("min")} min of ${g("label")} today." + (g("limit")?.let { " Limit $it min." } ?: "") else null
            LineKind.GHOST -> g("label")?.let { l -> g("month")?.let { "$l: last opened in $it." } ?: "$l: not opened in over two months." }
            LineKind.HELPER_REST -> if (g("label") != null && g("week") != null) "${g("label")}: ${g("week")} min this week." else null
            LineKind.PAGE_READING -> g("line")
            LineKind.PEEK, LineKind.USAGE_REPLY -> g("today")?.let { t ->
                "Today $t min." + (g("usual")?.let { " Usual by now $it min." } ?: "") + (if (kind == LineKind.PAGE_READING) g("extra")?.let { " $it" }.orEmpty() else "")
            }
            else -> null
        }
    }

    /** The digest numbers as facts for the lines above. */
    fun digestFacts(d: UsageDigest): Map<String, String> = buildMap {
        put("today", d.todayMin.toString())
        d.usualMin?.let { put("usual", it.toString()) }
    }
}
