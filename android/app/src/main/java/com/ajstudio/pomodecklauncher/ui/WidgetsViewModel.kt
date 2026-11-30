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
import com.ajstudio.pomodecklauncher.ai.AiConfig
import com.ajstudio.pomodecklauncher.ai.HybridAi
import com.ajstudio.pomodecklauncher.ai.Job
import com.ajstudio.pomodecklauncher.ai.Source
import com.ajstudio.pomodecklauncher.data.BuildState
import com.ajstudio.pomodecklauncher.data.WidgetBuilds
import com.ajstudio.pomodecklauncher.widget.BuildCopy
import com.ajstudio.pomodecklauncher.widget.BuildFail
import com.ajstudio.pomodecklauncher.widget.TemplateFill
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
import com.ajstudio.pomodecklauncher.widget.WidgetPlace
import com.ajstudio.pomodecklauncher.widget.WidgetMove
import com.ajstudio.pomodecklauncher.widget.WidgetRec
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import com.ajstudio.pomodecklauncher.widget.WidgetStore
import com.ajstudio.pomodecklauncher.widget.WidgetValidator
import com.ajstudio.pomodecklauncher.widget.ApiCardParams
import com.ajstudio.pomodecklauncher.widget.WidgetSchedule
import com.ajstudio.pomodecklauncher.widget.connector.ConnCopy
import com.ajstudio.pomodecklauncher.widget.connector.ConnFail
import com.ajstudio.pomodecklauncher.widget.connector.ConnShapes
import com.ajstudio.pomodecklauncher.widget.store.StoreCatalogue
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.mcp.ConfirmAsk
import com.ajstudio.pomodecklauncher.widget.mcp.McpConfirm
import com.ajstudio.pomodecklauncher.widget.connector.WidgetRefresh
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

/** One widget on a page. [spec] is null when it could not be read; [problem] then says so in plain words. */
class WidgetItem(val rec: WidgetRec, val spec: WidgetSpec?, val state: WState, val problem: String?)

/** A widget made but not placed yet. */
data class Pending(
    val spec: WidgetSpec, val json: String, val cells: Cells, val page: Int, val ask: String, val frame: FrameStyle = FrameStyle.CARD,
    /** "template", "on_device" or "cloud": the chip on the preview. */
    val source: String = "template",
    /** Set when this came from a cloud build that already holds the drawn frame. */
    val draftId: String? = null,
)

sealed class WMode {
    data object Idle : WMode()
    data class Draw(val page: Int) : WMode()
    /** [busy] while the on-device model is picking a template for the words. */
    data class Ask(val page: Int, val cells: Cells, val text: String = "", val busy: Boolean = false) : WMode()
    /** "Send this to build your widget?": nothing leaves the phone until Send. */
    data class Consent(val page: Int, val cells: Cells, val text: String) : WMode()
    /** What a cloud build in a drawn frame is doing, with the buttons that fit. */
    data class Build(val id: String) : WMode()
    data class Preview(val pending: Pending) : WMode()
    /** The API card: pick a connection and say where the number sits. Nothing is sent to the cloud. */
    data class Api(val page: Int, val cells: Cells, val text: String) : WMode()
    /** Name, frame and Remove for a placed widget. */
    data class Edit(val id: String) : WMode()
}

class WidgetsViewModel(app: Application) : AndroidViewModel(app) {
    private val sql = SqliteUsageStore.get(app)
    private val store: WidgetStore = sql
    private val lock = Mutex()

    val items = mutableStateListOf<WidgetItem>()
    /** Cloud builds that hold a drawn frame: building, ready, failed. Not placed yet. */
    val builds = mutableStateListOf<WidgetRec>()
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
    /** What each widget's error strip says: the last failed refresh, with the old numbers still drawn. */
    val strips = mutableStateMapOf<String, Strip>()
    /** The connections screen (S12) is open. */
    var connectionsOpen by mutableStateOf(false)
    /** The store of ready-made connections is open. */
    var storeOpen by mutableStateOf(false)
    /** A card asking for a yes before a server tool that might change something runs. Nothing runs until Run it. */
    class ConfirmCard(val w: String, val action: String, val rowId: Long?, val asks: List<ConfirmAsk>)
    var confirm by mutableStateOf<ConfirmCard?>(null)
    private val refreshing = HashSet<String>()
    private val scheduled = HashMap<String, Int?>()

    private val hints = app.getSharedPreferences("widget_hints", android.content.Context.MODE_PRIVATE)

    /** Widget pages that exist: none until the first widget is placed. */
    val widgetPages get() = if (items.isEmpty() && builds.isEmpty()) 0 else pages

    /** Edit mode opened: show the one short line, the first time only. */
    fun editOpened() {
        if (!hints.getBoolean("coach_seen", false)) { coach = true; hints.edit().putBoolean("coach_seen", true).apply() }
    }

    fun coachDone() { coach = false }

    /** Pages shown in edit mode: at least one, so there is always a place to draw, and the page being drawn on. */
    fun editPages(): Int = maxOf(widgetPages, 1, ((mode as? WMode.Draw)?.page ?: -1) + 1)

    /** Delete everything ran: the database is already empty, so show that and drop anything that could be undone. */
    fun dataCleared() { undos = emptyList(); strips.clear(); scheduled.clear(); connectionsOpen = false; storeOpen = false; confirm = null; refresh() }

    private fun io(block: suspend () -> Unit) = viewModelScope.launch { lock.withLock { block() } }

    init {
        current = this
        // While a build runs (it may be on another thread or in a job), look at it every couple of seconds. Nothing else is polled.
        viewModelScope.launch {
            while (true) {
                delay(2000)
                if (builds.any { it.state == BuildState.BUILDING }) lock.withLock { loadBuilds() }
            }
        }
    }

    fun refresh() = io { reload() }

    private suspend fun reload() {
        val now = System.currentTimeMillis()
        val list = withContext(Dispatchers.IO) {
            store.purgeDeleted(now - UNDO_MS)
            store.widgets().filter { it.state == WidgetRec.PLACED }.map { load(it, now) }
        }
        items.clear(); items.addAll(list)
        withContext(Dispatchers.IO) { syncStripsAndJobs(list, now) }
        loadBuilds()
        loaded = true
    }

    /** Cells taken on a page by placed widgets and by builds holding a frame. */
    fun cellsOn(page: Int, except: String? = null) =
        items.filter { it.rec.page == page && it.rec.id != except }.map { it.rec.cells } + builds.filter { it.page == page && it.id != except }.map { it.cells }

    private fun recomputePages() {
        pages = maxOf(items.maxOfOrNull { it.rec.page } ?: 0, builds.maxOfOrNull { it.page } ?: 0).plus(1).coerceIn(1, MAX_PAGES)
    }

    /** Reads the builds. A build with no progress for 15 minutes is called failed, and an unplaced draft is cleared after a week. */
    private suspend fun loadBuilds() {
        val now = System.currentTimeMillis()
        val before = builds.associate { it.id to it.state }
        val list = withContext(Dispatchers.IO) {
            store.widgets().filter { it.state in BuildState.ALL }.mapNotNull { r ->
                when {
                    BuildState.isStale(r, now) -> r.copy(state = BuildState.FAILED, step = "", err = BuildFail.TIMEOUT.name).also { store.saveWidget(it) }
                    r.state != BuildState.BUILDING && now - r.updated > BuildState.DRAFT_MS -> { store.softDelete(r.id, 1); null }
                    else -> r
                }
            }
        }
        builds.clear(); builds.addAll(list)
        recomputePages()
        list.firstOrNull { it.state == BuildState.READY && before[it.id] == BuildState.BUILDING }?.let { r ->
            say(BuildCopy.READY_LINE, "See it" to { openBuild(r.id) })
        }
    }

    /** One plain line for a failed refresh, and the button that fits it. */
    class Strip(val fail: ConnFail, val line: String, val button: String?)

    /** Reads the last failure of each widget that has calls, and keeps one background job per widget that has a schedule. */
    private fun syncStripsAndJobs(list: List<WidgetItem>, now: Long) {
        val ctx = getApplication<Application>()
        val next = HashMap<String, Strip>()
        for (item in list) {
            val spec = item.spec ?: continue
            if (spec.calls.isEmpty()) continue
            val id = item.rec.id
            val fail = sql.meta(WidgetRefresh.failKey(id))?.substringBefore(':')?.let(ConnFail::of)
            if (fail != null) {
                val ok = sql.meta(WidgetRefresh.okKey(id))?.toLongOrNull()
                next[id] = Strip(fail, ConnCopy.line(fail, ok?.let { t -> ConnCopy.ago(t, now) }), ConnCopy.button(fail))
            }
            val period = WidgetSchedule.periodMinutes(spec)
            if (!scheduled.containsKey(id) || scheduled[id] != period) { WidgetRefresh.schedule(ctx, id, spec); scheduled[id] = period }
        }
        strips.keys.toList().filter { it !in next }.forEach { strips.remove(it) }
        strips.putAll(next)
    }

    /**
     * Runs an action that holds a call, off the main thread and without holding the page queue while the network works.
     * A server tool that might change something does not run until the person pressed Run it on its card ([confirmed]). With [ask] false
     * (a refresh nobody tapped) such an action simply does not run.
     */
    private fun refreshCall(w: String, action: String, rowId: Long?, confirmed: Boolean = false, ask: Boolean = true) {
        if (!refreshing.add(w)) return
        val spec = items.firstOrNull { it.rec.id == w }?.spec
        viewModelScope.launch {
            if (!confirmed && spec != null && spec.calls.any { it.kind == "mcp" }) {
                val asks = withContext(Dispatchers.IO) {
                    val env = Env(spec, sql.loadState(spec, w), inputs[w].orEmpty(), System.currentTimeMillis(), ZoneId.systemDefault())
                    McpConfirm.pending(spec, action, env, sql, WidgetRefresh.meta(sql))
                }
                if (asks.isNotEmpty()) { refreshing.remove(w); if (ask) confirm = ConfirmCard(w, action, rowId, asks); return@launch }
            }
            val r = withContext(Dispatchers.IO) { WidgetRefresh.run(getApplication(), w, action, inputs[w].orEmpty(), rowId, confirmed = confirmed) }
            refreshing.remove(w)
            if (r is RunResult.Ok) { r.clearInputs.takeIf { it.isNotEmpty() }?.let { c -> inputs[w] = inputs[w].orEmpty() - c.toSet() } }
            refresh()
        }
    }

    /** Run it was pressed on the confirm card. */
    fun confirmRun() { val c = confirm ?: return; confirm = null; refreshCall(c.w, c.action, c.rowId, confirmed = true) }

    fun confirmCancel() { confirm = null }

    /** What a cloud build may be told about the saved connections: refs, hosts, tested paths, field names and types, ticked tools. No keys, no values. */
    fun connShapes() = ConnShapes.forPrompt(sql.connections(), WidgetRefresh.meta(sql), StoreCatalogue.bundled { getApplication<Application>().assets.open(StoreCatalogue.ASSET) }.entries)

    /** A widget with a schedule that is due is refreshed once when its page is on screen. This is the path that works where background work is stopped. */
    fun lazyRefresh(page: Int) {
        val now = System.currentTimeMillis()
        for (item in items.filter { x -> x.rec.page == page }) {
            val spec = item.spec ?: continue
            if (spec.calls.isEmpty() || item.rec.id in refreshing) continue
            val last = sql.meta(WidgetRefresh.tryKey(item.rec.id))?.toLongOrNull()
            WidgetSchedule.dueAction(spec, last, now, ZoneId.systemDefault())?.let { a -> refreshCall(item.rec.id, a, null, ask = false) }
        }
    }

    /** The error strip was tapped: fix the key or address, add a connection, or try again. */
    fun stripTap(w: String) {
        val s = strips[w] ?: return
        when (s.fail) {
            ConnFail.AUTH, ConnFail.KEY, ConnFail.NEEDS_CONN, ConnFail.ADDRESS, ConnFail.PRIVATE, ConnFail.KEY_STORE, ConnFail.SIGN_IN -> connectionsOpen = true
            else -> items.firstOrNull { it.rec.id == w }?.spec?.let { spec ->
                (spec.schedules.map { x -> x.action } + spec.actions).firstOrNull { a -> WidgetSchedule.hasCall(spec, a) }?.let { a -> refreshCall(w, a, null) }
            }
        }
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
        if (items.size + builds.size >= MAX_WIDGETS) { notice = "That is the most for now. Remove one to make room."; return }
        mode = WMode.Draw(page)
    }

    fun cancel() { mode = WMode.Idle; carry = null }

    /** "Add a widget": the first widget page with a free cell, else the next new page. Apps are never moved to make room. */
    fun startAdd() {
        coach = false
        if (items.size + builds.size >= MAX_WIDGETS) { say("That is the most for now. Remove one to make room."); return }
        val page = (0 until pages.coerceAtLeast(1)).firstOrNull { p -> WidgetLayout.hasRoom(cellsOn(p), rows) }
            ?: (if (widgetPages > 0 && pages < MAX_PAGES) pages else null)
        if (page == null) { say("There is no room for another widget.", "Show" to { goTo = 0 }); return }
        goTo = page
        mode = WMode.Draw(page)
    }

    /** Words from Pomo's bubble ("make me a calorie tracker"), put in the ask sheet once a box is drawn. */
    private var carry: String? = null

    /** The bubble sent a widget ask: start the draw flow and keep the words for the ask sheet. */
    fun startAddWith(text: String) { startAdd(); if (mode is WMode.Draw) carry = text.take(200) }

    /** A box was drawn. Words that came from the bubble go straight on, so one tap fewer. */
    fun drawn(page: Int, cells: Cells) {
        val words = carry.orEmpty(); carry = null
        mode = WMode.Ask(page, cells, words)
        if (words.isNotBlank()) build()
    }

    fun askText(t: String) { (mode as? WMode.Ask)?.let { mode = it.copy(text = t.take(200)) } }

    /**
     * The three lanes, in order. R: plain words pick a template (instant, nothing leaves). D: the on-device model may pick a
     * template and fill its small knobs, only if the phone has one ready. C: the cloud builds a full spec, only after Send.
     */
    fun build() {
        val m = mode as? WMode.Ask ?: return
        val text = m.text.trim()
        if (text.isEmpty() || m.busy) return
        TemplateMatch.match(text)?.let { chooseTemplate(it.id, it.params); return }
        mode = m.copy(busy = true)
        viewModelScope.launch {
            val reply = withContext(Dispatchers.IO) { HybridAi.askOnDevice(TemplateFill.prompt(text)) }
            val now = mode as? WMode.Ask
            if (now == null || !now.busy) return@launch // cancelled or moved on while the phone model thought
            mode = now.copy(busy = false)
            val fill = if (reply.error == null && reply.source == Source.ON_DEVICE) TemplateFill.parse(reply.text) else null
            if (fill != null) chooseTemplate(fill.id, fill.params, "on_device") else toConsent(now.page, now.cells, text)
        }
    }

    /** Before anything is sent: is the cloud there, allowed, and under today's limit? Then the consent sheet. */
    private fun toConsent(page: Int, cells: Cells, text: String) {
        val why = when {
            !HybridAi.configured -> BuildFail.NOT_SET_UP
            !AiConfig.routing.allows(Job.WIDGET) -> BuildFail.OFF
            WidgetBuilds.capReached(sql) -> BuildFail.DAILY
            else -> null
        }
        if (why != null) { notice = BuildCopy.line(why); return }
        mode = WMode.Consent(page, cells, text)
    }

    /** Send: the request text and the size go to the cloud, and the build runs in the drawn frame even if the app is left. */
    fun sendBuild() {
        val m = mode as? WMode.Consent ?: return
        mode = WMode.Idle
        io {
            withContext(Dispatchers.IO) { WidgetBuilds.start(getApplication(), sql, m.page, m.cells, m.text) }
            loadBuilds()
            say("Pomo is making it. You can leave. It will wait in this frame.")
        }
    }

    /** Keep it here: nothing was sent. Back to the templates. */
    fun keepIt() {
        val m = mode as? WMode.Consent ?: return
        mode = WMode.Ask(m.page, m.cells, m.text)
        notice = BuildCopy.KEPT
    }

    fun chooseTemplate(id: TemplateId, params: TemplateParams = TemplateParams(), source: String = "template") {
        val m = mode as? WMode.Ask ?: return
        if (id == TemplateId.API) { if (m.cells.w >= id.w && m.cells.h >= id.h) mode = WMode.Api(m.page, m.cells, m.text) else notice = "${id.title} needs at least ${id.w} x ${id.h}. Draw a bigger box."; return }
        if (m.cells.w < id.w || m.cells.h < id.h) { notice = "${id.title} needs at least ${id.w} x ${id.h}. Draw a bigger box."; return }
        val json = Templates.build(id, params)
        val v = WidgetValidator.validate(json)
        val spec = v.spec ?: run { notice = "I could not build that one. Try another template."; return }
        mode = WMode.Preview(Pending(spec, json, m.cells, m.page, m.text, source = source))
    }

    /** The API card was filled in: build its spec on the phone and show the preview. */
    fun apiPreview(p: ApiCardParams) {
        val m = mode as? WMode.Api ?: return
        val json = Templates.build(TemplateId.API, TemplateParams(api = p))
        val spec = WidgetValidator.validate(json).spec ?: run { notice = "I could not build that one. Check the path and the spot of the number."; return }
        mode = WMode.Preview(Pending(spec, json, m.cells, m.page, m.text))
    }

    // --- cloud builds in a drawn frame ---

    fun openBuild(id: String) { mode = WMode.Build(id) }

    /** A ready build: the same preview as a template, in the frame that was drawn. */
    fun showReady(id: String) {
        val r = builds.firstOrNull { it.id == id && it.state == BuildState.READY } ?: return
        val v = WidgetValidator.validate(r.spec)
        val spec = v.spec ?: run { mode = WMode.Idle; say(BuildCopy.line(BuildFail.INVALID)); return }
        mode = WMode.Preview(Pending(spec, r.spec, r.cells, r.page, r.ask, source = r.source, draftId = id))
    }

    fun cancelBuild(id: String) {
        mode = WMode.Idle
        io {
            withContext(Dispatchers.IO) { WidgetBuilds.cancel(getApplication(), sql, id) }
            loadBuilds()
            say(BuildCopy.line(BuildFail.CANCELLED))
        }
    }

    fun retryBuild(id: String) {
        val r = builds.firstOrNull { it.id == id } ?: return
        if (!r.state.let { it == BuildState.FAILED || it == BuildState.INVALID }) return
        mode = WMode.Idle
        io { withContext(Dispatchers.IO) { WidgetBuilds.retry(getApplication(), sql, r) }; loadBuilds() }
    }

    /** Back to the words and the templates, in the same frame. The idea is kept in the ask field. */
    fun editBuild(id: String) {
        val r = builds.firstOrNull { it.id == id } ?: return
        io {
            withContext(Dispatchers.IO) { WidgetBuilds.cancel(getApplication(), sql, id) }
            loadBuilds()
            mode = WMode.Ask(r.page, r.cells, r.ask)
        }
    }

    fun setPendingFrame(f: FrameStyle) { (mode as? WMode.Preview)?.let { mode = WMode.Preview(it.pending.copy(frame = f)) } }

    fun place() {
        val p = (mode as? WMode.Preview)?.pending ?: return
        mode = WMode.Idle
        io {
            val now = System.currentTimeMillis()
            val id = p.draftId ?: ("w" + UUID.randomUUID().toString().replace("-", "").take(10))
            withContext(Dispatchers.IO) {
                store.saveWidget(WidgetRec(id, p.spec.name, p.json, 1, WidgetRec.PLACED, p.source, p.page, p.cells, p.frame.id, p.ask, created = now, updated = now))
                store.saveState(id, WidgetEngine.initial(p.spec))
            }
            settle = id
            reload()
        }
    }

    // --- Put on home from a chat card (v1.6 C2a) ---

    /** Choices shown on the chat card when the full size has no free spot. */
    class PutOffer(val wid: String, val options: List<WidgetPlace.Option>)
    var offer by mutableStateOf<PutOffer?>(null)
    /** One plain line for the card of widget [first]: no room, the most for now. */
    var putNote by mutableStateOf<Pair<String, String>?>(null)

    /**
     * "Put on home" on a chat card: the first widget page with a free spot of the widget's size. If there is none the card gets
     * choices (a smaller size or a new widget page) and nothing is placed until one is picked. Apps never move to make room.
     */
    fun putOnHome(wid: String) {
        offer = null; putNote = null
        io {
            if (!loaded) reload()
            val rec = withContext(Dispatchers.IO) { store.widgets().firstOrNull { it.id == wid && it.deletedAt == 0L } } ?: return@io
            if (rec.state != WidgetRec.DRAFT && rec.state != WidgetRec.SAVED) return@io
            val spec = WidgetValidator.validate(rec.spec).spec ?: run { putNote = wid to "I could not read this widget."; return@io }
            if (items.size + builds.size >= MAX_WIDGETS) { putNote = wid to WidgetPlace.TOO_MANY; return@io }
            val taken = (0 until widgetPages).map { cellsOn(it) }
            when (val p = WidgetPlace.plan(spec.w, spec.h, taken, rows, MAX_PAGES)) {
                is WidgetPlace.Plan.Placed -> putAt(rec, p.page, p.cells)
                is WidgetPlace.Plan.Offer -> offer = PutOffer(wid, p.options)
                WidgetPlace.Plan.NoRoom -> putNote = wid to WidgetPlace.NO_ROOM
            }
        }
    }

    /** One of the card's choices was picked. The spot is checked again, because home may have changed since. */
    fun putChoose(wid: String, o: WidgetPlace.Option) {
        offer = null
        io {
            val rec = withContext(Dispatchers.IO) { store.widgets().firstOrNull { it.id == wid && it.deletedAt == 0L } } ?: return@io
            if (rec.state != WidgetRec.DRAFT && rec.state != WidgetRec.SAVED) return@io
            if (o.page >= MAX_PAGES || !WidgetGrid.fits(o.cells, cellsOn(o.page), rows)) { putNote = wid to "That spot is taken now. Try Put on home again."; return@io }
            putAt(rec, o.page, o.cells)
        }
    }

    fun putCancel() { offer = null; putNote = null }

    private suspend fun putAt(rec: WidgetRec, page: Int, cells: Cells) {
        withContext(Dispatchers.IO) { store.placeWidget(rec.id, page, cells, System.currentTimeMillis()) }
        undos = WidgetLayout.push(undos, WidgetMove(rec.id, rec.name, page, cells, "put", prev = rec.state))
        offer = null; putNote = null
        settle = rec.id
        reload()
        say("Put on home.", "Undo" to { undoLast() })
    }

    /** The first free spot for a size, across the pages that exist plus one more if there is room. */
    fun firstFree(w: Int, h: Int, rows: Int): Pair<Int, Cells>? {
        for (page in 0 until MAX_PAGES) {
            val taken = cellsOn(page)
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
            if (WidgetSchedule.hasCall(spec, action)) { refreshCall(w, action, rowId); return@io }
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
        WidgetRefresh.cancel(getApplication(), id); scheduled.remove(id)
        io {
            withContext(Dispatchers.IO) { store.softDelete(id, System.currentTimeMillis()) }
            undos = WidgetLayout.push(undos, WidgetMove(id, rec.name, rec.page, rec.cells, "remove"))
            reload()
        }
    }

    /** Takes back the newest change: a removal, a move or a resize. */
    fun undoLast() {
        val m = undos.lastOrNull() ?: return
        if (m.verb == "put") {
            undos = undos.dropLast(1)
            io {
                withContext(Dispatchers.IO) { store.widgets().firstOrNull { it.id == m.id }?.let { store.saveWidget(WidgetPlace.undoPut(it, m.prev)) } }
                reload()
            }
            return
        }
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

    private fun othersOn(page: Int, except: String) = cellsOn(page, except)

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

    override fun onCleared() { if (current === this) current = null }

    companion object {
        /** The home screen's widget model, so a chat card can ask it to place a widget. Null when the launcher is not running. */
        @Volatile var current: WidgetsViewModel? = null
        const val MAX_WIDGETS = 12
        const val MAX_PAGES = 3
        const val UNDO_MS = 24L * 60 * 60 * 1000
    }
}
