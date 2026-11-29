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

/**
 * The on-phone database. Android only keeps detailed usage events for about a week, so we
 * copy them here (30 days kept) for the agents. The file lives in the app's private storage
 * and is excluded from cloud backup.
 */
class SqliteUsageStore private constructor(context: Context) :
    SQLiteOpenHelper(context, "usage.db", null, Schema.VERSION), UsageStore, MemoryStore, HelperStore, TaskStore, LayoutStorage, ChatStore, LimitStore {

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

    override fun wipe() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (t in listOf("events", "dodges", "haunted", "insights") + Schema.AGENT_TABLES) db.delete(t, null, null)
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
