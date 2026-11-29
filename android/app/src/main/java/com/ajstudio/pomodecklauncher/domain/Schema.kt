package com.ajstudio.pomodecklauncher.domain

/**
 * The database steps added after version 1, as plain SQL. Each step only creates; nothing
 * existing is dropped or rewritten, so an upgrade keeps all data. Pure, so a test can check it.
 */
object Schema {
    const val VERSION = 5

    /** The home arrangement: a few key and text rows (see data/LayoutStore.kt). */
    private val layout = "CREATE TABLE IF NOT EXISTS layout(k TEXT PRIMARY KEY, v TEXT NOT NULL)"

    private val memories = "CREATE TABLE IF NOT EXISTS memories(id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, text TEXT NOT NULL, " +
        "source TEXT NOT NULL, sensitivity TEXT NOT NULL, weight REAL NOT NULL, created INTEGER NOT NULL, updated INTEGER NOT NULL)"

    private val helpers = "CREATE TABLE IF NOT EXISTS helpers(id INTEGER PRIMARY KEY AUTOINCREMENT, hour INTEGER NOT NULL, minute INTEGER NOT NULL, " +
        "days INTEGER NOT NULL, action TEXT NOT NULL, text TEXT NOT NULL, pkg TEXT, enabled INTEGER NOT NULL, last_fired INTEGER NOT NULL, created INTEGER NOT NULL)"

    private val tasks = listOf(
        "CREATE TABLE IF NOT EXISTS tasks(id INTEGER PRIMARY KEY AUTOINCREMENT, goal TEXT NOT NULL, state TEXT NOT NULL, created INTEGER NOT NULL, updated INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS task_steps(id INTEGER PRIMARY KEY AUTOINCREMENT, task_id INTEGER NOT NULL, idx INTEGER NOT NULL, kind TEXT NOT NULL, " +
            "text TEXT NOT NULL, arg TEXT NOT NULL, state TEXT NOT NULL, due_at INTEGER NOT NULL, result TEXT)",
        "CREATE INDEX IF NOT EXISTS task_steps_task ON task_steps(task_id, idx)",
    )

    /** Statements that bring a database at [old] up to [new]. Version 1 is created by onCreate itself. */
    fun upgrade(old: Int, new: Int = VERSION): List<String> = buildList {
        if (old < 2 && new >= 2) add(memories)
        if (old < 3 && new >= 3) add(helpers)
        if (old < 4 && new >= 4) addAll(tasks)
        if (old < 5 && new >= 5) add(layout)
    }

    /** What a fresh install adds on top of the version 1 tables. */
    fun fresh(): List<String> = upgrade(1)
}
