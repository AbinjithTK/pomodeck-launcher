package com.ajstudio.pomodecklauncher.widget

/**
 * Where a chat widget goes when "Put on home" is pressed. Pure: it only reads the cells other widgets hold on the widget pages.
 * Apps are never part of this, so none can move to make room and a haunted app can never land on a widget.
 */
object WidgetPlace {
    /** One thing the person may pick when the full size has no free spot. [smaller] is true when the size shrinks. */
    data class Option(val label: String, val page: Int, val cells: Cells, val smaller: Boolean)

    sealed interface Plan {
        data class Placed(val page: Int, val cells: Cells) : Plan
        data class Offer(val options: List<Option>) : Plan
        data object NoRoom : Plan
    }

    const val NO_ROOM = "There is no room for another widget on home. Take one off home first."
    const val TOO_MANY = "That is the most for now. Remove one to make room."
    const val MAY_CUT = "A smaller size may cut some of it off."

    /**
     * [taken] holds the cells already used on each widget page that exists (empty when there is none yet). A w by h box goes to the
     * first free spot. With none, the offers are the next new widget page at full size, and the biggest smaller size that fits.
     */
    fun plan(w: Int, h: Int, taken: List<List<Cells>>, rows: Int, maxPages: Int): Plan {
        val n = maxOf(taken.size, 1)
        fun on(p: Int) = taken.getOrElse(p) { emptyList() }
        for (p in 0 until n) WidgetGrid.firstFree(w, h, on(p), rows)?.let { return Plan.Placed(p, it) }
        val options = ArrayList<Option>()
        if (n < maxPages) WidgetGrid.firstFree(w, h, emptyList(), rows)?.let {
            options += Option("Put it on a new widget page", n, it, smaller = false)
        }
        var best: Option? = null
        for (sw in w downTo 1) for (sh in h downTo 1) {
            if (sw == w && sh == h) continue
            for (p in 0 until n) {
                val c = WidgetGrid.firstFree(sw, sh, on(p), rows) ?: continue
                if (best == null || sw * sh > best.cells.w * best.cells.h) best = Option("Make it $sw x $sh and put it on widget page ${p + 1}", p, c, smaller = true)
                break
            }
        }
        best?.let { options += it }
        return if (options.isEmpty()) Plan.NoRoom else Plan.Offer(options)
    }

    /** Undo of a put: the widget goes back to what it was in chat ("saved" or "draft"), off every page. Its data and versions stay. */
    fun undoPut(rec: WidgetRec, prev: String): WidgetRec =
        rec.copy(state = if (prev == WidgetRec.DRAFT) WidgetRec.DRAFT else WidgetRec.SAVED, page = -1)
}
