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
data class PeekAnswer(val text: String, val surface: Surface?, val msgId: Long?) {
    /** False when the card already draws the same line, so the panel never shows it twice. */
    val showText: Boolean get() = surface?.nodes?.values?.none { it.props.optString("text") == text || it.props.optString("title") == text } ?: true
}

/** Swipe toward the panel edge closes it: a drag over a quarter of its width, or a fling. */
object PeekSwipe {
    const val FRACTION = 0.25f
    const val FLING_PX_PER_S = 1200f
    /** [dx] and [velocityX] are signed screen values (right is positive). [rightSide] is the edge the panel sits on. */
    fun closes(dx: Float, velocityX: Float, panelWidth: Float, rightSide: Boolean): Boolean {
        val toEdge = if (rightSide) dx else -dx
        val fling = if (rightSide) velocityX else -velocityX
        return toEdge >= panelWidth * FRACTION || fling >= FLING_PX_PER_S
    }
}

/** An ask can add later Pomo lines to its thread (a Send, a failure line). The panel follows the newest one. */
object PeekFollow {
    fun newest(messages: List<Pair<Long, String>>, fromId: Long): Long? =
        messages.lastOrNull { it.second == "pomo" && it.first >= fromId }?.first
}

/** Everything the panel holds. Leaving drops all of it, so the next open is fresh. */
data class PeekUi(val cards: List<PeekCard>? = null, val answer: PeekAnswer? = null, val asking: Boolean = false) {
    fun leave() = PeekUi()
    fun dismiss(kind: PeekKind) = copy(cards = cards?.filter { it.kind != kind })
}

/** Panel keys. Everything is under "peek." so Delete everything clears it (DeleteAll calls clearMeta("peek.")). */
object PeekSettings {
    const val THREAD = "peek.thread"
    /** Time a round was started from the panel. Under "peek." so Delete everything clears it. */
    const val ROUND = "peek.round"
    const val ROUND_MS = 25 * 60_000L
    fun roundRunning(meta: (String) -> String?, now: Long): Boolean =
        meta(ROUND)?.toLongOrNull()?.let { now - it in 0 until ROUND_MS } ?: false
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
    fun pick(goal: String?, nextStep: String?, todayMin: Int?, dismissed: Set<PeekKind>, roundRunning: Boolean = false): List<PeekCard> {
        val out = ArrayList<PeekCard>()
        val g = goal?.trim()?.takeIf { it.isNotEmpty() }
        if (g != null && PeekKind.FOCUS !in dismissed) {
            val title = if (g.length > 40) g.take(37) + "..." else g
            out += if (roundRunning) PeekCard(PeekKind.FOCUS, title, "A 25 minute round is running.", null, null)
            else PeekCard(PeekKind.FOCUS, title, nextStep?.trim()?.takeIf { it.isNotEmpty() } ?: "Want to start with 25 quiet minutes?", "Start 25 min", "Not now")
        }
        if (PeekKind.CALM !in dismissed) {
            out += if (todayMin != null) PeekCard(PeekKind.CALM, "Nothing needs you", "${time(todayMin)} on the phone so far.", null, null)
            else PeekCard(PeekKind.CALM, "All quiet", "Turn on Usage access and I can show your day.", "Turn on", "Not now", needsAccess = true)
        }
        return out.take(MAX)
    }

    /**
     * What the panel's header line may be written from: today's minutes (only with Usage access) and what the cards show.
     * The words are Pomo's, written live on the phone (LineKind.PEEK); with no model the plain "Today N min." stands in,
     * and with no Usage access and no model the header stays empty. No canned sentence.
     */
    fun headerFacts(cards: List<PeekCard>, todayMin: Int?): Map<String, String> = buildMap {
        todayMin?.let { put("today", it.toString()) }
        put("cards", when {
            cards.any { it.kind == PeekKind.FOCUS && it.primary == null } -> "a quiet round is running"
            cards.any { it.kind == PeekKind.FOCUS } -> "a goal is ready to start"
            else -> "nothing is waiting"
        })
    }
    /** The timer tool asks for Confirm before the clock app opens, so nothing starts on the first tap. */
    fun startCall(goal: String) = ToolCall("timer", mapOf("minutes" to "25", "label" to goal.take(40)))
}
