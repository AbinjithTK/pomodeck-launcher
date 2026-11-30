package com.ajstudio.pomodecklauncher.data

import android.content.Context
import com.ajstudio.pomodecklauncher.domain.HauntMove
import com.ajstudio.pomodecklauncher.home.Reorder
import com.ajstudio.pomodecklauncher.domain.LookPrefs

/**
 * Haunted apps wander a little on their own. Rules only, no model, nothing leaves the phone. Called from the
 * background check-in worker (battery not low). Only apps the person haunted move, at most
 * [HauntMove.MAX_ROAMS_PER_DAY] times a day, and the person's Undo is never touched.
 * It needs the page size the home screen last reported; without it nothing moves.
 */
object HauntRoam {
    const val KEY_CAPS = "home.caps"
    private const val KEY_ROAMS = "haunt.roams"

    /** Returns how many apps moved. Call off the main thread. */
    fun run(c: Context, now: Long = System.currentTimeMillis(), rnd: kotlin.random.Random = kotlin.random.Random.Default): Int {
        val store = SqliteUsageStore.get(c)
        val haunted = store.haunted()
        if (haunted.isEmpty()) return 0
        val roams = HauntMove.decode(store.meta(KEY_ROAMS))
        if (!HauntMove.roamDue(roams, now)) return 0
        val caps = store.meta(KEY_CAPS)?.split(",")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 && it[1] > 0 }
            ?.let { Reorder.Caps(it[0], it[1]) } ?: return 0
        val cols = LookPrefs.from(store::meta).columns
        val layouts = LayoutStore<AppEntry>(store, key = { it.component.flattenToString() })
        val every = Apps.load(c)
        val res = layouts.resolve(every, Apps.dock(c, every))
        var grid = res.grid
        var moved = 0
        for (pkg in haunted.sorted()) {
            val app = grid.firstOrNull { it.component.packageName == pkg } ?: continue
            HauntMove.flee(grid, app, caps, cols, rnd)?.let { grid = it.grid; moved++ }
        }
        if (moved == 0) return 0
        layouts.replace(Resolved(grid, res.dock, res.essentials, res.favs))
        store.setMeta(KEY_ROAMS, HauntMove.encode(roams, now))
        return moved
    }
}
