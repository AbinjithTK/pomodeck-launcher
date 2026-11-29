package com.ajstudio.pomodecklauncher.data

import android.content.Context
import com.ajstudio.pomodecklauncher.domain.MemKind
import com.ajstudio.pomodecklauncher.domain.MemoryMigration
import com.ajstudio.pomodecklauncher.domain.MemoryStore
import com.ajstudio.pomodecklauncher.domain.goal
import org.json.JSONArray

/** Pomo's memory on the phone. Nothing here leaves the device except goal text, by rule. */
object Memory {
    fun store(c: Context): MemoryStore = SqliteUsageStore.get(c)

    fun goal(c: Context): String = store(c).goal()
    fun setGoal(c: Context, goal: String) = store(c).setGoal(goal, System.currentTimeMillis())
    fun addNote(c: Context, text: String) { store(c).add(MemKind.NOTE, text, System.currentTimeMillis()) }
    fun noteCount(c: Context): Int = store(c).all().count { it.kind == MemKind.NOTE }
}

/** The old SharedPreferences memory. Copied into the memory store once, then cleared. */
object LegacyMemory {
    private const val DONE = "memories_imported"

    fun importOnce(c: Context, store: SqliteUsageStore) {
        if (store.meta(DONE) != null) return
        val prefs = c.getSharedPreferences("pomo_memory", Context.MODE_PRIVATE)
        val goal = prefs.getString("goal", "").orEmpty()
        val notes = runCatching {
            val arr = JSONArray(prefs.getString("notes", "[]"))
            (0 until arr.length()).map { arr.getJSONObject(it).let { o -> o.optString("t") to o.optLong("at") } }
        }.getOrDefault(emptyList())
        MemoryMigration.import(store, goal, notes, System.currentTimeMillis())
        store.setMeta(DONE, "1")
        prefs.edit().clear().apply()
    }
}
