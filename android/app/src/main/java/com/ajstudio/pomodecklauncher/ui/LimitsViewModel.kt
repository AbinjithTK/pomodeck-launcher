package com.ajstudio.pomodecklauncher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ajstudio.pomodecklauncher.agents.AgentRunner
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.data.Ghosts
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.data.UsageIngestor
import com.ajstudio.pomodecklauncher.domain.LimitGate
import com.ajstudio.pomodecklauncher.domain.RoleModel
import com.ajstudio.pomodecklauncher.domain.Sessionizer
import com.ajstudio.pomodecklauncher.domain.TimeWaste
import com.ajstudio.pomodecklauncher.domain.UsageInsight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

data class LimitRow(val pkg: String, val label: String, val minutes: Int, val enabled: Boolean)
data class UseRow(val pkg: String, val label: String, val todayMin: Int, val weekMin: Int, val days: List<Int>, val limit: Int?)
data class LimitsUi(
    val hasAccess: Boolean = false,
    val limits: List<LimitRow> = emptyList(),
    val use: List<UseRow> = emptyList(),
    val notes: List<String> = emptyList(),
    val loaded: Boolean = false,
)

/** Everything the limits list and the usage insight screen show. It reads this phone only. */
class LimitsViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val store = SqliteUsageStore.get(app)
    private val _ui = MutableStateFlow(LimitsUi())
    val ui: StateFlow<LimitsUi> = _ui

    /** [withInsight] also reads the week of events, which the Deck list does not need. */
    fun refresh(withInsight: Boolean = false) {
        viewModelScope.launch {
            _ui.value = withContext(Dispatchers.IO) { runCatching { load(withInsight) }.getOrDefault(_ui.value.copy(loaded = true)) }
        }
    }

    private fun load(withInsight: Boolean): LimitsUi {
        val access = Ghosts.hasAccess(ctx)
        val apps = Apps.load(ctx)
        val labels = apps.associate { it.component.packageName to it.label }
        val limits = store.limits().map { LimitRow(it.pkg, labels[it.pkg] ?: it.pkg, it.minutesPerDay, it.enabled) }
            .sortedBy { it.label.lowercase() }
        if (!withInsight || !access) return LimitsUi(access, limits, loaded = true)
        UsageIngestor.ingest(ctx, store)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val sessions = Sessionizer.build(store.events(now - 9 * 86_400_000L, now), now)
        val byPkg = store.limits().associate { it.pkg to it.minutesPerDay }
        val use = UsageInsight.build(sessions, now, zone).filter { it.pkg in labels && it.pkg != ctx.packageName }.take(20).map {
            UseRow(it.pkg, labels.getValue(it.pkg), LimitGate.minutes(it.todayMs), LimitGate.minutes(it.weekMs), it.dayMs.map(LimitGate::minutes), byPkg[it.pkg])
        }
        val dock = Apps.dock(ctx, apps).map { it.component.packageName }.toSet()
        val roles = RoleModel(AgentRunner.categories(ctx, labels.keys), essentials = dock)
        val notes = TimeWaste.evaluate(sessions, now, zone, { roles.role(it) }, { labels[it] ?: it }).map { it.line }
        return LimitsUi(access, limits, use, notes, loaded = true)
    }

    private fun change(withInsight: Boolean = false, f: () -> Unit) {
        viewModelScope.launch { withContext(Dispatchers.IO) { runCatching(f) }; refresh(withInsight) }
    }

    fun toggle(pkg: String, on: Boolean) = change { store.limits().firstOrNull { it.pkg == pkg }?.let { store.setLimit(pkg, it.minutesPerDay, on) } }
    fun setMinutes(pkg: String, minutes: Int) = change { store.limits().firstOrNull { it.pkg == pkg }?.let { store.setLimit(pkg, minutes.coerceIn(1, 720), it.enabled) } }
    fun remove(pkg: String) = change { store.removeLimit(pkg) }
    /** After the person confirmed in the insight screen: the same result as the chat's Set limit button. */
    fun confirmLimit(pkg: String, minutes: Int) = change(withInsight = true) { store.setLimit(pkg, minutes.coerceIn(1, 720), true) }

    fun openAccess() { ctx.startActivity(Ghosts.accessIntent(ctx)) }
}
