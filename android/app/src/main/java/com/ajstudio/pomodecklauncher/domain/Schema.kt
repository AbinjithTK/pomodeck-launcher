package com.ajstudio.pomodecklauncher.domain

/**
 * The database steps added after version 1, as plain SQL. Each step only creates; nothing
 * existing is dropped or rewritten, so an upgrade keeps all data. Pure, so a test can check it.
 */
object Schema {
    const val VERSION = 6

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

    /** v1.3: chat threads and messages (cards kept as JSON), per-app daily limits, and the ghost spot per haunted app. */
    private val agent = listOf(
        "CREATE TABLE IF NOT EXISTS threads(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, updated_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS messages(id INTEGER PRIMARY KEY AUTOINCREMENT, thread_id INTEGER NOT NULL, role TEXT NOT NULL, " +
            "text TEXT NOT NULL, card_json TEXT, at INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS messages_thread ON messages(thread_id, id)",
        "CREATE TABLE IF NOT EXISTS limits(pkg TEXT PRIMARY KEY, minutes_per_day INTEGER NOT NULL, enabled INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS haunt_spot(pkg TEXT PRIMARY KEY, slot INTEGER NOT NULL)",
    )

    /** Tables that hold what the person said or set in v1.3. "Delete everything" clears each of them. */
    val AGENT_TABLES = listOf("messages", "threads", "limits", "haunt_spot")

    /** Statements that bring a database at [old] up to [new]. Version 1 is created by onCreate itself. */
    fun upgrade(old: Int, new: Int = VERSION): List<String> = buildList {
        if (old < 2 && new >= 2) add(memories)
        if (old < 3 && new >= 3) add(helpers)
        if (old < 4 && new >= 4) addAll(tasks)
        if (old < 5 && new >= 5) add(layout)
        if (old < 6 && new >= 6) addAll(agent)
    }

    /** What a fresh install adds on top of the version 1 tables. */
    fun fresh(): List<String> = upgrade(1)
}
