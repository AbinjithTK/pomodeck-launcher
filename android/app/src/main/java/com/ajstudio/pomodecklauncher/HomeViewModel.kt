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
import com.ajstudio.pomodecklauncher.data.Memory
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
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val _state = MutableStateFlow(HomeState(goal = Memory.goal(app)))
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
            val (apps, dock) = withContext(Dispatchers.Default) {
                val all = Apps.load(ctx)
                all to Apps.dock(ctx, all)
            }
            // Dock apps are not repeated in the grid.
            val dockSet = dock.map { it.component }.toSet()
            _state.value = _state.value.copy(apps = apps.filter { it.component !in dockSet }, dock = dock)
            loadingApps = false
        }
    }

    private var lastLineAt = 0L
    fun onHomeShown() {
        val now = System.currentTimeMillis()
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
}

fun Source.label(): String = when (this) {
    Source.ON_DEVICE -> "on phone"
    Source.CLOUD -> "cloud"
    Source.LOCAL -> "on phone"
    Source.NONE -> ""
}
