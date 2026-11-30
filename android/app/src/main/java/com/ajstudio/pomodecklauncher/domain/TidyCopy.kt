package com.ajstudio.pomodecklauncher.domain

/**
 * v1.6 T1: rule-built tidy lines. Written on the phone only, never by the cloud.
 * Every claim comes from a fact in the choice. Plain words, no em dashes, no arrows.
 */
object TidyCopy {
    private fun kindWord(k: String) = when (k) {
        AppKind.VIDEO.name -> "a video app"
        AppKind.SOCIAL.name -> "a social app"
        AppKind.GAME.name -> "a game"
        AppKind.NEWS.name -> "a news app"
        AppKind.SHOPPING.name -> "a shopping app"
        else -> null
    }

    private fun name(f: Map<String, String>) =
        f["label"]?.filter { !it.isISOControl() }?.trim()?.take(40)?.ifBlank { null } ?: "this app"

    private fun n(f: Map<String, String>, k: String) = f[k]?.toIntOrNull() ?: 0

    /** What the data shows, as one sentence. Empty when no fact is strong enough to state. */
    private fun reason(w: TidyWhy): String {
        val f = w.facts
        val who = name(f)
        return when {
            w.rule == Tidy.WHY_LATE && n(f, "late") >= 5 ->
                "$who took about ${n(f, "late")} minutes a night after bedtime this week."
            w.rule == Tidy.WHY_CHECKS && n(f, "opens") >= 1 ->
                "You opened $who about ${n(f, "opens")} times a day this week."
            n(f, "min") >= 1 -> "$who took about ${n(f, "min")} minutes a day this week."
            else -> ""
        }
    }

    /** Line for a choice that waits for a tap. */
    fun suggest(c: TidyChoice): String {
        val who = name(c.why.facts)
        val r = reason(c.why)
        val kind = kindWord(c.why.facts["kind"].orEmpty())?.let { " It looks like $it." } ?: ""
        return listOf(r, kind.trim(), "Want me to make $who run away a little?").filter { it.isNotBlank() }.joinToString(" ")
    }

    /** Line after a change was made. Always names the change and says Undo is there. */
    fun applied(c: TidyChoice): String {
        val who = name(c.why.facts)
        val r = reason(c.why)
        return listOf("I made $who run away a little.", r, "Undo is one tap.").filter { it.isNotBlank() }.joinToString(" ")
    }

    fun forChoice(c: TidyChoice): String = if (c.action == TidyAction.SUGGEST) suggest(c) else applied(c)
}
