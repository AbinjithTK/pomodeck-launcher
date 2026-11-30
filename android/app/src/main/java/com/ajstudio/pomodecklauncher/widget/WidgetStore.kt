package com.ajstudio.pomodecklauncher.widget

/** One saved widget. [deletedAt] is 0 while it is on a page, else the time it was removed (kept 24 hours for Undo). */
data class WidgetRec(
    val id: String, val name: String, val spec: String, val rev: Int, val state: String, val source: String, val page: Int, val cells: Cells,
    val frame: String, val ask: String = "", val step: String = "", val err: String = "", val deletedAt: Long = 0, val created: Long, val updated: Long,
) {
    companion object {
        const val PLACED = "placed"
        const val READY = "ready"
        /** A widget made in Pomo's chat that is not on a page yet. It runs there, and Add to home turns it into [PLACED]. */
        const val CHAT = "chat"
    }
}

/** What the Widgets page reads and writes. The Android implementation is SQLite on the phone; nothing here has a network method. */
interface WidgetStore {
    fun widgets(includeDeleted: Boolean = false): List<WidgetRec>
    fun saveWidget(w: WidgetRec)
    fun placeWidget(id: String, page: Int, cells: Cells, now: Long)
    fun setFrame(id: String, frame: String, now: Long)
    fun softDelete(id: String, at: Long)
    fun restore(id: String)
    /** Removes widgets deleted before [before], with their values and entries. */
    fun purgeDeleted(before: Long)
    fun loadState(spec: WidgetSpec, id: String): WState
    /** Replaces the values and entries of one widget in one transaction. */
    fun saveState(id: String, state: WState)
    fun logRun(id: String, at: Long, action: String, ok: Boolean, code: String)
}
