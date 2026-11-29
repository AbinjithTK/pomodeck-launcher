package com.ajstudio.pomodecklauncher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ajstudio.pomodecklauncher.actions.Action
import com.ajstudio.pomodecklauncher.actions.ActionRunner
import com.ajstudio.pomodecklauncher.actions.LocalParser
import com.ajstudio.pomodecklauncher.actions.Plan
import com.ajstudio.pomodecklauncher.ai.AiReply
import com.ajstudio.pomodecklauncher.ai.HybridAi
import com.ajstudio.pomodecklauncher.ai.Pomo
import com.ajstudio.pomodecklauncher.ai.Source
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.data.Ghosts
import com.ajstudio.pomodecklauncher.data.Memory
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.agents.AgentRunner
import com.ajstudio.pomodecklauncher.domain.Dodge
import com.ajstudio.pomodecklauncher.domain.HauntTracker
import com.ajstudio.pomodecklauncher.domain.Insight
import com.ajstudio.pomodecklauncher.domain.SuggestedAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

data class HomeState(
    val apps: List<AppEntry> = emptyList(),
    val dock: List<AppEntry> = emptyList(),
    val pomoLine: AiReply? = null,
    val plan: Plan? = null,
    val answer: AiReply? = null,
    val asking: Boolean = false,
    val goal: String = "",
    val onDeviceStatus: String = "",
    /** packageName -> last used time, for apps shown as ghosts. */
    val ghosts: Map<String, Long> = emptyMap(),
    /** Show the one-time "turn on ghost apps" offer. */
    val ghostOffer: Boolean = false,
    /** Apps the user chose to haunt: they slip away from the finger before opening. */
    val haunted: Set<String> = emptySet(),
    /** Newest thing the local agents noticed, shown in Pomo's card until dismissed. */
    val insight: Insight? = null,
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val store = SqliteUsageStore.get(app)
    private val tracker = HauntTracker()
    private val _state = MutableStateFlow(HomeState(goal = Memory.goal(app), haunted = store.haunted()))
    val state: StateFlow<HomeState> = _state

    init {
        viewModelScope.launch {
            _state.value = _state.value.copy(onDeviceStatus = HybridAi.onDeviceStatus())
        }
    }

    private var loadingApps = false
    fun refreshApps() {
        if (loadingApps) return
        loadingApps = true
        viewModelScope.launch {
            val (apps, dock, ghosts) = withContext(Dispatchers.Default) {
                val all = Apps.load(ctx)
                val d = Apps.dock(ctx, all)
                val dockSet = d.map { it.component }.toSet()
                val grid = all.filter { it.component !in dockSet }
                Triple(grid, d, Ghosts.find(ctx, grid))
            }
            _state.value = _state.value.copy(
                apps = apps, dock = dock, ghosts = ghosts,
                ghostOffer = !Ghosts.hasAccess(ctx) && !Ghosts.offerDismissed(ctx),
            )
            loadingApps = false
        }
    }

    private var lastLineAt = 0L
    fun onHomeShown() {
        val now = System.currentTimeMillis()
        runAgents() // AgentRunner throttles itself
        if (now - lastLineAt < 30 * 60_000 && _state.value.pomoLine != null) return
        lastLineAt = now
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val goal = _state.value.goal
        // Show the hand-written line at once, then replace it with the model's if one answers.
        _state.value = _state.value.copy(pomoLine = AiReply(Pomo.localLine(hour, goal), Source.LOCAL))
        viewModelScope.launch {
            val reply = HybridAi.ask(Pomo.lineFor(hour, goal))
            if (reply.error == null && reply.text.isNotBlank()) {
                _state.value = _state.value.copy(pomoLine = reply)
            }
        }
    }

    /** Typed text: first understood on the phone by rules (instant), else sent to the model. */
    fun submit(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        LocalParser.parse(t, _state.value.apps + _state.value.dock)?.let { plan ->
            _state.value = _state.value.copy(plan = plan, answer = null)
            return
        }
        _state.value = _state.value.copy(asking = true, plan = null, answer = null)
        viewModelScope.launch {
            val reply = HybridAi.ask(Pomo.askPrompt(t, _state.value.goal))
            _state.value = _state.value.copy(asking = false, answer = reply)
        }
    }

    fun confirmPlan() {
        val plan = _state.value.plan ?: return
        when (val a = plan.action) {
            is Action.Note -> {
                Memory.addNote(ctx, a.text)
                _state.value = _state.value.copy(plan = null,
                    pomoLine = AiReply("Saved. That's ${Memory.noteCount(ctx)} notes so far.", Source.LOCAL))
                return
            }
            is Action.SetGoal -> {
                Memory.setGoal(ctx, a.goal)
                _state.value = _state.value.copy(plan = null, goal = a.goal,
                    pomoLine = AiReply("Got it: ${a.goal}. I'll keep it in mind.", Source.LOCAL))
                lastLineAt = 0
                return
            }
            else -> ActionRunner.run(ctx, a)
        }
        _state.value = _state.value.copy(plan = null)
    }

    fun dismiss() { _state.value = _state.value.copy(plan = null, answer = null) }

    // --- Ghost apps ---
    fun turnOnGhosts() { ctx.startActivity(Ghosts.accessIntent(ctx)) }

    fun dismissGhostOffer() {
        Ghosts.dismissOffer(ctx)
        _state.value = _state.value.copy(ghostOffer = false)
    }

    fun bringBack(app: AppEntry) {
        Ghosts.keep(ctx, app.component.packageName)
        _state.value = _state.value.copy(
            ghosts = _state.value.ghosts - app.component.packageName,
            pomoLine = AiReply("${app.label} is back. I won't ghost it again.", Source.LOCAL),
        )
    }

    fun layToRest(app: AppEntry) {
        // Android's own uninstall screen; the user confirms there. The list refreshes on return.
        ctx.startActivity(Ghosts.uninstallIntent(app.component.packageName))
    }

    fun ghostLine(app: AppEntry): String =
        Ghosts.line(app.label, _state.value.ghosts[app.component.packageName] ?: 0L)

    // --- Haunted apps ---
    fun isHaunted(app: AppEntry) = app.component.packageName in _state.value.haunted

    /** Called on a tap of a haunted app. The UI animates a dodge or opens the app. */
    fun tapHaunted(app: AppEntry): HauntTracker.Result {
        val now = System.currentTimeMillis()
        recordGiveUps(now)
        val r = tracker.tap(app.component.packageName, now)
        if (r == HauntTracker.Result.Open) openAnyway(app)
        return r
    }

    /** Long-press "Open now", or the tap after the dodges. Always allowed. */
    fun openAnyway(app: AppEntry) {
        viewModelScope.launch(Dispatchers.IO) { store.addDodge(Dodge(app.component.packageName, System.currentTimeMillis(), true)) }
        Apps.launch(ctx, app)
    }

    fun setHaunted(app: AppEntry, on: Boolean) {
        store.setHaunted(app.component.packageName, on)
        val set = store.haunted()
        _state.value = _state.value.copy(
            haunted = set,
            insight = null,
            pomoLine = AiReply(
                if (on) "${app.label} is haunted now. It'll slip away twice before it opens. Long-press opens it straight away."
                else "${app.label} is back to normal.",
                Source.LOCAL,
            ),
        )
    }

    private fun recordGiveUps(now: Long) {
        val gone = tracker.expire(now)
        if (gone.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) { gone.forEach { store.addDodge(Dodge(it, now, false)) } }
    }

    // --- Local agents ---
    private fun runAgents() {
        recordGiveUps(System.currentTimeMillis())
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                runCatching { AgentRunner.run(ctx, foreground = true) }.getOrNull()
            }
            report?.insights?.firstOrNull()?.let { _state.value = _state.value.copy(insight = it) }
        }
    }

    fun dismissInsight() { _state.value = _state.value.copy(insight = null) }

    fun applyInsight(i: Insight) {
        when (val a = i.action) {
            is SuggestedAction.Haunt -> _state.value.apps.firstOrNull { it.component.packageName == a.pkg }
                ?.let { setHaunted(it, true) }
            is SuggestedAction.SetWindDown, SuggestedAction.ShowGhosts, null -> dismissInsight()
        }
    }

    fun insightButton(i: Insight): String? = when (i.action) {
        is SuggestedAction.Haunt -> "Haunt it"
        else -> null
    }
}

fun Source.label(): String = when (this) {
    Source.ON_DEVICE -> "on phone"
    Source.CLOUD -> "cloud"
    Source.LOCAL -> "on phone"
    Source.NONE -> ""
}
