package com.ajstudio.pomodecklauncher.home

import com.ajstudio.pomodecklauncher.data.Essential

/** Names the change Undo will take back, so the button says what it reverses. */
object UndoLabel {
    const val GENERIC = "Undo last change"
    private const val MAX = 18

    private fun essentialName(id: String) = when (id) { Essential.SEARCH -> "Search"; Essential.ASK -> "Ask Pomo"; else -> "Settings" }

    private fun short(s: String) = if (s.length > MAX) s.take(MAX - 1).trimEnd() + "..." else s

    fun of(
        beforeGrid: List<String>, beforeDock: List<String>, beforeEss: List<Essential>,
        afterGrid: List<String>, afterDock: List<String>, afterEss: List<Essential>,
    ): String {
        val e = afterEss.firstOrNull { a -> beforeEss.firstOrNull { it.id == a.id }?.shown != a.shown }
        if (e != null) return "Undo " + (if (e.shown) "show " else "hide ") + essentialName(e.id)
        if (beforeDock != afterDock) {
            val added = afterDock.firstOrNull { it !in beforeDock }
            val removed = beforeDock.firstOrNull { it !in afterDock }
            return when {
                added != null -> "Undo add ${short(added)} to dock"
                removed != null -> "Undo remove ${short(removed)} from dock"
                else -> "Undo dock change"
            }
        }
        if (beforeGrid != afterGrid) {
            // The dragged app is the one that travelled furthest; the others only shift by one.
            val moved = afterGrid.withIndex().maxByOrNull { (i, k) -> beforeGrid.indexOf(k).let { if (it < 0) 0 else kotlin.math.abs(it - i) } }?.value
            return if (moved != null) "Undo move ${short(moved)}" else GENERIC
        }
        return GENERIC
    }
}
