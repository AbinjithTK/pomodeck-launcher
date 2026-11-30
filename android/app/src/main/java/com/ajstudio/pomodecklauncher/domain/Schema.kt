package com.ajstudio.pomodecklauncher.domain

/**
 * The database steps added after version 1, as plain SQL. Each step only creates or adds a column with a default; nothing
 * existing is dropped or rewritten, so an upgrade keeps all data. Pure, so a test can check it.
 */
object Schema {
    const val VERSION = 10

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

    /** v1.5: Widget Studio. Widgets, their values, entries, older specs for Undo and a short run log. */
    private val widgets = listOf(
        "CREATE TABLE IF NOT EXISTS widget(id TEXT PRIMARY KEY, name TEXT NOT NULL, spec TEXT NOT NULL, rev INTEGER NOT NULL, state TEXT NOT NULL, " +
            "step TEXT NOT NULL DEFAULT '', ask TEXT NOT NULL DEFAULT '', err TEXT NOT NULL DEFAULT '', source TEXT NOT NULL, " +
            "page INTEGER NOT NULL, gx INTEGER NOT NULL, gy INTEGER NOT NULL, gw INTEGER NOT NULL, gh INTEGER NOT NULL, " +
            "frame TEXT NOT NULL DEFAULT 'card', cloud_edits INTEGER NOT NULL DEFAULT 0, deleted_at INTEGER NOT NULL DEFAULT 0, " +
            "created INTEGER NOT NULL, updated INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS widget_var(widget_id TEXT NOT NULL, k TEXT NOT NULL, v TEXT NOT NULL, PRIMARY KEY(widget_id, k))",
        "CREATE TABLE IF NOT EXISTS widget_row(id INTEGER PRIMARY KEY AUTOINCREMENT, widget_id TEXT NOT NULL, tbl TEXT NOT NULL, data TEXT NOT NULL, at INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS widget_row_t ON widget_row(widget_id, tbl, at)",
        "CREATE TABLE IF NOT EXISTS widget_old(widget_id TEXT NOT NULL, rev INTEGER NOT NULL, spec TEXT NOT NULL, at INTEGER NOT NULL, PRIMARY KEY(widget_id, rev))",
        "CREATE TABLE IF NOT EXISTS widget_run(widget_id TEXT NOT NULL, at INTEGER NOT NULL, action TEXT NOT NULL, ok INTEGER NOT NULL, code TEXT NOT NULL DEFAULT '')",
    )

    /**
     * v1.5 W3: connections to web services. The key is never in this table: `secret_enc` holds text sealed by a key that lives in the
     * phone's secure store, and is empty when the connection has no key.
     */
    private val connectors = listOf(
        "CREATE TABLE IF NOT EXISTS connector(id TEXT PRIMARY KEY, kind TEXT NOT NULL, label TEXT NOT NULL, base_url TEXT NOT NULL, host TEXT NOT NULL, " +
            "auth TEXT NOT NULL, auth_name TEXT NOT NULL DEFAULT '', secret_enc TEXT NOT NULL DEFAULT '', tools TEXT NOT NULL DEFAULT '', created INTEGER NOT NULL)",
    )

    /** Tables that hold what the person made in v1.5. "Delete everything" clears each of them. */
    val WIDGET_TABLES = listOf("widget_run", "widget_old", "widget_row", "widget_var", "widget", "connector")

    /**
     * v1.6 C0a: where a chat widget was made, one plain line and the maker per older version, and an index for the storage sum.
     * ALTER ADD COLUMN is not repeatable, but onUpgrade runs in one transaction and the old < 9 gate runs it once.
     * Docs columns on connector are left out until the docs reader ships (plan review 7, K1).
     */
    private val widgetChat = listOf(
        "ALTER TABLE widget ADD COLUMN thread INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE widget_old ADD COLUMN note TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE widget_old ADD COLUMN src TEXT NOT NULL DEFAULT ''",
        "CREATE INDEX IF NOT EXISTS widget_row_w ON widget_row(widget_id)",
    )

    /** v1.7: the opt-in notification digest. Title, text, app and time only. Capped and expired by the store (see NotifRules). */
    private val notifs = listOf(
        "CREATE TABLE IF NOT EXISTS notif(id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT NOT NULL, title TEXT NOT NULL, text TEXT NOT NULL, at INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS notif_at ON notif(at)",
    )

    /** Statements that bring a database at [old] up to [new]. Version 1 is created by onCreate itself. */
    fun upgrade(old: Int, new: Int = VERSION): List<String> = buildList {
        if (old < 2 && new >= 2) add(memories)
        if (old < 3 && new >= 3) add(helpers)
        if (old < 4 && new >= 4) addAll(tasks)
        if (old < 5 && new >= 5) add(layout)
        if (old < 6 && new >= 6) addAll(agent)
        if (old < 7 && new >= 7) addAll(widgets)
        if (old < 8 && new >= 8) addAll(connectors)
        if (old < 9 && new >= 9) addAll(widgetChat)
        if (old < 10 && new >= 10) addAll(notifs)
    }

    /** What a fresh install adds on top of the version 1 tables. */
    fun fresh(): List<String> = upgrade(1)
}
