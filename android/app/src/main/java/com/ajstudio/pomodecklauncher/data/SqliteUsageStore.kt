package com.ajstudio.pomodecklauncher.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.ajstudio.pomodecklauncher.domain.Dodge
import com.ajstudio.pomodecklauncher.domain.EventType
import com.ajstudio.pomodecklauncher.domain.Insight
import com.ajstudio.pomodecklauncher.domain.InsightKind
import com.ajstudio.pomodecklauncher.domain.SuggestedAction
import com.ajstudio.pomodecklauncher.domain.UsageEvent
import com.ajstudio.pomodecklauncher.domain.UsageStore

/**
 * The on-phone database. Android only keeps detailed usage events for about a week, so we
 * copy them here (30 days kept) for the agents. The file lives in the app's private storage
 * and is excluded from cloud backup.
 */
class SqliteUsageStore private constructor(context: Context) :
    SQLiteOpenHelper(context, "usage.db", null, 1), UsageStore {

    companion object {
        @Volatile private var instance: SqliteUsageStore? = null
        fun get(c: Context) = instance ?: synchronized(this) {
            instance ?: SqliteUsageStore(c.applicationContext).also { instance = it }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE events(pkg TEXT NOT NULL, type INTEGER NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY(pkg, type, ts))")
        db.execSQL("CREATE INDEX events_ts ON events(ts)")
        db.execSQL("CREATE TABLE dodges(pkg TEXT NOT NULL, ts INTEGER NOT NULL, opened INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE haunted(pkg TEXT PRIMARY KEY)")
        db.execSQL("CREATE TABLE insights(k TEXT NOT NULL, kind TEXT NOT NULL, pkg TEXT, score REAL, text TEXT, action TEXT, at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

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
