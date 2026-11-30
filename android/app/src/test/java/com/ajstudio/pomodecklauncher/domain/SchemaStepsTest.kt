package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemaStepsTest {
    @Test fun `v6 to v7 only creates the widget tables`() {
        val sql = Schema.upgrade(6, 7)
        assertEquals(6, sql.size)
        assertFalse("the connector table came in v8", sql.joinToString().contains("connector"))
        val all = sql.joinToString("\n")
        for (t in Schema.WIDGET_TABLES - "connector") assertTrue(t, all.contains("CREATE TABLE IF NOT EXISTS $t("))
        assertTrue(sql.all { it.startsWith("CREATE TABLE IF NOT EXISTS") || it.startsWith("CREATE INDEX IF NOT EXISTS") })
    }

    @Test fun `v7 to v8 only creates the connector table and it holds no plain key`() {
        val sql = Schema.upgrade(7, 8)
        assertEquals(1, sql.size)
        assertTrue(sql[0].startsWith("CREATE TABLE IF NOT EXISTS connector("))
        assertTrue(sql[0].contains("secret_enc")); assertFalse(sql[0].contains(" key ")); assertFalse(sql[0].contains(" secret "))
        assertTrue("connector" in Schema.WIDGET_TABLES) // Delete everything clears it
        assertEquals(Schema.upgrade(7, 8), Schema.upgrade(1, 8).takeLast(1))
    }

    @Test fun `no step drops, deletes or rewrites data`() {
        for (old in 1..7) for (s in Schema.upgrade(old, 8)) {
            val u = s.uppercase()
            assertTrue(s, listOf("DROP ", "DELETE ", "ALTER ", "UPDATE ", "INSERT ").none { u.contains(it) })
        }
        // v9 may only add a column that has a default, so every old row stays valid.
        for (s in Schema.upgrade(8, 9)) {
            val u = s.uppercase()
            assertTrue(s, listOf("DROP ", "DELETE ", "UPDATE ", "INSERT ").none { u.contains(it) })
            if (u.startsWith("ALTER")) assertTrue(s, u.contains("ADD COLUMN") && u.contains("DEFAULT"))
        }
    }

    @Test fun `v8 to v9 adds thread, note and src with defaults and one index, nothing else`() {
        val sql = Schema.upgrade(8, 9)
        assertEquals(
            listOf(
                "ALTER TABLE widget ADD COLUMN thread INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE widget_old ADD COLUMN note TEXT NOT NULL DEFAULT ''",
                "ALTER TABLE widget_old ADD COLUMN src TEXT NOT NULL DEFAULT ''",
                "CREATE INDEX IF NOT EXISTS widget_row_w ON widget_row(widget_id)",
            ),
            sql,
        )
        assertFalse("by is an SQL keyword, the column is src", sql.joinToString().contains(" by "))
        assertFalse("docs columns wait for the docs reader", sql.joinToString().contains("docs_"))
    }

    @Test fun `every older version reaches v10 through the same steps in order, and fresh equals the full chain`() {
        val chain = (1..9).flatMap { Schema.upgrade(it, it + 1) }
        assertEquals(chain, Schema.fresh())
        for (old in 1..9) assertEquals(Schema.upgrade(old, 10), Schema.upgrade(old, 9) + Schema.upgrade(maxOf(old, 9), 10))
        // a database already at v9 runs only the v10 step, never the earlier creates again
        assertEquals(Schema.upgrade(9, 10), Schema.upgrade(9))
        assertTrue(Schema.upgrade(10).isEmpty())
    }

    @Test fun `every table the upgrades create for the person is cleared by Delete everything`() {
        val created = Schema.fresh().mapNotNull { Regex("CREATE TABLE IF NOT EXISTS (\\w+)").find(it)?.groupValues?.get(1) }
        val kept = setOf("memories", "helpers", "tasks", "task_steps", "layout", // cleared by their own stores in DeleteAll.run
            "notif") // cleared by name in SqliteUsageStore.deleteAll with events, dodges, haunted and insights
        for (t in created - kept) assertTrue(t, t in Schema.AGENT_TABLES || t in Schema.WIDGET_TABLES)
    }

    @Test fun `fresh install has the widget tables and an older version adds only what it lacks`() {
        assertTrue(Schema.fresh().joinToString().contains("widget_row"))
        assertTrue(Schema.upgrade(8, 8).isEmpty())
        assertTrue(Schema.upgrade(5, 6).none { it.contains("widget") })
        assertEquals(10, Schema.VERSION)
    }
}
