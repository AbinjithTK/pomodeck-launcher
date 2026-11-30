package com.ajstudio.pomodecklauncher.data

import com.ajstudio.pomodecklauncher.domain.Onboarding

/**
 * Is first-run setup still waiting for this phone? One answer for the screen and for the favourites seed, so they never disagree.
 * Cheap checks first: the usage events are only counted when nothing else already says "existing set-up". Call off the main thread.
 */
object ObGate {
    fun pending(store: SqliteUsageStore): Boolean {
        // Started and not finished: it stays pending, even after Usage access brought in events or a seed wrote a layout.
        if (store.meta(Onboarding.DONE) == null && store.meta(Onboarding.STARTED) != null) return true
        val hasLayout = store.layoutGet(LayoutStore.CURRENT) != null
        val hasTasks = runCatching { store.tasks().isNotEmpty() }.getOrDefault(false)
        if (!Onboarding.shouldShow(store::meta, hasEvents = false, hasTasksOrWidgets = hasLayout || hasTasks, replay = false)) return false
        return runCatching { store.events(0, Long.MAX_VALUE).isEmpty() }.getOrDefault(true)
    }
}
