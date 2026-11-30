package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemaV7Test {
    @Test fun `v6 to v7 only creates the widget tables`() {
        val sql = Schema.upgrade(6, 7)
        assertEquals(6, sql.size)
        val all = sql.joinToString("\n")
        for (t in Schema.WIDGET_TABLES) assertTrue(t, all.contains("CREATE TABLE IF NOT EXISTS $t("))
        assertTrue(sql.all { it.startsWith("CREATE TABLE IF NOT EXISTS") || it.startsWith("CREATE INDEX IF NOT EXISTS") })
        assertFalse("no connector table yet", all.contains("connector"))
    }

    @Test fun `no step drops, deletes or rewrites data`() {
        for (old in 1..6) for (s in Schema.upgrade(old, 7)) {
            val u = s.uppercase()
            assertTrue(s, listOf("DROP ", "DELETE ", "ALTER ", "UPDATE ", "INSERT ").none { u.contains(it) })
        }
    }

    @Test fun `fresh install has the widget tables and an older version adds only what it lacks`() {
        assertTrue(Schema.fresh().joinToString().contains("widget_row"))
        assertTrue(Schema.upgrade(7, 7).isEmpty())
        assertTrue(Schema.upgrade(5, 6).none { it.contains("widget") })
        assertEquals(7, Schema.VERSION)
    }
}
