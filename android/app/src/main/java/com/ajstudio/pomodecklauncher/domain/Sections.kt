package com.ajstudio.pomodecklauncher.domain

/** One named group on the first home page: a name and how many apps (one row, at most [Sections.ROW]). */
data class Sec(val name: String, val size: Int)

/** Which layout the first home page uses. Grid is the classic rows of apps. Saved order is the same in both. */
enum class HomeLayout { SECTIONS, GRID }

/**
 * Pure rules for the Sections layout. Sections are consecutive runs of the saved home order: the first
 * run is section one, and so on, so a layout switch never reorders anything. Only moving an app
 * between sections (or dragging it in edit mode) changes the saved order, and that is the person's own move.
 */
object Sections {
    const val ROW = 4
    const val MIN_CAP = 4
    const val DEFAULT_CAP = 8
    const val MAX_CAP = 12
    const val MAX_SECTIONS = 3
    const val MAX_NAME = 16
    val NAMES = listOf("Daily", "Work", "More")

    const val KEY = "home.sections"
    const val SEEN_KEY = "home.sections.seen"
    const val INTRO_LINE = "I put your main apps in short sections to keep home calm. Everything else is one swipe away."

    fun clampCap(v: Int) = v.coerceIn(MIN_CAP, MAX_CAP)

    /** How many apps page one holds: the Deck setting, cut to what [fitting] sections of one row can show. */
    fun cap(setting: Int, fitting: Int) = minOf(clampCap(setting), fitting.coerceIn(1, MAX_SECTIONS) * ROW)

    /** How many sections fit under the clock. Sizes are in one unit (dp): [avail] is the height below the clock. */
    fun fitting(avail: Float, header: Float, cell: Float, gap: Float, footer: Float): Int {
        var n = 1
        while (n < MAX_SECTIONS && (n + 1) * (header + cell) + n * gap + footer <= avail) n++
        return n
    }

    private fun nameAt(i: Int) = NAMES.getOrElse(i) { NAMES.last() }

    /** First time: [count] apps in rows of four, named Daily, Work, More. */
    fun seed(count: Int): List<Sec> =
        (0 until ((count.coerceAtLeast(0) + ROW - 1) / ROW).coerceAtMost(MAX_SECTIONS)).map { i ->
            Sec(nameAt(i), minOf(ROW, count - i * ROW))
        }

    /** Make [stored] describe exactly [count] apps: sizes 1 to 4, no more than three sections, nothing left over. */
    fun fit(stored: List<Sec>, count: Int): List<Sec> {
        if (count <= 0) return emptyList()
        val out = ArrayList<Sec>()
        var left = count
        for (s in stored) {
            if (left <= 0 || out.size >= MAX_SECTIONS) break
            val n = minOf(s.size.coerceIn(0, ROW), left)
            if (n > 0) { out += Sec(cleanName(s.name, out.size), n); left -= n }
        }
        // New apps join the last section until it is full, then start the next one.
        if (left > 0 && out.isNotEmpty()) {
            val last = out.last()
            val add = minOf(ROW - last.size, left)
            out[out.lastIndex] = last.copy(size = last.size + add); left -= add
        }
        while (left > 0 && out.size < MAX_SECTIONS) {
            val n = minOf(ROW, left)
            out += Sec(nameAt(out.size), n); left -= n
        }
        return out
    }

    fun cleanName(raw: String, index: Int): String {
        val n = raw.replace(Regex("[\\r\\n|:]+"), " ").replace(Regex("\\s+"), " ").trim().take(MAX_NAME).trim()
        return n.ifEmpty { nameAt(index) }
    }

    fun rename(secs: List<Sec>, index: Int, raw: String): List<Sec> =
        if (index !in secs.indices) secs else secs.toMutableList().also { it[index] = it[index].copy(name = cleanName(raw, index)) }

    /** Saved form: "Daily:4|Work:4". Names cannot hold the two separators (cleanName removes them). */
    fun encode(secs: List<Sec>) = secs.joinToString("|") { "${it.name}:${it.size}" }

    fun decode(raw: String?): List<Sec> =
        raw.orEmpty().split("|").mapNotNull { p ->
            val i = p.lastIndexOf(':')
            if (i <= 0) null else p.substring(i + 1).trim().toIntOrNull()?.let { Sec(p.substring(0, i), it) }
        }

    /** The section and column of the app at [index] on page one, or null past the last section. */
    fun placeOf(secs: List<Sec>, index: Int): Pair<Int, Int>? {
        var start = 0
        secs.forEachIndexed { k, s -> if (index < start + s.size) return k to (index - start); start += s.size }
        return null
    }

    /** Index of the first app of section [k]. */
    fun startOf(secs: List<Sec>, k: Int) = secs.take(k).sumOf { it.size }

    data class Moved<T>(val apps: List<T>, val secs: List<Sec>)

    /**
     * The app at [index] goes to the end of section [to]. A full section swaps its last app back instead,
     * so every section keeps one row. Apps past page one never move. Returns null when nothing would change.
     */
    fun <T> moveToSection(apps: List<T>, secs: List<Sec>, index: Int, to: Int): Moved<T>? {
        val total = secs.sumOf { it.size }
        val from = placeOf(secs, index)?.first ?: return null
        if (to !in secs.indices || to == from || total > apps.size) return null
        val groups = secs.indices.map { k -> apps.subList(startOf(secs, k), startOf(secs, k) + secs[k].size).toMutableList() }
        val app = groups[from].removeAt(index - startOf(secs, from))
        if (groups[to].size >= ROW) groups[from].add(groups[to].removeAt(groups[to].lastIndex))
        groups[to].add(app)
        val names = secs.map { it.name }
        val next = groups.indices.filter { groups[it].isNotEmpty() }.map { Sec(names[it], groups[it].size) }
        return Moved(groups.filter { it.isNotEmpty() }.flatten() + apps.drop(total), next)
    }

    /** Where the section's row sits and where a point falls. All numbers in one unit. [y] is measured from the top of the first header. */
    fun slotAt(secs: List<Sec>, x: Float, y: Float, cellW: Float, header: Float, cell: Float, gap: Float, strict: Boolean): Int? {
        if (x < 0f || y < 0f || cellW <= 0f || secs.isEmpty()) return null
        val stride = header + cell + gap
        val k = (y / stride).toInt().coerceAtMost(secs.lastIndex)
        val inK = y - k * stride
        val inRow = inK >= header && inK < header + cell
        if (strict && !inRow) return null
        val col = (x / cellW).toInt()
        if (col >= ROW || (strict && col >= secs[k].size)) return null
        return startOf(secs, k) + col.coerceAtMost(secs[k].size - 1)
    }

    /** The one line, once, with Undo: shown the first time Sections is on. */
    fun shouldIntro(layout: HomeLayout, seen: Boolean, favourites: Boolean) = layout == HomeLayout.SECTIONS && !seen && favourites

    /** Undo of the intro: the look goes back to Grid. Nothing else is touched, so the saved order stays as it is. */
    fun undoIntro(look: LookPrefs) = look.copy(layout = HomeLayout.GRID)
}
