package com.ajstudio.pomodecklauncher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ajstudio.pomodecklauncher.ai.LiveAi
import com.ajstudio.pomodecklauncher.data.Ghosts
import com.ajstudio.pomodecklauncher.domain.LineKind
import com.ajstudio.pomodecklauncher.domain.PageFacts
import com.ajstudio.pomodecklauncher.domain.PagesData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The sentence under a page's heading, and where it came from ("on phone", "facts"). */
data class Reading(val text: String, val chip: String)

data class UsageUi(
    val loaded: Boolean = false,
    val hasAccess: Boolean = false,
    val pages: PagesData? = null,
    val readings: Map<String, Reading> = emptyMap(),
)

/** Loads the usage pages from this phone's own events and asks for one live reading per page. Nothing here leaves the phone. */
class UsageViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val _ui = MutableStateFlow(UsageUi())
    val ui: StateFlow<UsageUi> = _ui
    private val asked = HashMap<String, Long>()

    fun load() {
        viewModelScope.launch {
            val access = withContext(Dispatchers.IO) { Ghosts.hasAccess(ctx) }
            // One retry: a failed first read must not look like an empty history.
            val pages = if (access) (runCatching { LiveAi.pages(ctx, fresh = true) }.getOrNull() ?: run { kotlinx.coroutines.delay(500); runCatching { LiveAi.pages(ctx, fresh = true) }.getOrNull() }) else null
            _ui.value = _ui.value.copy(loaded = true, hasAccess = access, pages = pages)
        }
    }

    /** Asks for the reading of one page, at most once every 5 minutes per page. The plain fact line shows meanwhile. */
    fun read(key: String, facts: Map<String, String>, pkg: String? = null) {
        val now = System.currentTimeMillis()
        if (now - (asked[key] ?: 0L) < 5 * 60_000L && _ui.value.readings.containsKey(key)) return
        asked[key] = now
        viewModelScope.launch {
            val line = LiveAi.line(ctx, LineKind.PAGE_READING, facts, target = key, asked = true, pkg = pkg) ?: return@launch
            _ui.value = _ui.value.copy(readings = _ui.value.readings + (key to Reading(line.text, line.lane.chip)))
        }
    }

    fun todayFacts(p: PagesData) = PageFacts.today(p)
    fun weekFacts(p: PagesData) = PageFacts.week(p)
    fun patternFacts(p: PagesData) = PageFacts.patterns(p)

    fun openAccess() { ctx.startActivity(Ghosts.accessIntent(ctx)) }
}
