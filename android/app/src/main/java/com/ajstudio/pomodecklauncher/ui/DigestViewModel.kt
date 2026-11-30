package com.ajstudio.pomodecklauncher.ui

import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ajstudio.pomodecklauncher.ai.HybridAi
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.domain.DigestView
import com.ajstudio.pomodecklauncher.domain.NotifCopy
import com.ajstudio.pomodecklauncher.domain.NotifDigest
import com.ajstudio.pomodecklauncher.domain.NotifPrompt
import com.ajstudio.pomodecklauncher.domain.NotifRules
import com.ajstudio.pomodecklauncher.domain.NotifSeen
import com.ajstudio.pomodecklauncher.domain.NotifSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the digest screens show. */
data class DigestUi(
    /** The person turned the digest on in the Deck. */
    val on: Boolean = false,
    /** Android's Notification access is granted to this app. */
    val access: Boolean = false,
    val selected: Set<String> = emptySet(),
    /** Busiest apps not yet included. */
    val suggest: List<String> = emptyList(),
    val view: DigestView? = null,
    val busy: Boolean = false,
    val labels: Map<String, String> = emptyMap(),
)

/** The notification digest: settings, the saved rows, and the on-phone summary. */
class DigestViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val store = SqliteUsageStore.get(app)
    private val _ui = MutableStateFlow(DigestUi())
    val ui: StateFlow<DigestUi> = _ui

    private var lastSig: String? = null
    private var lastView: DigestView? = null

    private fun label(pkg: String, known: Map<String, String>): String =
        known[pkg] ?: runCatching { val pm = ctx.packageManager; pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
            ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }

    private fun accessGranted(): Boolean = !com.ajstudio.pomodecklauncher.BuildConfig.LITE &&
        NotifRules.listenerEnabled(Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners"), ctx.packageName)

    /** Re-read settings and rows, and write the summary when the rows changed. [apps] gives the real app names. */
    fun refresh(apps: List<AppEntry>) {
        viewModelScope.launch {
            val known = apps.associate { it.component.packageName to it.label }
            val base = withContext(Dispatchers.IO) {
                val on = store.meta(NotifRules.KEY_ON) == "1"
                val selected = NotifRules.decodeApps(store.meta(NotifRules.KEY_APPS))
                val suggest = NotifSeen.suggest(store.meta(NotifRules.KEY_SEEN), selected)
                val names = (selected + suggest).associateWith { label(it, known) }
                DigestUi(on = on, access = accessGranted(), selected = selected, suggest = suggest, labels = names, view = _ui.value.view)
            }
            _ui.value = base
            if (!base.on || !base.access || base.selected.isEmpty()) { _ui.value = base.copy(view = null); lastSig = null; return@launch }
            val now = System.currentTimeMillis()
            val groups = withContext(Dispatchers.IO) { NotifDigest.groups(store.recent(now), base.selected, now) }
            val sig = groups.joinToString("|") { "${it.pkg}:${it.count}:${it.latest.id}" }
            if (sig == lastSig && lastView != null) { _ui.value = base.copy(view = lastView); return@launch }
            // The plain list shows at once; the sentence follows when the phone has written it.
            val plain = DigestView(groups, null, plainOnly = false)
            _ui.value = base.copy(view = plain, busy = groups.isNotEmpty())
            if (groups.isEmpty()) { lastSig = sig; lastView = plain; _ui.value = base.copy(view = plain, busy = false); return@launch }
            val labelOf = { pkg: String -> label(pkg, known) }
            var model = false
            val text = NotifSummary.make(groups, labelOf) { p, n -> HybridAi.lineDevice(p, n).also { model = it != null } }
            val view = DigestView(groups, text, plainOnly = !model)
            lastSig = sig; lastView = view
            _ui.value = _ui.value.copy(view = view, busy = false)
        }
    }

    /** What Pomo says when asked: the summary if there is one, and the counts. */
    suspend fun bubbleText(apps: List<AppEntry>): String {
        refreshNow(apps)
        val v = _ui.value
        val known = apps.associate { it.component.packageName to it.label }
        if (!v.on || !v.access) return NotifCopy.TURN_ON_HINT
        if (v.selected.isEmpty()) return NotifCopy.CHOOSE_HINT
        val view = v.view ?: return NotifCopy.NOTHING
        return NotifDigest.bubbleText(view.groups, { label(it, known) }, view.summary)
    }

    private suspend fun refreshNow(apps: List<AppEntry>) {
        refresh(apps)
        var n = 0
        while (_ui.value.busy && n++ < 120) kotlinx.coroutines.delay(250)
        kotlinx.coroutines.delay(50)
    }

    /** Turning on only records the choice. The person still has to grant Android's Notification access. */
    fun setOn(on: Boolean, apps: List<AppEntry>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.setMeta(NotifRules.KEY_ON, if (on) "1" else "0") }
            if (!on) { lastSig = null; lastView = null }
            refresh(apps)
        }
    }

    fun setApps(selected: Set<String>, apps: List<AppEntry>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.setMeta(NotifRules.KEY_APPS, NotifRules.encodeApps(selected)) }
            lastSig = null
            refresh(apps)
        }
    }

    /** Deletes every saved notification and the app counts. The choice of apps stays. */
    fun deleteSaved(apps: List<AppEntry>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { store.clear(); store.clearMeta(NotifRules.KEY_SEEN) }
            lastSig = null; lastView = null
            refresh(apps)
        }
    }

    fun openAccessSettings() {
        ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Saved rows right now, for the Deck. */
    suspend fun savedCount(): Int = withContext(Dispatchers.IO) { store.recent(System.currentTimeMillis()).size }

    companion object { val maxTokens = NotifPrompt.OUT_TOKENS }
}
