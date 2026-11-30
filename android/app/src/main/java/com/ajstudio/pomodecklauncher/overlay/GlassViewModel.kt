package com.ajstudio.pomodecklauncher.overlay

import android.app.Application
import androidx.compose.runtime.getValue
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
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.data.WidgetBuilds
import com.ajstudio.pomodecklauncher.domain.QuickChat
import com.ajstudio.pomodecklauncher.widget.BuildCopy
import com.ajstudio.pomodecklauncher.widget.BuildFail
import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.Effect
import com.ajstudio.pomodecklauncher.widget.RepairLoop
import com.ajstudio.pomodecklauncher.widget.RunResult
import com.ajstudio.pomodecklauncher.widget.TemplateFill
import com.ajstudio.pomodecklauncher.widget.TemplateId
import com.ajstudio.pomodecklauncher.widget.TemplateMatch
import com.ajstudio.pomodecklauncher.widget.Templates
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetEngine
import com.ajstudio.pomodecklauncher.widget.WidgetPrompts
import com.ajstudio.pomodecklauncher.widget.WidgetRec
import com.ajstudio.pomodecklauncher.widget.WidgetSchedule
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import com.ajstudio.pomodecklauncher.widget.WidgetValidator
import com.ajstudio.pomodecklauncher.widget.connector.ConnShapes
import com.ajstudio.pomodecklauncher.widget.connector.WidgetRefresh
import com.ajstudio.pomodecklauncher.ui.WidgetCallbacks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.UUID

/** What the response area of the glass chat shows besides an ordinary answer. */
sealed class GlassStage {
    data object Idle : GlassStage()
    /** "Send this to build your widget?" Nothing leaves the phone until Send. [text] is exactly what goes out. */
    data class Consent(val ask: String, val change: Boolean, val text: String) : GlassStage()
    data class Building(val step: String) : GlassStage()
    data class Note(val line: String) : GlassStage()
}

/** The one widget made in the chat. It is saved as a `chat` row, so it runs through the same engine and connection guard as on home. */
class LiveCard(
    val id: String, val chain: SpecChain, val spec: WidgetSpec, val state: WState, val inputs: Map<String, String>,
    val ask: String, val note: String? = null,
)

/**
 * The widget side of the glass chat. "make a widget that shows ..." runs the existing builder with its consent rules; the result
 * is a live card; "Change it" revises the same spec by the next line; Undo steps back one; Add to home hands the card to home.
 */
class GlassViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val store by lazy { SqliteUsageStore.get(ctx) }

    var said by mutableStateOf<String?>(null)
    var stage by mutableStateOf<GlassStage>(GlassStage.Idle)
    var card by mutableStateOf<LiveCard?>(null)
    /** True after "Change it": the next line revises the card. */
    var reviseNext by mutableStateOf(false)
    var now by mutableStateOf(System.currentTimeMillis())
    val strips = mutableStateMapOf<String, String>()

    private var job: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            while (true) { delay(15_000); now = System.currentTimeMillis() }
        }
        viewModelScope.launch(Dispatchers.IO) {
            // A card that was never put on home is cleared after a day.
            val cut = System.currentTimeMillis() - DAY_MS
            runCatching { store.widgets().filter { it.state == WidgetRec.CHAT && it.updated < cut }.forEach { store.softDelete(it.id, 1) } }
        }
    }

    /** The panel was opened again: start clean. */
    fun reset() { job?.cancel(); said = null; stage = GlassStage.Idle; card = null; reviseNext = false }

    /** Routes a typed line. Returns the text for an ordinary question (the caller asks Pomo), or null when this handled it. */
    fun route(text: String): String? {
        val intent = GlassRoute.route(text, reviseNext, QuickChat::isWidgetAsk) ?: return null
        said = text.trim()
        return when (intent) {
            is GlassIntent.Make -> { reviseNext = false; make(intent.ask); null }
            is GlassIntent.Change -> { reviseNext = false; change(intent.ask); null }
            is GlassIntent.Chat -> intent.text
        }
    }

    // --- make ---

    private fun make(ask: String) {
        job?.cancel()
        stage = GlassStage.Building("Reading your idea")
        job = viewModelScope.launch {
            // R: plain words pick a template, instantly, nothing leaves.
            val m = TemplateMatch.match(ask)?.takeIf { it.id != TemplateId.API }
            if (m != null) { fromJson(Templates.build(m.id, m.params), "template", ask, null); return@launch }
            // D: the phone's own model may pick a template and fill its knobs.
            val reply = withContext(Dispatchers.IO) { HybridAi.askOnDevice(TemplateFill.prompt(ask)) }
            val fill = if (reply.error == null && reply.source == Source.ON_DEVICE) TemplateFill.parse(reply.text) else null
            if (fill != null && fill.id != TemplateId.API) { fromJson(Templates.build(fill.id, fill.params), "on_device", ask, null); return@launch }
            toConsent(ask, change = false)
        }
    }

    private fun fromJson(json: String, source: String, ask: String, keep: LiveCard?) {
        val spec = WidgetValidator.validate(json).spec
        if (spec == null) { stage = GlassStage.Note("I could not build that one. Try other words."); return }
        viewModelScope.launch { show(json, spec, source, ask, keep) }
    }

    /** Before anything is sent: is the cloud there, allowed, and under today's limit? Then the consent card. */
    private fun toConsent(ask: String, change: Boolean) {
        val why = when {
            !HybridAi.configured -> BuildFail.NOT_SET_UP
            !AiConfig.routing.allows(Job.WIDGET) -> BuildFail.OFF
            WidgetBuilds.capReached(store) -> BuildFail.DAILY
            else -> null
        }
        if (why != null) { stage = GlassStage.Note(BuildCopy.line(why)); return }
        val live = card
        val text = if (change && live != null) WidgetPrompts.revise(ask, live.spec.w, live.spec.h, live.chain.current?.json.orEmpty(), shapes())
        else WidgetPrompts.build(ask, NEW_W, NEW_H, shapes())
        stage = GlassStage.Consent(ask, change, text)
    }

    private fun shapes() = ConnShapes.forPrompt(store.connections(), WidgetRefresh.meta(store))

    /** Send: the request text and the size go to the cloud. */
    fun send() {
        val c = stage as? GlassStage.Consent ?: return
        val keep = if (c.change) card else null
        job?.cancel()
        stage = GlassStage.Building(BuildCopy.READING)
        job = viewModelScope.launch {
            withContext(Dispatchers.IO) { WidgetBuilds.count(store, System.currentTimeMillis()) }
            val w = keep?.spec?.w ?: NEW_W
            val h = keep?.spec?.h ?: NEW_H
            val first = if (keep != null) c.text else null
            val out = withContext(Dispatchers.IO) {
                RepairLoop.run(c.ask, w, h, AiConfig.build, { HybridAi.buildWidget(it) }, { s -> stage = GlassStage.Building(s) }, shapes(), first)
            }
            when (out) {
                is RepairLoop.Outcome.Ready -> show(out.json, out.spec, out.source.name.lowercase(), c.ask, keep)
                is RepairLoop.Outcome.Invalid -> stage = GlassStage.Note(BuildCopy.line(BuildFail.INVALID))
                is RepairLoop.Outcome.Failed -> stage = GlassStage.Note(BuildCopy.line(out.why))
            }
        }
    }

    /** Keep it here: nothing was sent. */
    fun keepHere() { stage = GlassStage.Note(BuildCopy.KEPT.substringBefore(" Here are")) }

    fun cancelBuild() { job?.cancel(); stage = GlassStage.Note(BuildCopy.line(BuildFail.CANCELLED)) }

    // --- the live card ---

    /** Saves the spec as a `chat` row (so it runs like a placed widget) and shows it. A revision keeps entries when the shape allows. */
    private suspend fun show(json: String, spec: WidgetSpec, source: String, ask: String, keep: LiveCard?) {
        val id = keep?.id ?: ("c" + UUID.randomUUID().toString().replace("-", "").take(10))
        val t = System.currentTimeMillis()
        val chain = (keep?.chain ?: SpecChain()).push(CardSpec(json, spec.name, source, spec.w, spec.h))
        val st = withContext(Dispatchers.IO) {
            if (keep == null) card?.let { old -> runCatching { store.softDelete(old.id, 1) } }
            store.saveWidget(WidgetRec(id, spec.name, json, chain.steps.size, WidgetRec.CHAT, source, 0, Cells(0, 0, spec.w, spec.h), "card", ask, created = t, updated = t))
            val old = keep?.spec
            val state = if (old != null && WidgetEngine.sameShape(old, spec)) WidgetEngine.prune(spec, store.loadState(spec, id), t) else WidgetEngine.initial(spec)
            store.saveState(id, state)
            state
        }
        card = LiveCard(id, chain, spec, st, keep?.inputs.orEmpty(), ask)
        stage = GlassStage.Idle
        refreshOnShow()
    }

    private fun refreshOnShow() {
        val c = card ?: return
        val action = c.spec.schedules.map { it.action }.plus(c.spec.actions).firstOrNull { WidgetSchedule.hasCall(c.spec, it) } ?: return
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { WidgetRefresh.run(ctx, c.id, action, c.inputs) }.getOrNull() }
            afterRun(c.id, r)
        }
    }

    /** "Change it": the next line revises the open card. */
    fun changeIt() { if (card != null) { reviseNext = true; stage = GlassStage.Idle } }

    private fun change(text: String) {
        if (card == null) { make(text); return }
        job?.cancel()
        // A simple change needs the cloud and the same consent as a new widget.
        toConsent(text, change = true)
        if (stage is GlassStage.Note) return
        said = text
    }

    /** Undo goes back exactly one step. The saved row and the card move together. */
    fun undo() {
        val c = card ?: return
        if (!c.chain.canUndo) return
        val chain = c.chain.undo()
        val prev = chain.current ?: return
        val spec = WidgetValidator.validate(prev.json).spec ?: return
        viewModelScope.launch {
            val st = withContext(Dispatchers.IO) {
                val t = System.currentTimeMillis()
                store.saveWidget(WidgetRec(c.id, spec.name, prev.json, chain.steps.size, WidgetRec.CHAT, prev.source, 0, Cells(0, 0, spec.w, spec.h), "card", c.ask, created = t, updated = t))
                val state = if (WidgetEngine.sameShape(c.spec, spec)) WidgetEngine.prune(spec, store.loadState(spec, c.id), t) else WidgetEngine.initial(spec)
                store.saveState(c.id, state)
                state
            }
            card = LiveCard(c.id, chain, spec, st, c.inputs, c.ask)
        }
    }

    // --- running the card ---

    private fun reload(id: String) {
        val c = card?.takeIf { it.id == id } ?: return
        viewModelScope.launch {
            val st = withContext(Dispatchers.IO) { store.loadState(c.spec, id) }
            card = card?.takeIf { it.id == id }?.let { LiveCard(it.id, it.chain, it.spec, st, it.inputs, it.ask, it.note) }
        }
    }

    private fun afterRun(id: String, r: RunResult?) {
        when (r) {
            is RunResult.Ok -> { for (e in r.effects) if (e is Effect.OpenApp) openApp(e.label); if (r.clearInputs.isNotEmpty()) setInputs(id) { it - r.clearInputs.toSet() }; reload(id) }
            is RunResult.Failed -> strips[id] = "That did not go through. Your entries are safe."
            null -> {}
        }
    }

    private fun setInputs(id: String, f: (Map<String, String>) -> Map<String, String>) {
        val c = card?.takeIf { it.id == id } ?: return
        card = LiveCard(c.id, c.chain, c.spec, c.state, f(c.inputs), c.ask, c.note)
    }

    val callbacks = WidgetCallbacks(
        onInput = { i, v -> card?.let { setInputs(it.id) { m -> m + (i to v) } } },
        onAction = { a, row -> run(a, row) },
        onSetVar = { v, x, a -> setVar(v, x, a) },
        onTimer = { min, label -> ActionRunner.run(ctx, Action.Timer(min.coerceIn(1, 180), label)) },
        onOpenApp = { openApp(it) },
    )

    private fun run(action: String, rowId: Long?) {
        val c = card ?: return
        strips.remove(c.id)
        viewModelScope.launch {
            val t = System.currentTimeMillis()
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    if (WidgetSchedule.hasCall(c.spec, action)) WidgetRefresh.run(ctx, c.id, action, c.inputs, rowId, t)
                    else WidgetEngine.run(c.spec, store.loadState(c.spec, c.id), action, rowId, c.inputs, t, ZoneId.systemDefault()).also {
                        if (it is RunResult.Ok && it.changed) store.saveState(c.id, it.state)
                    }
                }.getOrNull()
            }
            afterRun(c.id, r)
        }
    }

    private fun setVar(varId: String, value: String, action: String?) {
        val c = card ?: return
        val def = c.spec.vars.firstOrNull { it.id == varId } ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.saveState(c.id, store.loadState(c.spec, c.id).let { it.copy(vars = it.vars + (varId to WidgetEngine.coerce(def.type, value))) }) }
            reload(c.id)
            if (action != null) run(action, null)
        }
    }

    private fun openApp(label: String) {
        viewModelScope.launch {
            val hit = withContext(Dispatchers.IO) { Apps.load(ctx).firstOrNull { it.label.equals(label, ignoreCase = true) } }
            if (hit != null) Apps.launch(ctx, hit)
        }
    }

    /** What home needs to place the card. The row already holds the spec and its entries. */
    fun dropCard(): DropCard? {
        val c = card ?: return null
        val cur = c.chain.current ?: return null
        return DropCard(c.id, c.spec.name, cur.json, c.spec.w, c.spec.h, cur.source, c.ask)
    }

    companion object {
        /** A new cloud-built card is 3 by 2 cells: wide enough to be useful and it still fits the panel at real size. */
        const val NEW_W = 3
        const val NEW_H = 2
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
