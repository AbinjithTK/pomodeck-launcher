package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemaV7Test {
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
    }

    @Test fun `fresh install has the widget tables and an older version adds only what it lacks`() {
        assertTrue(Schema.fresh().joinToString().contains("widget_row"))
        assertTrue(Schema.upgrade(8, 8).isEmpty())
        assertTrue(Schema.upgrade(5, 6).none { it.contains("widget") })
        assertEquals(8, Schema.VERSION)
    }
}
