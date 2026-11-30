package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/** Runs the real SQL on a real SQLite, so the upgrade and the caps are proven on the statements the phone uses. */
class SchemaV10Test {
    private val now = 1_000_000_000_000L
    private fun db(): Connection = DriverManager.getConnection("jdbc:sqlite::memory:")
    private fun Connection.run(sql: String) = createStatement().use { it.execute(sql) }
    private fun Connection.count(t: String) = createStatement().use { s -> s.executeQuery("SELECT COUNT(*) FROM $t").use { it.next(); it.getInt(1) } }
    private fun Connection.long(sql: String) = createStatement().use { s -> s.executeQuery(sql).use { it.next(); it.getLong(1) } }

    private fun v9(c: Connection) {
        c.run("CREATE TABLE events(pkg TEXT NOT NULL, type INTEGER NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY(pkg, type, ts))")
        c.run("CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT)")
        Schema.upgrade(1, 9).forEach { c.run(it) }
    }

    @Test fun `v9 to v10 only creates the notification table and its index`() {
        val sql = Schema.upgrade(9, 10)
        assertEquals(2, sql.size)
        assertTrue(sql[0].startsWith("CREATE TABLE IF NOT EXISTS notif("))
        assertTrue(sql[1].startsWith("CREATE INDEX IF NOT EXISTS"))
        assertEquals(sql, Schema.upgrade(1, 10).takeLast(2))
        assertTrue(Schema.upgrade(10, 10).isEmpty())
        assertEquals(10, Schema.VERSION)
    }

    @Test fun `the table holds title, text, app and time and nothing else`() {
        val cols = db().use { c ->
            c.run(Schema.upgrade(9, 10)[0])
            c.createStatement().use { s -> s.executeQuery("PRAGMA table_info(notif)").use { r -> buildList { while (r.next()) add(r.getString("name")) } } }
        }
        assertEquals(listOf("id", "pkg", "title", "text", "at"), cols)
    }

    @Test fun `an upgrade keeps every existing row and can run twice`() {
        db().use { c ->
            v9(c)
            c.run("INSERT INTO meta(k, v) VALUES('look.columns', '5')")
            c.run("INSERT INTO events(pkg, type, ts) VALUES('a.one', 1, 100)")
            c.run("INSERT INTO memories(kind, text, source, sensitivity, weight, created, updated) VALUES('FACT', 'likes tea', 'TOLD', 'LOW', 1.0, 1, 1)")
            c.run("INSERT INTO helpers(hour, minute, days, action, text, enabled, last_fired, created) VALUES(22, 0, 31, 'SAY', 'night', 1, 0, 0)")
            Schema.upgrade(9, 10).forEach { c.run(it) }
            Schema.upgrade(9, 10).forEach { c.run(it) }
            assertEquals(1, c.count("meta")); assertEquals(1, c.count("events")); assertEquals(1, c.count("memories")); assertEquals(1, c.count("helpers"))
            assertEquals(0, c.count("notif"))
        }
    }

    @Test fun `a fresh install has the table too`() {
        db().use { c ->
            Schema.fresh().forEach { c.run(it) }
            assertEquals(0, c.count("notif"))
        }
    }

    private fun save(c: Connection, at: Long) {
        c.prepareStatement("INSERT INTO notif(pkg, title, text, at) VALUES('a.one', 't', 'x', ?)").use { it.setLong(1, at); it.executeUpdate() }
        c.prepareStatement(NotifSql.DELETE_OLD).use { it.setLong(1, now - NotifRules.MAX_AGE_MS); it.executeUpdate() }
        c.run(NotifSql.DELETE_OVER_CAP)
    }

    @Test fun `the clean-up the phone runs keeps 500 rows and 48 hours`() {
        db().use { c ->
            Schema.upgrade(9, 10).forEach { c.run(it) }
            for (i in 1..620) save(c, now - 100_000 + i)
            assertEquals(500, c.count("notif"))
            assertEquals(now - 100_000 + 620, c.long("SELECT MAX(at) FROM notif"))
            assertEquals(now - 100_000 + 121, c.long("SELECT MIN(at) FROM notif"))
            c.run("INSERT INTO notif(pkg, title, text, at) VALUES('a.old', 't', 'x', ${now - NotifRules.MAX_AGE_MS - 1})")
            assertEquals(501, c.count("notif"))
            save(c, now)
            assertEquals(500, c.count("notif"))
            assertEquals(0, c.long("SELECT COUNT(*) FROM notif WHERE pkg = 'a.old'").toInt())
        }
    }

    @Test fun `reading recent rows honours the age and the order`() {
        db().use { c ->
            Schema.upgrade(9, 10).forEach { c.run(it) }
            c.run("INSERT INTO notif(pkg, title, text, at) VALUES('a', 't1', 'x', ${now - 10}), ('a', 't2', 'x', ${now - 5}), ('a', 'old', 'x', ${now - NotifRules.MAX_AGE_MS - 5})")
            val titles = c.prepareStatement(NotifSql.SELECT_RECENT).use { p ->
                p.setLong(1, now - NotifRules.MAX_AGE_MS)
                p.executeQuery().use { r -> buildList { while (r.next()) add(r.getString("title")) } }
            }
            assertEquals(listOf("t2", "t1"), titles)
            assertFalse(titles.contains("old"))
        }
    }
}
