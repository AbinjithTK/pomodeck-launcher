package com.ajstudio.pomodecklauncher.data

import android.content.ContentValues
import com.ajstudio.pomodecklauncher.domain.HauntSpotStore

/** The haunt_spot table (usage.db v6): package -> grid index. Stays on the phone. */
class SqliteHauntSpots(private val db: SqliteUsageStore) : HauntSpotStore {
    override fun spots(): Map<String, Int> =
        db.readableDatabase.rawQuery("SELECT pkg, slot FROM haunt_spot", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), c.getInt(1)) }
        }

    override fun setSpot(pkg: String, slot: Int) {
        db.writableDatabase.insertWithOnConflict("haunt_spot", null,
            ContentValues().apply { put("pkg", pkg); put("slot", slot) }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun clearSpot(pkg: String) { db.writableDatabase.delete("haunt_spot", "pkg = ?", arrayOf(pkg)) }
}
