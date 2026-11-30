package com.ajstudio.pomodecklauncher.domain

/**
 * A saved name for one app on one profile. The person's own apps keep the plain component name, so layouts saved
 * before work profiles existed still resolve. An app in another profile (work) gets the profile's serial number added.
 */
object AppKey {
    fun of(flat: String, work: Long?): String = if (work == null) flat else "$flat@$work"
    fun flat(key: String): String = if (key.contains('@')) key.substringBeforeLast('@') else key
    /** The profile serial, or null for the person's own profile (and for anything unreadable). */
    fun work(key: String): Long? = if (key.contains('@')) key.substringAfterLast('@').toLongOrNull() else null
}

/** When Pomo offers to become the home app. Asked once; the Deck keeps a quiet row after that. */
object HomePrompt {
    const val ASKED_KEY = "home.asked"
    const val LINE = "Want PomoDeck as your home screen? You can change it back any time in your phone settings."

    /** Not already home, never asked before, and not on the very first visit. */
    fun shouldAsk(isHome: Boolean, asked: Boolean, visits: Int): Boolean = !isHome && !asked && visits >= 2

    /** The Deck row stays until PomoDeck is the home app. */
    fun deckRow(isHome: Boolean): Boolean = !isHome
}

/** How often each app was opened from this launcher. Local only, no Usage access. Cleared by "Delete everything". */
object LaunchCounts {
    const val KEY = "launch.counts"
    const val MAX_APPS = 300

    fun decode(text: String?): Map<String, Int> {
        if (text.isNullOrBlank()) return emptyMap()
        val m = LinkedHashMap<String, Int>()
        for (line in text.lines()) {
            val i = line.lastIndexOf('\t')
            if (i <= 0) continue
            val n = line.substring(i + 1).toIntOrNull() ?: continue
            if (n > 0) m[line.substring(0, i)] = n
        }
        return m
    }

    fun encode(m: Map<String, Int>): String = m.entries.joinToString("\n") { it.key + "\t" + it.value }

    /** One more open. Past [MAX_APPS] apps the least opened one is dropped. */
    fun bump(m: Map<String, Int>, key: String): Map<String, Int> {
        val next = LinkedHashMap(m)
        next[key] = (next[key] ?: 0) + 1
        if (next.size > MAX_APPS) next.entries.filter { it.key != key }.minByOrNull { it.value }?.let { next.remove(it.key) }
        return next
    }
}

/** What the grid draws first, and the small saved list that lets it show before the phone's app list returns. */
object StartupOrder {
    /** Dock first, then page one, then the rest. Each app once. */
    fun <T> order(dock: List<T>, grid: List<T>, pageOne: Int): List<T> =
        (dock + grid.take(pageOne) + grid.drop(pageOne)).distinct()

    /** Saved names only: a label and the app key, one per line. */
    fun encodeCache(items: List<Pair<String, String>>): String = items.joinToString("\n") { it.first.replace('\t', ' ').replace('\n', ' ') + "\t" + it.second }

    fun decodeCache(text: String?): List<Pair<String, String>> =
        text.orEmpty().lines().mapNotNull { l -> l.indexOf('\t').takeIf { it > 0 }?.let { l.substring(0, it) to l.substring(it + 1) } }
            .filter { it.second.isNotBlank() }
}
