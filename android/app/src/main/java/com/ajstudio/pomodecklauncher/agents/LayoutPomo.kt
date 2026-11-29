package com.ajstudio.pomodecklauncher.agents

import android.content.Context
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.Ghosts
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.domain.RoleModel
import com.ajstudio.pomodecklauncher.domain.Sessionizer
import com.ajstudio.pomodecklauncher.home.LayoutSuggest
import com.ajstudio.pomodecklauncher.home.Reorder
import java.time.LocalDate

/**
 * Wires [LayoutSuggest] to the phone. Reads the last week of usage.db, only with Usage access on,
 * and at most once a day. Nothing here is sent anywhere and nothing is changed: it only returns a preview.
 * Call off the main thread.
 */
object LayoutPomo {
    private const val LAST_DAY = "layout_suggest_day"
    private const val WEEK = 7L * 24 * 60 * 60 * 1000

    fun suggestion(c: Context, grid: List<AppEntry>, dock: List<AppEntry>, caps: Reorder.Caps, now: Long = System.currentTimeMillis()): LayoutSuggest.Suggestion<AppEntry>? {
        if (!Ghosts.hasAccess(c)) return null
        val store = SqliteUsageStore.get(c)
        val today = LocalDate.now().toEpochDay()
        if (!LayoutSuggest.dueToday(store.meta(LAST_DAY)?.toLongOrNull(), today)) return null
        val usage = HashMap<String, Long>()
        Sessionizer.build(store.events(now - WEEK, now), now).forEach { usage.merge(it.pkg, it.durationMs, Long::plus) }
        val pkgs = grid.map { it.component.packageName }.toSet()
        val roles = RoleModel(AgentRunner.categories(c, pkgs), essentials = dock.map { it.component.packageName }.toSet())
        return LayoutSuggest.propose(
            grid, caps, key = { it.component.flattenToString() }, pkg = { it.component.packageName }, label = { it.label },
            usageMs = usage, role = roles::role,
        )
    }

    /** Called when a suggestion is shown, so the next one waits until tomorrow. */
    fun markShown(c: Context) = SqliteUsageStore.get(c).setMeta(LAST_DAY, LocalDate.now().toEpochDay().toString())
}
