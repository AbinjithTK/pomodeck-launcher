package com.ajstudio.pomodecklauncher.widget

/** One saved widget. [deletedAt] is 0 while it is on a page, else the time it was removed (kept 24 hours for Undo). */
data class WidgetRec(
    val id: String, val name: String, val spec: String, val rev: Int, val state: String, val source: String, val page: Int, val cells: Cells,
    val frame: String, val ask: String = "", val step: String = "", val err: String = "", val deletedAt: Long = 0, val created: Long, val updated: Long,
    /** The chat thread a widget was made in, 0 for none (v9 column). */
    val thread: Long = 0,
) {
    companion object {
        const val PLACED = "placed"
        const val READY = "ready"
        /** Made in chat and not kept yet. Cleared after 7 days. Never on a home page. */
        const val DRAFT = "draft"
        /** Made in chat and kept. Not on a home page. */
        const val SAVED = "saved"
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
    /** Older versions of one widget, oldest first. The current version is the widget row. */
    fun versions(id: String): List<WidgetVersion>
    fun oldSpec(id: String, rev: Int): String?
    /**
     * One transaction, compare and swap on [expectRev]: the current spec goes to the older versions (with its own note and source),
     * the widget row gets [spec], rev + 1, [note] and [src], and only the newest [keep] versions (the current one included) are kept.
     * False when the rev moved meanwhile (nothing is written). Entries are never touched.
     */
    fun applyChange(id: String, expectRev: Int, spec: String, name: String, note: String, src: String, now: Long, keep: Int = WidgetLimits.VERSIONS): Boolean
}

/** One older version in the chips: its number, the plain line about how it was made, who made it, and when. */
data class WidgetVersion(val rev: Int, val note: String, val src: String, val at: Long)

/** The counts that decide whether a widget can be drawn, kept or started. Only placed widgets count against the home limit. */
object WidgetLimits {
    const val PLACED = 12
    const val KEPT = 30
    const val DRAFTS = 5
    const val VERSIONS = 10
    const val DRAFT_MS = 7L * 24 * 60 * 60 * 1000

    private fun live(all: List<WidgetRec>) = all.filter { it.deletedAt == 0L }
    fun canDraw(all: List<WidgetRec>, building: Int = 0) = live(all).count { it.state == WidgetRec.PLACED } + building < PLACED
    /** Saved, placed and draft widgets together. */
    fun canKeep(all: List<WidgetRec>) = live(all).count { it.state == WidgetRec.PLACED || it.state == WidgetRec.SAVED || it.state == WidgetRec.DRAFT } < KEPT
    fun canDraft(all: List<WidgetRec>) = live(all).count { it.state == WidgetRec.DRAFT } < DRAFTS
}
