package com.ajstudio.pomodecklauncher.chat

import java.time.Instant
import java.time.ZoneId

enum class PeekKind { FOCUS, CALM }

/** One card in the peek panel. [needsAccess] marks the Usage access ask, so the panel knows what Turn on does. */
data class PeekCard(
    val kind: PeekKind, val title: String, val body: String,
    val primary: String?, val secondary: String?, val needsAccess: Boolean = false,
)

/** What the panel shows as its answer. [msgId] is set when the text lives in the day's Quick asks thread. */
data class PeekAnswer(val text: String, val surface: Surface?, val msgId: Long?)

/** Everything the panel holds. Leaving drops all of it, so the next open is fresh. */
data class PeekUi(val cards: List<PeekCard>? = null, val answer: PeekAnswer? = null, val asking: Boolean = false) {
    fun leave() = PeekUi()
    fun dismiss(kind: PeekKind) = copy(cards = cards?.filter { it.kind != kind })
}

/** Panel keys. Everything is under "peek." so Delete everything clears it (DeleteAll calls clearMeta("peek.")). */
object PeekSettings {
    const val THREAD = "peek.thread"
    fun dismissKey(k: PeekKind) = "peek.dismissed." + k.name.lowercase()
    fun dismissedToday(meta: (String) -> String?, today: String): Set<PeekKind> =
        PeekKind.values().filter { meta(dismissKey(it)) == today }.toSet()
}

/** All quick asks from the panel share one rolling thread per day. */
object PeekThreads {
    const val TITLE = "Quick asks"
    fun dayKey(now: Long, zone: ZoneId): String = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()
    fun stored(day: String, id: Long) = "$day:$id"
    /** The stored thread id when it is from today and still exists, else null (make a new one). */
    fun reuse(stored: String?, today: String, existing: Set<Long>): Long? {
        val i = stored?.lastIndexOf(':') ?: return null
        if (i <= 0 || stored.substring(0, i) != today) return null
        return stored.substring(i + 1).toLongOrNull()?.takeIf { it in existing }
    }
}

/** Rules-only cards for this slice. The on-device model is not needed, so both test phones show the same. */
object PeekCards {
    private const val MAX = 3

    private fun time(min: Int) = if (min >= 60) "${min / 60}h ${min % 60}m" else "$min min"

    /** [todayMin] is null when Usage access is off. */
    fun pick(goal: String?, nextStep: String?, todayMin: Int?, dismissed: Set<PeekKind>): List<PeekCard> {
        val out = ArrayList<PeekCard>()
        val g = goal?.trim()?.takeIf { it.isNotEmpty() }
        if (g != null && PeekKind.FOCUS !in dismissed) {
            val title = if (g.length > 40) g.take(37) + "..." else g
            out += PeekCard(PeekKind.FOCUS, title, nextStep?.trim()?.takeIf { it.isNotEmpty() } ?: "Want to start with 25 quiet minutes?", "Start 25 min", "Not now")
        }
        if (PeekKind.CALM !in dismissed) {
            out += if (todayMin != null) PeekCard(PeekKind.CALM, "Nothing needs you", "${time(todayMin)} on the phone so far.", null, null)
            else PeekCard(PeekKind.CALM, "All quiet", "Turn on Usage access and I can show your day.", "Turn on", "Not now", needsAccess = true)
        }
        return out.take(MAX)
    }

    fun line(cards: List<PeekCard>, todayMin: Int?): String = when {
        cards.any { it.kind == PeekKind.FOCUS } -> "Ready when you are."
        cards.any { it.kind == PeekKind.CALM && !it.needsAccess } -> "I'm here if you need me."   // the calm card already says the time
        todayMin != null -> "Nothing needs you. ${time(todayMin)} on the phone so far."
        else -> "All quiet. What do you need?"
    }

    /** The timer tool asks for Confirm before the clock app opens, so nothing starts on the first tap. */
    fun startCall(goal: String) = ToolCall("timer", mapOf("minutes" to "25", "label" to goal.take(40)))
}
