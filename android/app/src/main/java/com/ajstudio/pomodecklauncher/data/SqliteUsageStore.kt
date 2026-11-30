package com.ajstudio.pomodecklauncher.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ajstudio.pomodecklauncher.chat.AppLimit
import com.ajstudio.pomodecklauncher.chat.ChatMessage
import com.ajstudio.pomodecklauncher.chat.ChatStore
import com.ajstudio.pomodecklauncher.chat.ChatThread
import com.ajstudio.pomodecklauncher.chat.LimitStore
import com.ajstudio.pomodecklauncher.domain.Days
import com.ajstudio.pomodecklauncher.domain.NewStep
import com.ajstudio.pomodecklauncher.domain.Schema
import com.ajstudio.pomodecklauncher.domain.StepKind
import com.ajstudio.pomodecklauncher.domain.StepState
import com.ajstudio.pomodecklauncher.domain.TaskItem
import com.ajstudio.pomodecklauncher.domain.TaskState
import com.ajstudio.pomodecklauncher.domain.TaskStep
import com.ajstudio.pomodecklauncher.domain.TaskStore
import com.ajstudio.pomodecklauncher.domain.Dodge
import com.ajstudio.pomodecklauncher.domain.Helper
import com.ajstudio.pomodecklauncher.domain.HelperAction
import com.ajstudio.pomodecklauncher.domain.HelperStore
import com.ajstudio.pomodecklauncher.domain.EventType
import com.ajstudio.pomodecklauncher.domain.Insight
import com.ajstudio.pomodecklauncher.domain.InsightKind
import com.ajstudio.pomodecklauncher.domain.MemKind
import com.ajstudio.pomodecklauncher.domain.MemSource
import com.ajstudio.pomodecklauncher.domain.MemoryItem
import com.ajstudio.pomodecklauncher.domain.MemoryStore
import com.ajstudio.pomodecklauncher.domain.Sensitivity
import com.ajstudio.pomodecklauncher.domain.forgets
import com.ajstudio.pomodecklauncher.domain.sensitivityOf
import com.ajstudio.pomodecklauncher.domain.SuggestedAction
import com.ajstudio.pomodecklauncher.domain.UsageEvent
import com.ajstudio.pomodecklauncher.domain.UsageStore
import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.WRow
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetRec
import com.ajstudio.pomodecklauncher.widget.WidgetLimits
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import com.ajstudio.pomodecklauncher.widget.WidgetVersion
import com.ajstudio.pomodecklauncher.widget.WidgetStore
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorStore
import org.json.JSONObject

/**
 * The on-phone database. Android only keeps detailed usage events for about a week, so we
 * copy them here (30 days kept) for the agents. The file lives in the app's private storage
 * and is excluded from cloud backup.
 */
class SqliteUsageStore private constructor(context: Context) :
    SQLiteOpenHelper(context, "usage.db", null, Schema.VERSION), UsageStore, MemoryStore, HelperStore, TaskStore, LayoutStorage, ChatStore, LimitStore, WidgetStore, ConnectorStore, com.ajstudio.pomodecklauncher.domain.NotifStore {

    companion object {
        @Volatile private var instance: SqliteUsageStore? = null
        fun get(c: Context) = instance ?: synchronized(this) {
            instance ?: SqliteUsageStore(c.applicationContext).also {
                instance = it
                LegacyMemory.importOnce(c.applicationContext, it)
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE events(pkg TEXT NOT NULL, type INTEGER NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY(pkg, type, ts))")
        db.execSQL("CREATE INDEX events_ts ON events(ts)")
        db.execSQL("CREATE TABLE dodges(pkg TEXT NOT NULL, ts INTEGER NOT NULL, opened INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE haunted(pkg TEXT PRIMARY KEY)")
        db.execSQL("CREATE TABLE insights(k TEXT NOT NULL, kind TEXT NOT NULL, pkg TEXT, score REAL, text TEXT, action TEXT, at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT)")
        Schema.fresh().forEach { db.execSQL(it) }
    }

    /** Each step only creates what is new; nothing existing is touched. The statements live in [Schema], which has a test. */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        Schema.upgrade(oldVersion, newVersion).forEach { db.execSQL(it) }
    }
    /** A person who goes back to an older build keeps the file as it is; the newer tables simply stay unused. */
    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}


    // --- NotifStore: the opt-in notification digest (title, text, app, time; 500 rows; 48 hours) ---
    override fun add(item: com.ajstudio.pomodecklauncher.domain.NotifItem, now: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insert("notif", null, ContentValues().apply { put("pkg", item.pkg); put("title", item.title); put("text", item.text); put("at", item.at) })
            db.execSQL(com.ajstudio.pomodecklauncher.domain.NotifSql.DELETE_OLD, arrayOf<Any>(now - com.ajstudio.pomodecklauncher.domain.NotifRules.MAX_AGE_MS))
            db.execSQL(com.ajstudio.pomodecklauncher.domain.NotifSql.DELETE_OVER_CAP)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun recent(now: Long): List<com.ajstudio.pomodecklauncher.domain.NotifItem> =
        readableDatabase.rawQuery(com.ajstudio.pomodecklauncher.domain.NotifSql.SELECT_RECENT,
            arrayOf((now - com.ajstudio.pomodecklauncher.domain.NotifRules.MAX_AGE_MS).toString())).use { c ->
            buildList { while (c.moveToNext()) add(com.ajstudio.pomodecklauncher.domain.NotifItem(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4))) }
        }

    override fun clear() { writableDatabase.delete("notif", null, null) }
    // --- ChatStore ---
    override fun threads(): List<ChatThread> =
        readableDatabase.rawQuery("SELECT id, title, updated_at FROM threads ORDER BY updated_at DESC, id DESC", null).use { c ->
            buildList { while (c.moveToNext()) add(ChatThread(c.getLong(0), c.getString(1), c.getLong(2))) }
        }

    override fun createThread(title: String, now: Long): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val id = db.insert("threads", null, ContentValues().apply { put("title", title); put("updated_at", now) })
            val old = db.rawQuery("SELECT id FROM threads ORDER BY updated_at DESC, id DESC LIMIT -1 OFFSET ?", arrayOf(ChatStore.MAX_THREADS.toString())).use { c ->
                buildList { while (c.moveToNext()) add(c.getLong(0)) }
            }
            for (o in old) { db.delete("messages", "thread_id = ?", arrayOf(o.toString())); db.delete("threads", "id = ?", arrayOf(o.toString())) }
            db.setTransactionSuccessful()
            return id
        } finally { db.endTransaction() }
    }

    override fun renameThread(id: Long, title: String) {
        writableDatabase.update("threads", ContentValues().apply { put("title", title) }, "id = ?", arrayOf(id.toString()))
    }

    override fun deleteThread(id: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("messages", "thread_id = ?", arrayOf(id.toString())); db.delete("threads", "id = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun deleteAllThreads() {
        val db = writableDatabase
        db.delete("messages", null, null); db.delete("threads", null, null)
    }

    override fun messages(threadId: Long): List<ChatMessage> =
        readableDatabase.rawQuery("SELECT id, thread_id, role, text, card_json, at FROM messages WHERE thread_id = ? ORDER BY id", arrayOf(threadId.toString())).use { c ->
            buildList { while (c.moveToNext()) add(ChatMessage(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4), c.getLong(5))) }
        }

    override fun addMessage(threadId: Long, role: String, text: String, cardJson: String?, now: Long): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val id = db.insert("messages", null, ContentValues().apply {
                put("thread_id", threadId); put("role", role); put("text", text); put("card_json", cardJson); put("at", now)
            })
            db.update("threads", ContentValues().apply { put("updated_at", now) }, "id = ?", arrayOf(threadId.toString()))
            db.execSQL("DELETE FROM messages WHERE thread_id = ? AND id NOT IN (SELECT id FROM messages WHERE thread_id = ? ORDER BY id DESC LIMIT ?)",
                arrayOf<Any>(threadId, threadId, ChatStore.MAX_MESSAGES))
            db.setTransactionSuccessful()
            return id
        } finally { db.endTransaction() }
    }

    override fun updateMessage(id: Long, text: String, cardJson: String?) {
        writableDatabase.update("messages", ContentValues().apply { put("text", text); put("card_json", cardJson) }, "id = ?", arrayOf(id.toString()))
    }

    // --- LimitStore ---
    override fun limits(): List<AppLimit> =
        readableDatabase.rawQuery("SELECT pkg, minutes_per_day, enabled FROM limits ORDER BY pkg", null).use { c ->
            buildList { while (c.moveToNext()) add(AppLimit(c.getString(0), c.getInt(1), c.getInt(2) == 1)) }
        }

    override fun setLimit(pkg: String, minutes: Int, enabled: Boolean) {
        writableDatabase.insertWithOnConflict("limits", null, ContentValues().apply {
            put("pkg", pkg); put("minutes_per_day", minutes); put("enabled", if (enabled) 1 else 0)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun removeLimit(pkg: String) { writableDatabase.delete("limits", "pkg = ?", arrayOf(pkg)) }

    // --- LayoutStorage (home arrangement) ---
    override fun layoutGet(k: String): String? =
        readableDatabase.rawQuery("SELECT v FROM layout WHERE k = ?", arrayOf(k)).use { if (it.moveToFirst()) it.getString(0) else null }
    override fun layoutPut(k: String, v: String) { writableDatabase.execSQL("INSERT OR REPLACE INTO layout(k, v) VALUES(?, ?)", arrayOf(k, v)) }
    override fun layoutRemove(k: String) { writableDatabase.execSQL("DELETE FROM layout WHERE k = ?", arrayOf(k)) }

    // --- MemoryStore ---
    override fun all(): List<MemoryItem> =
        readableDatabase.rawQuery("SELECT id, kind, text, source, sensitivity, weight, created, updated FROM memories ORDER BY updated DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val kind = runCatching { MemKind.valueOf(c.getString(1)) }.getOrNull() ?: continue
                    add(MemoryItem(
                        c.getLong(0), kind, c.getString(2),
                        runCatching { MemSource.valueOf(c.getString(3)) }.getOrDefault(MemSource.TOLD),
                        runCatching { Sensitivity.valueOf(c.getString(4)) }.getOrDefault(Sensitivity.DEVICE_ONLY),
                        c.getDouble(5), c.getLong(6), c.getLong(7),
                    ))
                }
            }
        }

    override fun add(kind: MemKind, text: String, now: Long): Long =
        writableDatabase.insert("memories", null, ContentValues().apply {
            put("kind", kind.name); put("text", text); put("source", MemSource.TOLD.name)
            put("sensitivity", sensitivityOf(kind).name); put("weight", 1.0); put("created", now); put("updated", now)
        })

    override fun setGoal(text: String, now: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("memories", "kind = ?", arrayOf(MemKind.GOAL.name))
            if (text.isNotBlank()) add(MemKind.GOAL, text.trim(), now)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun forget(query: String): Int {
        val ids = all().filter { forgets(it, query) }.map { it.id }
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) db.delete("memories", "id = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return ids.size
    }

    override fun bump(text: String, delta: Double, now: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cur = db.rawQuery("SELECT id, weight FROM memories WHERE kind = ? AND text = ?", arrayOf(MemKind.WORKS.name, text)).use { c ->
                if (c.moveToFirst()) c.getLong(0) to c.getDouble(1) else null
            }
            if (cur == null) {
                db.insert("memories", null, ContentValues().apply {
                    put("kind", MemKind.WORKS.name); put("text", text); put("source", MemSource.LEARNED.name)
                    put("sensitivity", Sensitivity.DEVICE_ONLY.name)
                    put("weight", delta.coerceIn(-MemoryStore.LIMIT, MemoryStore.LIMIT)); put("created", now); put("updated", now)
                })
            } else {
                db.update("memories", ContentValues().apply {
                    put("weight", (cur.second + delta).coerceIn(-MemoryStore.LIMIT, MemoryStore.LIMIT)); put("updated", now)
                }, "id = ?", arrayOf(cur.first.toString()))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun update(id: Long, text: String, now: Long) {
        if (text.isBlank()) return
        writableDatabase.update("memories", ContentValues().apply { put("text", text.trim()); put("updated", now) },
            "id = ? AND source = ?", arrayOf(id.toString(), MemSource.TOLD.name))
    }

    override fun remove(id: Long) { writableDatabase.delete("memories", "id = ?", arrayOf(id.toString())) }

    override fun clearAll() { writableDatabase.delete("memories", null, null) }

    // --- HelperStore ---
    override fun helpers(): List<Helper> =
        readableDatabase.rawQuery("SELECT id, hour, minute, days, action, text, pkg, enabled, last_fired, created FROM helpers ORDER BY hour, minute, id", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val action = runCatching { HelperAction.valueOf(c.getString(4)) }.getOrNull() ?: continue
                    add(Helper(c.getLong(0), c.getInt(1), c.getInt(2), Days.fromMask(c.getInt(3)), action, c.getString(5),
                        c.getString(6), c.getInt(7) == 1, c.getLong(8), c.getLong(9)))
                }
            }
        }

    override fun save(h: Helper): Long {
        val v = ContentValues().apply {
            put("hour", h.hour); put("minute", h.minute); put("days", Days.toMask(h.days)); put("action", h.action.name)
            put("text", h.text); put("pkg", h.pkg); put("enabled", if (h.enabled) 1 else 0)
            put("last_fired", h.lastFired); put("created", h.created)
        }
        if (h.id > 0) { writableDatabase.update("helpers", v, "id = ?", arrayOf(h.id.toString())); return h.id }
        return writableDatabase.insert("helpers", null, v)
    }

    override fun delete(id: Long) { writableDatabase.delete("helpers", "id = ?", arrayOf(id.toString())) }

    override fun setEnabled(id: Long, on: Boolean) {
        writableDatabase.update("helpers", ContentValues().apply { put("enabled", if (on) 1 else 0) }, "id = ?", arrayOf(id.toString()))
    }

    override fun markFired(id: Long, at: Long) {
        writableDatabase.update("helpers", ContentValues().apply { put("last_fired", at) }, "id = ?", arrayOf(id.toString()))
    }

    override fun clearHelpers() { writableDatabase.delete("helpers", null, null) }

    // --- TaskStore ---
    override fun tasks(): List<TaskItem> =
        readableDatabase.rawQuery("SELECT id, goal, state, created, updated FROM tasks ORDER BY id DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val st = runCatching { TaskState.valueOf(c.getString(2)) }.getOrNull() ?: continue
                    add(TaskItem(c.getLong(0), c.getString(1), st, c.getLong(3), c.getLong(4)))
                }
            }
        }

    override fun steps(taskId: Long): List<TaskStep> =
        readableDatabase.rawQuery("SELECT id, task_id, idx, kind, text, arg, state, due_at, result FROM task_steps WHERE task_id = ? ORDER BY idx",
            arrayOf(taskId.toString())).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val kind = runCatching { StepKind.valueOf(c.getString(3)) }.getOrNull() ?: continue
                    val st = runCatching { StepState.valueOf(c.getString(6)) }.getOrNull() ?: continue
                    add(TaskStep(c.getLong(0), c.getLong(1), c.getInt(2), kind, c.getString(4), c.getString(5), st, c.getLong(7), c.getString(8)))
                }
            }
        }

    override fun create(goal: String, steps: List<NewStep>, now: Long): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val id = db.insert("tasks", null, ContentValues().apply {
                put("goal", goal); put("state", TaskState.ACTIVE.name); put("created", now); put("updated", now)
            })
            steps.forEachIndexed { i, s ->
                db.insert("task_steps", null, ContentValues().apply {
                    put("task_id", id); put("idx", i); put("kind", s.kind.name); put("text", s.text); put("arg", s.arg)
                    put("state", StepState.PENDING.name); put("due_at", 0L)
                })
            }
            db.setTransactionSuccessful()
            return id
        } finally { db.endTransaction() }
    }

    override fun updateStep(id: Long, state: StepState, result: String?, dueAt: Long) {
        writableDatabase.update("task_steps", ContentValues().apply {
            put("state", state.name); put("due_at", dueAt); if (result != null) put("result", result)
        }, "id = ?", arrayOf(id.toString()))
    }

    override fun setTaskState(id: Long, state: TaskState, now: Long) {
        writableDatabase.update("tasks", ContentValues().apply { put("state", state.name); put("updated", now) }, "id = ?", arrayOf(id.toString()))
    }

    override fun clearTasks() {
        val db = writableDatabase
        db.delete("task_steps", null, null); db.delete("tasks", null, null)
    }

    // --- WidgetStore ---
    override fun widgets(includeDeleted: Boolean): List<WidgetRec> =
        readableDatabase.rawQuery("SELECT id, name, spec, rev, state, step, ask, err, source, page, gx, gy, gw, gh, frame, deleted_at, created, updated, thread FROM widget" +
            (if (includeDeleted) "" else " WHERE deleted_at = 0") + " ORDER BY page, gy, gx, created", null).use { c ->
            buildList {
                while (c.moveToNext()) add(WidgetRec(c.getString(0), c.getString(1), c.getString(2), c.getInt(3), c.getString(4), c.getString(8), c.getInt(9),
                    Cells(c.getInt(10), c.getInt(11), c.getInt(12), c.getInt(13)), c.getString(14), c.getString(6), c.getString(5), c.getString(7), c.getLong(15), c.getLong(16), c.getLong(17), c.getLong(18)))
            }
        }

    override fun saveWidget(w: WidgetRec) {
        writableDatabase.insertWithOnConflict("widget", null, ContentValues().apply {
            put("id", w.id); put("name", w.name); put("spec", w.spec); put("rev", w.rev); put("state", w.state); put("step", w.step); put("ask", w.ask)
            put("err", w.err); put("source", w.source); put("page", w.page); put("gx", w.cells.x); put("gy", w.cells.y); put("gw", w.cells.w); put("gh", w.cells.h)
            put("frame", w.frame); put("deleted_at", w.deletedAt); put("created", w.created); put("updated", w.updated); put("thread", w.thread)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun placeWidget(id: String, page: Int, cells: Cells, now: Long) {
        writableDatabase.update("widget", ContentValues().apply {
            put("state", WidgetRec.PLACED); put("page", page); put("gx", cells.x); put("gy", cells.y); put("gw", cells.w); put("gh", cells.h); put("updated", now)
        }, "id = ?", arrayOf(id))
    }

    override fun setFrame(id: String, frame: String, now: Long) {
        writableDatabase.update("widget", ContentValues().apply { put("frame", frame); put("updated", now) }, "id = ?", arrayOf(id))
    }

    override fun softDelete(id: String, at: Long) {
        writableDatabase.update("widget", ContentValues().apply { put("deleted_at", at) }, "id = ?", arrayOf(id))
    }

    override fun restore(id: String) {
        writableDatabase.update("widget", ContentValues().apply { put("deleted_at", 0) }, "id = ?", arrayOf(id))
    }

    override fun purgeDeleted(before: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val ids = db.rawQuery("SELECT id FROM widget WHERE deleted_at > 0 AND deleted_at < ?", arrayOf(before.toString())).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(0)) }
            }
            for (id in ids) {
                for (t in listOf("widget_run", "widget_old", "widget_row", "widget_var")) db.delete(t, "widget_id = ?", arrayOf(id))
                db.delete("widget", "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun loadState(spec: WidgetSpec, id: String): WState {
        val vars = HashMap<String, String>()
        readableDatabase.rawQuery("SELECT k, v FROM widget_var WHERE widget_id = ?", arrayOf(id)).use { c -> while (c.moveToNext()) vars[c.getString(0)] = c.getString(1) }
        val tables = HashMap<String, MutableList<WRow>>()
        readableDatabase.rawQuery("SELECT id, tbl, data, at FROM widget_row WHERE widget_id = ? ORDER BY at, id", arrayOf(id)).use { c ->
            while (c.moveToNext()) {
                val o = runCatching { JSONObject(c.getString(2)) }.getOrNull() ?: continue // a damaged row is skipped, never crashes the page
                val data = o.keys().asSequence().associateWith { o.optString(it) }
                tables.getOrPut(c.getString(1)) { ArrayList() } += WRow(c.getLong(0), data, c.getLong(3))
            }
        }
        return WState(spec.vars.associate { it.id to (vars[it.id] ?: it.init) }, spec.tables.associate { it.id to (tables[it.id] ?: emptyList()) })
    }

    override fun saveState(id: String, state: WState) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Only what the state holds is replaced. Entries of a table the current spec no longer has stay (a change that hid them can be undone).
            for (k in state.vars.keys) db.delete("widget_var", "widget_id = ? AND k = ?", arrayOf(id, k))
            for (t in state.tables.keys) db.delete("widget_row", "widget_id = ? AND tbl = ?", arrayOf(id, t))
            for ((k, v) in state.vars) db.insert("widget_var", null, ContentValues().apply { put("widget_id", id); put("k", k); put("v", v) })
            for ((t, rows) in state.tables) for (r in rows.sortedBy { it.id }) db.insert("widget_row", null, ContentValues().apply {
                put("widget_id", id); put("tbl", t); put("data", JSONObject(r.data as Map<*, *>).toString()); put("at", r.at)
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun logRun(id: String, at: Long, action: String, ok: Boolean, code: String) {
        val db = writableDatabase
        db.insert("widget_run", null, ContentValues().apply { put("widget_id", id); put("at", at); put("action", action); put("ok", if (ok) 1 else 0); put("code", code) })
        db.execSQL("DELETE FROM widget_run WHERE widget_id = ? AND rowid NOT IN (SELECT rowid FROM widget_run WHERE widget_id = ? ORDER BY at DESC LIMIT 20)", arrayOf<Any>(id, id))
    }

    override fun versions(id: String): List<WidgetVersion> =
        readableDatabase.rawQuery("SELECT rev, note, src, at FROM widget_old WHERE widget_id = ? ORDER BY rev", arrayOf(id)).use { c ->
            buildList { while (c.moveToNext()) add(WidgetVersion(c.getInt(0), c.getString(1), c.getString(2), c.getLong(3))) }
        }

    override fun oldSpec(id: String, rev: Int): String? =
        readableDatabase.rawQuery("SELECT spec FROM widget_old WHERE widget_id = ? AND rev = ?", arrayOf(id, rev.toString())).use { c -> if (c.moveToFirst()) c.getString(0) else null }

    override fun applyChange(id: String, expectRev: Int, spec: String, name: String, note: String, src: String, now: Long, keep: Int): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cur = db.rawQuery("SELECT spec, step, source FROM widget WHERE id = ? AND rev = ?", arrayOf(id, expectRev.toString())).use { c ->
                if (c.moveToFirst()) Triple(c.getString(0), c.getString(1), c.getString(2)) else null
            } ?: return false
            db.insertWithOnConflict("widget_old", null, ContentValues().apply {
                put("widget_id", id); put("rev", expectRev); put("spec", cur.first); put("at", now); put("note", cur.second); put("src", cur.third)
            }, SQLiteDatabase.CONFLICT_REPLACE)
            val n = db.update("widget", ContentValues().apply {
                put("spec", spec); put("name", name); put("rev", expectRev + 1); put("step", note); put("source", src); put("updated", now)
            }, "id = ? AND rev = ?", arrayOf(id, expectRev.toString()))
            if (n != 1) return false
            // keep counts the current version too, so keep - 1 older ones stay.
            db.execSQL("DELETE FROM widget_old WHERE widget_id = ? AND rev NOT IN (SELECT rev FROM widget_old WHERE widget_id = ? ORDER BY rev DESC LIMIT ?)", arrayOf<Any>(id, id, (keep - 1).coerceAtLeast(1)))
            db.setTransactionSuccessful()
            return true
        } finally { db.endTransaction() }
    }

    // --- ConnectorStore ---
    override fun connections(): List<Connection> =
        readableDatabase.rawQuery("SELECT id, kind, label, base_url, host, auth, auth_name, secret_enc, created FROM connector ORDER BY created, id", null).use { c ->
            buildList { while (c.moveToNext()) add(Connection(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5), c.getString(6), c.getString(7), c.getLong(8))) }
        }

    override fun connection(id: String): Connection? = connections().firstOrNull { it.id == id }

    override fun saveConnection(c: Connection) {
        writableDatabase.insertWithOnConflict("connector", null, ContentValues().apply {
            put("id", c.id); put("kind", c.kind); put("label", c.label); put("base_url", c.baseUrl); put("host", c.host)
            put("auth", c.auth); put("auth_name", c.authName); put("secret_enc", c.secretEnc); put("created", c.created)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun deleteConnection(id: String) { writableDatabase.delete("connector", "id = ?", arrayOf(id)) }

    override fun wipe() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (t in listOf("events", "dodges", "haunted", "insights", "notif") + Schema.AGENT_TABLES + Schema.WIDGET_TABLES) db.delete(t, null, null)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun events(from: Long, to: Long): List<UsageEvent> =
        readableDatabase.rawQuery("SELECT pkg, type, ts FROM events WHERE ts >= ? AND ts < ? ORDER BY ts",
            arrayOf(from.toString(), to.toString())).use { c ->
            buildList { while (c.moveToNext()) add(UsageEvent(c.getString(0), EventType.entries[c.getInt(1)], c.getLong(2))) }
        }

    override fun addEvents(events: List<UsageEvent>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val st = db.compileStatement("INSERT OR IGNORE INTO events(pkg, type, ts) VALUES (?, ?, ?)")
            for (e in events) {
                st.clearBindings()
                st.bindString(1, e.pkg); st.bindLong(2, e.type.ordinal.toLong()); st.bindLong(3, e.ts)
                st.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun dodges(from: Long, to: Long): List<Dodge> =
        readableDatabase.rawQuery("SELECT pkg, ts, opened FROM dodges WHERE ts >= ? AND ts < ?",
            arrayOf(from.toString(), to.toString())).use { c ->
            buildList { while (c.moveToNext()) add(Dodge(c.getString(0), c.getLong(1), c.getInt(2) == 1)) }
        }

    override fun addDodge(d: Dodge) {
        writableDatabase.insert("dodges", null, ContentValues().apply {
            put("pkg", d.pkg); put("ts", d.ts); put("opened", if (d.openedAnyway) 1 else 0)
        })
    }

    override fun haunted(): Set<String> =
        readableDatabase.rawQuery("SELECT pkg FROM haunted", null).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }

    override fun setHaunted(pkg: String, on: Boolean) {
        if (on) writableDatabase.insertWithOnConflict("haunted", null, ContentValues().apply { put("pkg", pkg) }, SQLiteDatabase.CONFLICT_IGNORE)
        else writableDatabase.delete("haunted", "pkg = ?", arrayOf(pkg))
    }

    override fun lastInsightAt(key: String): Long? =
        readableDatabase.rawQuery("SELECT MAX(at) FROM insights WHERE k = ?", arrayOf(key)).use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }

    override fun saveInsights(insights: List<Insight>, at: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (i in insights) db.insert("insights", null, ContentValues().apply {
                put("k", i.key); put("kind", i.kind.name); put("pkg", i.pkg); put("score", i.score)
                put("text", i.text); put("action", encode(i.action)); put("at", at)
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun latestInsights(limit: Int): List<Insight> =
        readableDatabase.rawQuery("SELECT kind, pkg, score, text, action FROM insights ORDER BY at DESC, score DESC LIMIT ?",
            arrayOf(limit.toString())).use { c ->
            buildList {
                while (c.moveToNext()) add(Insight(
                    InsightKind.valueOf(c.getString(0)), c.getString(1), c.getDouble(2), c.getString(3), decode(c.getString(4)),
                ))
            }
        }

    override fun meta(key: String): String? =
        readableDatabase.rawQuery("SELECT v FROM meta WHERE k = ?", arrayOf(key)).use { c -> if (c.moveToFirst()) c.getString(0) else null }

    override fun setMeta(key: String, value: String) {
        writableDatabase.insertWithOnConflict("meta", null, ContentValues().apply { put("k", key); put("v", value) }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun clearMeta(prefix: String) {
        // Escape LIKE wildcards so the prefix is matched literally.
        val p = prefix.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        writableDatabase.delete("meta", "k LIKE ? ESCAPE '\\'", arrayOf("$p%"))
    }

    override fun prune(before: Long) {
        writableDatabase.delete("events", "ts < ?", arrayOf(before.toString()))
        writableDatabase.delete("insights", "at < ?", arrayOf((before - 60L * 86_400_000).toString()))
    }

    private fun encode(a: SuggestedAction?): String? = when (a) {
        null -> null
        is SuggestedAction.Haunt -> "haunt:" + a.pkg
        is SuggestedAction.SetWindDown -> "winddown:" + a.hour
        SuggestedAction.ShowGhosts -> "ghosts"
    }

    private fun decode(s: String?): SuggestedAction? = when {
        s == null -> null
        s.startsWith("haunt:") -> SuggestedAction.Haunt(s.removePrefix("haunt:"))
        s.startsWith("winddown:") -> s.removePrefix("winddown:").toIntOrNull()?.let { SuggestedAction.SetWindDown(it) }
        s == "ghosts" -> SuggestedAction.ShowGhosts
        else -> null
    }
}
