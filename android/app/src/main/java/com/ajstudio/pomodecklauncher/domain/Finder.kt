package com.ajstudio.pomodecklauncher.domain

import java.time.Instant
import java.time.ZoneId

/**
 * What Pomo uses to run the swipe-down search. Pure, so it can be tested.
 * Nothing here leaves the phone.
 */
object Finder {
    /**
     * Ranks app labels against what was typed. Best first; non-matches are left out.
     * Start of the name beats start of a word, which beats anywhere inside, which beats
     * letters in order ("wsp" finds "WhatsApp"). Inside each of those, apps you open more come first (local counts).
     */
    fun <T> search(items: List<T>, query: String, uses: (T) -> Int = { 0 }, label: (T) -> String): List<T> {
        val q = plain(query.trim())
        if (q.isEmpty()) return items
        return items.mapNotNull { item ->
            val l = plain(label(item))
            val score = when {
                l.startsWith(q) -> 0
                l.split(' ', '-', '.', '_').any { it.startsWith(q) } -> 1
                l.contains(q) -> 2
                inOrder(l, q) -> 3
                else -> return@mapNotNull null
            }
            Triple(item, score, l)
        }.sortedWith(compareBy<Triple<T, Int, String>>({ it.second }, { -uses(it.first) }, { it.third })).map { it.first }
    }

    /** Lower case with accents removed, so "cafe" finds "Café". */
    internal fun plain(s: String): String =
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

    private fun inOrder(s: String, q: String): Boolean {
        var i = 0
        for (c in s) if (i < q.length && c == q[i]) i++
        return i == q.length
    }

    /**
     * Apps you tend to open around [hour], from your own recent sessions.
     * Opens in the same hour count double, the hour either side counts once.
     * [skip] keeps out apps Pomo should not push (haunted, ghosts, the dock).
     */
    fun picks(sessions: List<Session>, zone: ZoneId, hour: Int, skip: Set<String>, limit: Int = 4): List<String> {
        val score = HashMap<String, Int>()
        for (s in sessions) {
            if (s.pkg in skip) continue
            val h = Instant.ofEpochMilli(s.start).atZone(zone).hour
            val d = Math.floorMod(h - hour + 12, 24) - 12
            val w = when (d) { 0 -> 2; -1, 1 -> 1; else -> 0 }
            if (w > 0) score[s.pkg] = (score[s.pkg] ?: 0) + w
        }
        return score.entries.filter { it.value >= 2 }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit).map { it.key }
    }
}
