package com.ajstudio.pomodecklauncher.chat

import android.app.Application
import android.app.usage.UsageStatsManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ajstudio.pomodecklauncher.actions.Action
import com.ajstudio.pomodecklauncher.actions.ActionRunner
import com.ajstudio.pomodecklauncher.actions.LocalParser
import com.ajstudio.pomodecklauncher.agents.AgentRunner
import com.ajstudio.pomodecklauncher.ai.HybridAi
import com.ajstudio.pomodecklauncher.ai.Job
import com.ajstudio.pomodecklauncher.ai.Source
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.data.Ghosts
import com.ajstudio.pomodecklauncher.data.LayoutStore
import com.ajstudio.pomodecklauncher.data.Memory
import com.ajstudio.pomodecklauncher.data.Resolved
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.domain.LookPrefs
import com.ajstudio.pomodecklauncher.domain.MemKind
import com.ajstudio.pomodecklauncher.domain.Recall
import com.ajstudio.pomodecklauncher.domain.RoleModel
import com.ajstudio.pomodecklauncher.domain.Route
import com.ajstudio.pomodecklauncher.domain.Sessionizer
import com.ajstudio.pomodecklauncher.domain.TaskTemplates
import com.ajstudio.pomodecklauncher.domain.TimeWaste
import com.ajstudio.pomodecklauncher.domain.Warm
import com.ajstudio.pomodecklauncher.domain.goal
import com.ajstudio.pomodecklauncher.home.Reorder
import com.ajstudio.pomodecklauncher.home.UndoLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.ZoneId
import java.util.Calendar

class UiMessage(val id: Long, val role: String, val text: String, val surface: Surface?)

/** [threadId] null shows the thread list. */
data class ChatUi(
    val threads: List<ChatThread> = emptyList(),
    val threadId: Long? = null,
    val messages: List<UiMessage> = emptyList(),
    val busy: Boolean = false,
    /** "Use cloud for this chat" for the open thread. Off until the person turns it on. */
    val cloudOn: Boolean = false,
)

/**
 * The chat: three lanes, one tool registry. Lane 1 is the offline parser, lane 2 asks the on-device model for one
 * JSON tool call, lane 3 asks the cloud (only when this thread allows it, or for one question the person sends).
 * A thread is only for reading back. Every model call is built from the new message, at most two earlier typed lines
 * and goal text (ChatPrompts). Message text is never logged.
 */
class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val store = SqliteUsageStore.get(app)
    private val registry = ToolRegistry()
    private val layouts = LayoutStore<AppEntry>(store, key = { it.key })
    @Volatile private var entries: List<AppEntry> = emptyList()
    private val core = ChatCore(registry, AndroidEnv())
    private val _ui = MutableStateFlow(ChatUi())
    val ui: StateFlow<ChatUi> = _ui

    /** Set by MainActivity: the "More detail" button on the screen time card. */
    var onOpenInsight: (() -> Unit)? = null

    private fun cloudKey(tid: Long) = "chat.cloud.$tid"
    private fun chipLocal() = LOCAL_CHIP

    /** Set by the side panel's activity: a cloud "search" is answered in place, never opened in a browser. */
    @Volatile var panelMode = false

    /** A thread to show on the next [open] (set by the floating Pomo's "Open chat"). Used once. */
    @Volatile var startThread: Long? = null

    /** Called each time the chat opens. */
    fun open() {
        viewModelScope.launch {
            val (apps, threads) = withContext(Dispatchers.IO) { store.dropEmptyThreads(); Apps.load(ctx) to store.threads() }
            entries = apps
            _ui.value = ChatUi(threads = threads)
            val want = startThread?.also { startThread = null }
            if (want != null && threads.any { it.id == want }) showThread(want)
            else if (threads.isEmpty()) newThread()
        }
    }

    /**
     * The floating Pomo's quick ask: a new thread, the same lanes as the chat, then [done] with the thread id and Pomo's
     * reply line. Changes still wait behind their Confirm card in the thread, so nothing is changed from the overlay.
     */
    fun quickAsk(text: String, done: (threadId: Long, answer: String) -> Unit) {
        val t = text.trim()
        if (t.isEmpty()) return
        viewModelScope.launch {
            val (apps, id) = withContext(Dispatchers.IO) { Apps.load(ctx) to store.createThread(t.take(28), System.currentTimeMillis()) }
            entries = apps
            showThread(id)
            sendIn(id, t)
            val answer = _ui.value.messages.lastOrNull { it.role == "pomo" }?.text ?: HINT
            done(id, answer)
        }
    }

    fun newThread() {
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) { store.dropEmptyThreads(); store.createThread(ChatStore.NEW_CHAT, System.currentTimeMillis()) }
            showThread(id)
        }
    }

    fun openThread(id: Long) { viewModelScope.launch { withContext(Dispatchers.IO) { store.dropEmptyThreads(keep = id) }; showThread(id) } }

    fun backToList() {
        viewModelScope.launch { _ui.value = ChatUi(threads = withContext(Dispatchers.IO) { store.dropEmptyThreads(); store.threads() }) }
    }

    fun deleteThread(id: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.deleteThread(id); store.setMeta(cloudKey(id), "0") }
            _ui.value = ChatUi(threads = withContext(Dispatchers.IO) { store.threads() })
        }
    }

    fun deleteAllThreads() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.deleteAllThreads() }
            _ui.value = ChatUi()
        }
    }

    fun setCloud(on: Boolean) {
        val tid = _ui.value.threadId ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.setMeta(cloudKey(tid), if (on) "1" else "0") }
            _ui.value = _ui.value.copy(cloudOn = on)
        }
    }

    private suspend fun showThread(id: Long) {
        val (msgs, cloud, threads) = withContext(Dispatchers.IO) { Triple(store.messages(id), store.meta(cloudKey(id)) == "1", store.threads()) }
        _ui.value = ChatUi(threads = threads, threadId = id, messages = msgs.map(::toUi), cloudOn = cloud)
    }

    private suspend fun reload() {
        val tid = _ui.value.threadId ?: return
        val msgs = withContext(Dispatchers.IO) { store.messages(tid) }
        _ui.value = _ui.value.copy(messages = msgs.map(::toUi))
    }

    private fun toUi(m: ChatMessage) = UiMessage(m.id, m.role, m.text, CardJson.parse(m.cardJson))

    private suspend fun post(tid: Long, role: String, text: String, card: String?) {
        withContext(Dispatchers.IO) { store.addMessage(tid, role, text, card, System.currentTimeMillis()) }
        reload()
    }

    // --- Sending ---

    fun send(text: String) {
        val t = text.trim()
        val tid = _ui.value.threadId ?: return
        if (t.isEmpty() || _ui.value.busy) return
        _ui.value = _ui.value.copy(busy = true)
        viewModelScope.launch {
            sendIn(tid, t)
        }
    }

    private suspend fun sendIn(tid: Long, t: String) {
        _ui.value = _ui.value.copy(busy = true)
        try {
            val prev = withContext(Dispatchers.IO) { store.messages(tid).filter { it.role == "user" }.map { it.text } }
            if (prev.isEmpty()) withContext(Dispatchers.IO) { store.renameThread(tid, t.take(28)) }
            post(tid, "user", t, null)
            respond(tid, t, prev)
        } finally {
            _ui.value = _ui.value.copy(busy = false, threads = withContext(Dispatchers.IO) { store.threads() })
        }
    }

    private suspend fun respond(tid: Long, text: String, prev: List<String>) {
        // Lane 1: the offline parser. Instant, no model.
        val plan = withContext(Dispatchers.IO) { if (ToolMap.fromText(text) != null) null else LocalParser.parse(text, entries) }
        val local = ToolMap.fromText(text) ?: plan?.let { ToolMap.fromAction(it.action) }
        if (local != null) return step(tid, local, chipLocal())

        // Lane 2: the on-device model, for one JSON tool call.
        val goalLocal = withContext(Dispatchers.IO) { Recall.pick(store.all(), text, Route.ON_DEVICE_ONLY) }
        val reply = HybridAi.askOnDevice(ChatPrompts.onDevice(text, prev, goalLocal, registry))
        if (reply.error == null) {
            val chip = Source.ON_DEVICE.chip()
            return when (val p = ToolJson.parse(reply.text, registry)) {
                is ToolJson.Parsed.Ok -> step(tid, p.call, chip)
                is ToolJson.Parsed.Say -> post(tid, "pomo", p.text, Cards.chipOnly(chip))
                is ToolJson.Parsed.Bad -> post(tid, "pomo", HINT, Cards.chipOnly(chip))
            }
        }
        if (!reply.unavailable) return post(tid, "pomo", reply.error, Cards.chipOnly(LOCAL_CHIP))
        // No on-device model. Lane 3 only when this chat allows it; otherwise ask about this one question.
        if (_ui.value.cloudOn) return cloud(tid, text, prev)
        post(tid, "pomo", Warm.ASK_CLOUD, Cards.consent(text, "Sends your message and your goal text to the cloud." +
            (if (com.ajstudio.pomodecklauncher.domain.CloudSummary.isOn(store::meta)) com.ajstudio.pomodecklauncher.domain.CloudSummary.CONSENT_EXTRA else " Nothing else.")))
    }

    /** Lane 3: one cloud call. Message, up to two earlier typed lines and goal text only. */
    private suspend fun cloud(tid: Long, text: String, prev: List<String>) {
        val goal = withContext(Dispatchers.IO) { Recall.pick(store.all(), text, Route.CLOUD_POSSIBLE) }
        // The usage summary goes only when the person turned that switch on in Deck, Privacy.
        val usage = com.ajstudio.pomodecklauncher.ai.LiveAi.cloudUsage(ctx)
        val r = HybridAi.askCloudTool(ChatPrompts.cloud(text, prev, goal, usage))
        val chip = Source.CLOUD.chip()
        when {
            r.error != null -> post(tid, "pomo", r.error, Cards.chipOnly(LOCAL_CHIP))
            r.call != null && panelMode && r.call.tool == "search" -> {
                // In the panel the person stays in the app underneath: answer here instead of opening a web search.
                val a = HybridAi.askCloud(ChatPrompts.cloudText(text, prev, goal, usage), Job.CHAT)
                post(tid, "pomo", a.error ?: a.text.take(400).ifBlank { HINT }, Cards.chipOnly(if (a.error == null) chip else LOCAL_CHIP))
            }
            r.call != null -> step(tid, r.call, chip)
            r.text.isNotBlank() -> post(tid, "pomo", r.text.take(400), Cards.chipOnly(chip))
            else -> post(tid, "pomo", HINT, Cards.chipOnly(chip))
        }
    }

    private suspend fun step(tid: Long, call: ToolCall, chip: String) {
        val s = withContext(Dispatchers.IO) {
            runCatching { core.handle(call, chip) }.getOrElse { ChatCore.Step.Reply(Warm.CANT_REACH, Cards.chipOnly(chip)) }
        }
        when (s) {
            is ChatCore.Step.Reply -> post(tid, "pomo", liveUsage(call, s.text), s.cardJson)
            is ChatCore.Step.Ask -> post(tid, "pomo", s.text, s.cardJson)
        }
    }

    /**
     * The usage reply: the numbers are on the card, and Pomo's sentence over it is written live on this phone from the digest
     * (or stated as plain facts). No line means the plain heading stays. Never the cloud: usage lines never leave the phone.
     */
    private suspend fun liveUsage(call: ToolCall, text: String): String {
        if (call.tool != "usage_summary" || text != USAGE_HEAD) return text
        return com.ajstudio.pomodecklauncher.ai.LiveAi.line(ctx, com.ajstudio.pomodecklauncher.domain.LineKind.USAGE_REPLY, asked = true)?.text ?: text
    }

    /**
     * The peek panel's ask: same lanes as [quickAsk], but every panel ask lands in ONE rolling "Quick asks" thread per day.
     * [done] gets the thread id and Pomo's last message (id, text, card), so the panel can show it and run its card buttons.
     */
    fun panelAsk(text: String, done: (threadId: Long, last: UiMessage?) -> Unit) {
        val t = text.trim()
        if (t.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val (apps, id) = withContext(Dispatchers.IO) {
                val today = PeekThreads.dayKey(now, ZoneId.systemDefault())
                val keep = PeekThreads.reuse(store.meta(PeekSettings.THREAD), today, store.threads().map { it.id }.toSet())
                Apps.load(ctx) to (keep ?: store.createThread(PeekThreads.TITLE, now).also { store.setMeta(PeekSettings.THREAD, PeekThreads.stored(today, it)) })
            }
            entries = apps
            showThread(id)
            sendIn(id, t)
            withContext(Dispatchers.IO) { store.renameThread(id, PeekThreads.TITLE) }   // sendIn names an empty thread after the question
            done(id, _ui.value.messages.lastOrNull { it.role == "pomo" })
        }
    }

    /** The panel's own path for a card button: no open thread needed. Returns Pomo's text and a card (a Confirm for tools that change something). */
    fun panelStep(call: ToolCall, chip: String, done: (text: String, cardJson: String?) -> Unit) {
        viewModelScope.launch {
            val s = withContext(Dispatchers.IO) { runCatching { core.handle(call, chip) }.getOrElse { ChatCore.Step.Reply(Warm.CANT_REACH, Cards.chipOnly(chip)) } }
            when (s) { is ChatCore.Step.Reply -> done(s.text, s.cardJson); is ChatCore.Step.Ask -> done(s.text, s.cardJson) }
        }
    }

    /** The panel's Confirm button for a [panelStep] card. Same re-validation as the chat's. */
    fun panelConfirm(a: CardAction, chip: String?, done: (text: String, cardJson: String?) -> Unit) {
        viewModelScope.launch {
            val call = ToolCall(a.context["tool"].orEmpty(), argsOf(a.context["args"]))
            val s = withContext(Dispatchers.IO) { runCatching { core.confirmed(call, chip) }.getOrElse { ChatCore.Step.Reply(Warm.CANT_REACH, Cards.chipOnly(chip.orEmpty())) } }
            when (s) { is ChatCore.Step.Reply -> done(s.text, s.cardJson); is ChatCore.Step.Ask -> done(s.text, s.cardJson) }
        }
    }
    // --- Card buttons ---

    fun onCardAction(msgId: Long, a: CardAction) {
        val tid = _ui.value.threadId ?: return
        viewModelScope.launch {
            val chip = _ui.value.messages.firstOrNull { it.id == msgId }?.surface?.chip
            when (a.name) {
                Cards.CONFIRM_ACT -> {
                    val call = ToolCall(a.context["tool"].orEmpty(), argsOf(a.context["args"]))
                    val s = withContext(Dispatchers.IO) {
                        runCatching { core.confirmed(call, chip) }.getOrElse { ChatCore.Step.Reply(Warm.CANT_REACH, Cards.chipOnly(chip.orEmpty())) }
                    }
                    when (s) {
                        is ChatCore.Step.Reply -> replace(msgId, s.text, s.cardJson)
                        is ChatCore.Step.Ask -> replace(msgId, s.text, s.cardJson)
                    }
                }
                Cards.CANCEL -> replace(msgId, "Okay, I left it as it was.", Cards.note("Okay, I left it as it was.", chip))
                Cards.KEEP_HERE -> replace(msgId, Warm.KEPT_LOCAL, Cards.note(Warm.KEPT_LOCAL, chip))
                Cards.OPEN_APP -> entries.firstOrNull { it.component.packageName == a.context["pkg"] }?.let { Apps.launch(ctx, it) }
                Cards.OPEN_ACCESS -> ctx.startActivity(Ghosts.accessIntent(ctx))
                Cards.OPEN_INSIGHT -> onOpenInsight?.invoke()
                Cards.UNDO_LAYOUT -> {
                    val ok = withContext(Dispatchers.IO) { layouts.undo() }
                    val line = if (ok) "Put it back." else "I can't undo that any more."
                    replace(msgId, line, Cards.note(line, chip))
                }
                Cards.LIMIT_ON -> {
                    val pkg = a.context["pkg"].orEmpty(); val mins = a.context["minutes"]?.toIntOrNull() ?: return@launch
                    val on = a.context["on"] == "true"
                    withContext(Dispatchers.IO) { store.setLimit(pkg, mins, on) }
                    val label = entries.firstOrNull { it.component.packageName == pkg }?.label ?: "App"
                    replace(msgId, "Limit ${if (on) "on" else "off"} for $label.", Cards.limitSet(label, pkg, mins, on, chip, needsAccess = on && !Ghosts.hasAccess(ctx)))
                }
                Cards.SEND_ONCE -> {
                    val q = a.context["text"].orEmpty()
                    replace(msgId, "Sending just that question.", Cards.note("Sending just that question.", chip))
                    _ui.value = _ui.value.copy(busy = true)
                    try {
                        val prev = withContext(Dispatchers.IO) { store.messages(tid).filter { it.role == "user" }.map { it.text } }.dropLast(1)
                        cloud(tid, q, prev)
                    } finally { _ui.value = _ui.value.copy(busy = false) }
                }
            }
        }
    }

    private suspend fun replace(msgId: Long, text: String, card: String?) {
        withContext(Dispatchers.IO) { store.updateMessage(msgId, text, card) }
        reload()
    }

    private fun argsOf(json: String?): Map<String, String> = runCatching {
        val o = JSONObject(json.orEmpty()); o.keys().asSequence().associateWith { o.optString(it) }
    }.getOrDefault(emptyMap())

    // --- The phone side of the tools ---

    private inner class AndroidEnv : ToolEnv {
        private fun entry(a: AppRef) = entries.firstOrNull { it.label == a.label && it.component.packageName == a.pkg }
        override fun apps() = entries.map { AppRef(it.label, it.component.packageName) }
        override fun open(app: AppRef) { entry(app)?.let { Apps.launch(ctx, it) } }

        private fun move(app: AppRef, where: String, apply: Boolean): MoveCheck {
            val e = entry(app) ?: return MoveCheck(false, "I can't find that app.")
            val spot = Where.parse(where) ?: return MoveCheck(false, "I couldn't work out where.")
            val r: Resolved<AppEntry> = layouts.resolve(entries, Apps.dock(ctx, entries))
            val cols = LookPrefs.from(store::meta).columns
            // shortcut: page size is estimated from the column count; the home screen knows the real one. Fine for dock, first and beside; "page N" can differ by a few places.
            val caps = Reorder.Caps(cols * 3, cols * 5)
            val next = Reorder.place(Reorder.Arrangement(r.grid, r.dock), e, spot, caps) { it.label }
                ?: return MoveCheck(false, if (spot is Reorder.Spot.Dock) "The dock holds five apps. Move one out first?" else "I couldn't find a place for ${e.label} there.")
            if (next.grid == r.grid && next.dock == r.dock) return MoveCheck(false, "${e.label} is already there.")
            if (apply) {
                val label = UndoLabel.of(r.grid.map { it.label }, r.dock.map { it.label }, r.essentials, next.grid.map { it.label }, next.dock.map { it.label }, r.essentials)
                layouts.commit(r, Resolved(next.grid, next.dock, r.essentials, r.favs))
                store.setMeta("layout.undo_label", label)
            }
            return MoveCheck(true, "")
        }
        override fun planMove(app: AppRef, where: String) = move(app, where, false)
        override fun move(app: AppRef, where: String) = move(app, where, true)

        override fun setLimit(app: AppRef, minutes: Int) { store.setLimit(app.pkg, minutes, true) }

        override fun hasUsageAccess() = Ghosts.hasAccess(ctx)

        override fun usage(): UsageSummary {
            if (!Ghosts.hasAccess(ctx)) return UsageSummary(false, emptyList(), emptyList())
            val now = System.currentTimeMillis()
            val start = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
            val um = ctx.getSystemService(UsageStatsManager::class.java)
            val ms = um.queryAndAggregateUsageStats(start, now).mapValues { it.value.totalTimeInForeground }
            val labels = entries.associate { it.component.packageName to it.label }
            val top = ms.filter { it.key in labels && it.key != ctx.packageName && it.value >= 60_000L }.entries
                .sortedByDescending { it.value }.take(5).map { Triple(labels.getValue(it.key), it.key, ((it.value + 30_000) / 60_000).toInt()) }
            val dock = Apps.dock(ctx, entries).map { it.component.packageName }.toSet()
            val roles = RoleModel(AgentRunner.categories(ctx, labels.keys), essentials = dock)
            val sessions = Sessionizer.build(store.events(now - 14 * 86_400_000L, now), now)
            val notes = TimeWaste.evaluate(sessions, now, ZoneId.systemDefault(), { roles.role(it) }, { labels[it] ?: it }).take(2).map { it.line }
            return UsageSummary(true, top, notes)
        }

        override fun startTask(goal: String) {
            store.create(goal, TaskTemplates.prepare(goal, java.time.LocalDate.now()), System.currentTimeMillis())
        }
        override fun search(query: String) = ActionRunner.run(ctx, Action.WebSearch(query))
        override fun remember(text: String) { store.add(MemKind.FACT, text, System.currentTimeMillis()) }
        override fun forget(query: String) = store.forget(query)
        override fun note(text: String) = Memory.addNote(ctx, text)
        override fun setGoal(goal: String) = Memory.setGoal(ctx, goal)
        override fun alarm(hour: Int, minute: Int, label: String) = ActionRunner.run(ctx, Action.Alarm(hour, minute, label))
        override fun timer(minutes: Int, label: String) = ActionRunner.run(ctx, Action.Timer(minutes, label))
        override fun dial(who: String) = ActionRunner.run(ctx, Action.Dial(who))
    }

    companion object {
        const val LOCAL_CHIP = "on phone"
        const val HINT = "I didn't quite get that. Try: open Clock, limit an app to 30 min, or how much did I use my phone today."
        private fun Source.chip() = when (this) { Source.ON_DEVICE, Source.LOCAL -> "on phone"; Source.CLOUD -> "cloud"; Source.NONE -> "" }
    }
}
