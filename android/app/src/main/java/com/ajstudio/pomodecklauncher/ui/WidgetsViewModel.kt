package com.ajstudio.pomodecklauncher.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ajstudio.pomodecklauncher.actions.Action
import com.ajstudio.pomodecklauncher.actions.ActionRunner
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.Effect
import com.ajstudio.pomodecklauncher.widget.RunResult
import com.ajstudio.pomodecklauncher.widget.TemplateId
import com.ajstudio.pomodecklauncher.widget.TemplateMatch
import com.ajstudio.pomodecklauncher.widget.TemplateParams
import com.ajstudio.pomodecklauncher.widget.Templates
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetEngine
import com.ajstudio.pomodecklauncher.widget.WidgetGrid
import com.ajstudio.pomodecklauncher.widget.WidgetLayout
import com.ajstudio.pomodecklauncher.widget.WidgetMove
import com.ajstudio.pomodecklauncher.widget.WidgetRec
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import com.ajstudio.pomodecklauncher.widget.WidgetStore
import com.ajstudio.pomodecklauncher.widget.WidgetValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

/** One widget on a page. [spec] is null when it could not be read; [problem] then says so in plain words. */
class WidgetItem(val rec: WidgetRec, val spec: WidgetSpec?, val state: WState, val problem: String?)

/** A widget made but not placed yet. */
data class Pending(val spec: WidgetSpec, val json: String, val cells: Cells, val page: Int, val ask: String, val frame: FrameStyle = FrameStyle.CARD)

sealed class WMode {
    data object Idle : WMode()
    data class Draw(val page: Int) : WMode()
    data class Ask(val page: Int, val cells: Cells, val text: String = "") : WMode()
    data class Preview(val pending: Pending) : WMode()
    /** Name, frame and Remove for a placed widget. */
    data class Edit(val id: String) : WMode()
}

class WidgetsViewModel(app: Application) : AndroidViewModel(app) {
    private val store: WidgetStore = SqliteUsageStore.get(app)
    private val lock = Mutex()

    val items = mutableStateListOf<WidgetItem>()
    val inputs = mutableStateMapOf<String, Map<String, String>>()
    var mode by mutableStateOf<WMode>(WMode.Idle)
    /** One plain line shown for a moment ("That spot is taken."). */
    var notice by mutableStateOf<String?>(null)
    /** Things to take back, newest last. Memory only; a removed widget also stays in the database for 24 hours. */
    var undos by mutableStateOf(emptyList<WidgetMove>())
    var pages by mutableStateOf(1)
    var loaded by mutableStateOf(false)
    /** Rows that fit on a widget page, set by the home screen from the real page height. */
    var rows by mutableStateOf(5)
    /** A button in the notice line, e.g. "Show" to jump to a widget page. */
    var noticeAction by mutableStateOf<Pair<String, () -> Unit>?>(null)
    /** The widget that was just placed: it settles in once. */
    var settle by mutableStateOf<String?>(null)
    /** A widget page the home screen should scroll to (index among widget pages). */
    var goTo by mutableStateOf<Int?>(null)
    /** The one-time line shown the first time edit mode opens. */
    var coach by mutableStateOf(false)

    private val hints = app.getSharedPreferences("widget_hints", android.content.Context.MODE_PRIVATE)

    /** Widget pages that exist: none until the first widget is placed. */
    val widgetPages get() = if (items.isEmpty()) 0 else pages

    /** Edit mode opened: show the one short line, the first time only. */
    fun editOpened() {
        if (!hints.getBoolean("coach_seen", false)) { coach = true; hints.edit().putBoolean("coach_seen", true).apply() }
    }

    fun coachDone() { coach = false }

    /** Pages shown in edit mode: at least one, so there is always a place to draw, and the page being drawn on. */
    fun editPages(): Int = maxOf(widgetPages, 1, ((mode as? WMode.Draw)?.page ?: -1) + 1)

    /** Delete everything ran: the database is already empty, so show that and drop anything that could be undone. */
    fun dataCleared() { undos = emptyList(); refresh() }

    private fun io(block: suspend () -> Unit) = viewModelScope.launch { lock.withLock { block() } }

    fun refresh() = io { reload() }

    private suspend fun reload() {
        val now = System.currentTimeMillis()
        val list = withContext(Dispatchers.IO) {
            store.purgeDeleted(now - UNDO_MS)
            store.widgets().filter { it.state == WidgetRec.PLACED }.map { load(it, now) }
        }
        items.clear(); items.addAll(list)
        pages = (list.maxOfOrNull { it.rec.page } ?: 0).plus(1).coerceIn(1, MAX_PAGES)
        loaded = true
    }

    private fun load(rec: WidgetRec, now: Long): WidgetItem {
        val v = WidgetValidator.validate(rec.spec)
        val spec = v.spec ?: return WidgetItem(rec, null, WState(), if (v.codes.any { it == "E_SIZE" || it == "E_CAP" }) "This widget is bigger than I can run. It is paused." else "I could not read this widget. Your entries are kept.")
        var st = store.loadState(spec, rec.id)
        val pruned = WidgetEngine.prune(spec, st, now)
        if (pruned != st) { store.saveState(rec.id, pruned); st = store.loadState(spec, rec.id) }
        return WidgetItem(rec, spec, st, null)
    }

    fun say(line: String?, action: Pair<String, () -> Unit>? = null) { notice = line; noticeAction = if (line == null) null else action }

    // --- draw, ask, preview, place ---

    fun startDraw(page: Int) {
        if (items.size >= MAX_WIDGETS) { notice = "That is the most for now. Remove one to make room."; return }
        mode = WMode.Draw(page)
    }

    fun cancel() { mode = WMode.Idle; carry = null }

    /** "Add a widget": the first widget page with a free cell, else the next new page. Apps are never moved to make room. */
    fun startAdd() {
        coach = false
        if (items.size >= MAX_WIDGETS) { say("That is the most for now. Remove one to make room."); return }
        val page = (0 until pages.coerceAtLeast(1)).firstOrNull { p -> WidgetLayout.hasRoom(items.filter { it.rec.page == p }.map { it.rec.cells }, rows) }
            ?: (if (items.isNotEmpty() && pages < MAX_PAGES) pages else null)
        if (page == null) { say("There is no room for another widget.", "Show" to { goTo = 0 }); return }
        goTo = page
        mode = WMode.Draw(page)
    }

    /** Words from Pomo's bubble ("make me a calorie tracker"), put in the ask sheet once a box is drawn. */
    private var carry: String? = null

    /** The bubble sent a widget ask: start the draw flow and keep the words for the ask sheet. */
    fun startAddWith(text: String) { startAdd(); if (mode is WMode.Draw) carry = text.take(200) }

    fun drawn(page: Int, cells: Cells) { mode = WMode.Ask(page, cells, carry.orEmpty()); carry = null }

    fun askText(t: String) { (mode as? WMode.Ask)?.let { mode = it.copy(text = t.take(200)) } }

    /** Lane R only for now: plain words pick a template. No model runs and nothing leaves the phone. */
    fun build() {
        val m = mode as? WMode.Ask ?: return
        val match = TemplateMatch.match(m.text)
        if (match == null) { notice = "My helper is not switched on in this copy yet. Templates work without it."; return }
        chooseTemplate(match.id, match.params)
    }

    fun chooseTemplate(id: TemplateId, params: TemplateParams = TemplateParams()) {
        val m = mode as? WMode.Ask ?: return
        if (m.cells.w < id.w || m.cells.h < id.h) { notice = "${id.title} needs at least ${id.w} x ${id.h}. Draw a bigger box."; return }
        val json = Templates.build(id, params)
        val v = WidgetValidator.validate(json)
        val spec = v.spec ?: run { notice = "I could not build that one. Try another template."; return }
        mode = WMode.Preview(Pending(spec, json, m.cells, m.page, m.text))
    }

    fun setPendingFrame(f: FrameStyle) { (mode as? WMode.Preview)?.let { mode = WMode.Preview(it.pending.copy(frame = f)) } }

    fun place() {
        val p = (mode as? WMode.Preview)?.pending ?: return
        mode = WMode.Idle
        io {
            val now = System.currentTimeMillis()
            val id = "w" + UUID.randomUUID().toString().replace("-", "").take(10)
            withContext(Dispatchers.IO) {
                store.saveWidget(WidgetRec(id, p.spec.name, p.json, 1, WidgetRec.PLACED, "template", p.page, p.cells, p.frame.id, p.ask, created = now, updated = now))
                store.saveState(id, WidgetEngine.initial(p.spec))
            }
            settle = id
            reload()
        }
    }

    /** The first free spot for a size, across the pages that exist plus one more if there is room. */
    fun firstFree(w: Int, h: Int, rows: Int): Pair<Int, Cells>? {
        for (page in 0 until MAX_PAGES) {
            val taken = items.filter { it.rec.page == page }.map { it.rec.cells }
            WidgetGrid.firstFree(w, h, taken, rows)?.let { return page to it }
        }
        return null
    }

    // --- run actions ---

    fun input(w: String, id: String, v: String) { inputs[w] = inputs[w].orEmpty() + (id to v) }

    fun act(w: String, action: String, rowId: Long?) {
        io {
            // Read the widget inside the queue, so a tap right after another sees the saved state.
            val item = items.firstOrNull { it.rec.id == w } ?: return@io
            val spec = item.spec ?: return@io
            val now = System.currentTimeMillis()
            val r = WidgetEngine.run(spec, item.state, action, rowId, inputs[w].orEmpty(), now)
            when (r) {
                is RunResult.Ok -> {
                    if (r.changed && r.state != item.state) withContext(Dispatchers.IO) { store.saveState(w, r.state) }
                    withContext(Dispatchers.IO) { store.logRun(w, now, action, true, "") }
                    if (r.clearInputs.isNotEmpty()) inputs[w] = inputs[w].orEmpty() - r.clearInputs.toSet()
                    for (e in r.effects) if (e is Effect.OpenApp) openApp(e.label)
                    reload()
                }
                is RunResult.Failed -> {
                    withContext(Dispatchers.IO) { store.logRun(w, now, action, false, r.code) }
                    notice = "Something went wrong in this widget. Your entries are safe."
                }
            }
        }
    }

    fun setVar(w: String, varId: String, value: String, action: String?) {
        io {
            val item = items.firstOrNull { it.rec.id == w } ?: return@io
            val def = item.spec?.vars?.firstOrNull { it.id == varId } ?: return@io
            withContext(Dispatchers.IO) { store.saveState(w, item.state.copy(vars = item.state.vars + (varId to WidgetEngine.coerce(def.type, value)))) }
            reload()
        }
        if (action != null) act(w, action, null)
    }

    fun timer(minutes: Int, label: String) {
        ActionRunner.run(getApplication(), Action.Timer(minutes.coerceIn(1, 180), label))
    }

    /** An exact label match only, so a widget cannot open a different app than the chip shows. */
    fun openApp(label: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val hit = withContext(Dispatchers.IO) { Apps.load(ctx).firstOrNull { it.label.equals(label, ignoreCase = true) } }
            if (hit == null) notice = "That app is not on this phone." else Apps.launch(ctx, hit)
        }
    }

    // --- frame, remove, undo ---

    fun askEdit(id: String) { mode = WMode.Edit(id) }

    fun setFrame(id: String, f: FrameStyle) = io {
        withContext(Dispatchers.IO) { store.setFrame(id, f.id, System.currentTimeMillis()) }
        reload()
    }

    fun remove(id: String) {
        val rec = items.firstOrNull { it.rec.id == id }?.rec ?: return
        mode = WMode.Idle
        io {
            withContext(Dispatchers.IO) { store.softDelete(id, System.currentTimeMillis()) }
            undos = WidgetLayout.push(undos, WidgetMove(id, rec.name, rec.page, rec.cells, "remove"))
            reload()
        }
    }

    /** Takes back the newest change: a removal, a move or a resize. */
    fun undoLast() {
        val m = undos.lastOrNull() ?: return
        // Something else may sit in the old place by now: use the nearest free spot of the same size, or keep the Undo and say so.
        val spot = WidgetLayout.nearestFit(m.cells, othersOn(m.page, m.id), rows)
        if (spot == null) { say("There is no room to put it back. Make room and try Undo again."); return }
        undos = undos.dropLast(1)
        io {
            withContext(Dispatchers.IO) {
                if (m.verb == "remove") store.restore(m.id)
                store.placeWidget(m.id, m.page, spot, System.currentTimeMillis())
            }
            reload()
        }
    }

    private fun othersOn(page: Int, except: String) = items.filter { it.rec.page == page && it.rec.id != except }.map { it.rec.cells }

    /** Move to [to] (already snapped). A spot taken by another widget is refused and nothing changes. */
    fun move(id: String, to: Cells) = change(id, to, "move")

    fun resize(id: String, to: Cells) = change(id, to, "resize")

    private fun change(id: String, to: Cells, verb: String) {
        val rec = items.firstOrNull { it.rec.id == id }?.rec ?: return
        if (to == rec.cells) return
        if (!WidgetGrid.fits(to, othersOn(rec.page, id), rows)) { say("That spot is taken."); return }
        undos = WidgetLayout.push(undos, WidgetMove(id, rec.name, rec.page, rec.cells, verb))
        io { withContext(Dispatchers.IO) { store.placeWidget(id, rec.page, to, System.currentTimeMillis()) }; reload() }
    }

    fun rename(id: String, name: String) {
        val rec = items.firstOrNull { it.rec.id == id }?.rec ?: return
        mode = WMode.Idle
        val n = name.trim().take(30)
        if (n.isEmpty() || n == rec.name) return
        io { withContext(Dispatchers.IO) { store.saveWidget(rec.copy(name = n, updated = System.currentTimeMillis())) }; reload() }
    }

    companion object {
        const val MAX_WIDGETS = 12
        const val MAX_PAGES = 3
        const val UNDO_MS = 24L * 60 * 60 * 1000
    }
}
