package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class FinderTest {
    private val names = listOf("Calendar", "Camera", "Google Maps", "WhatsApp", "Calculator", "Notes")

    @Test fun `start of name ranks first`() {
        assertEquals(listOf("Calculator", "Calendar", "Camera"), Finder.search(names, "ca") { it })
    }

    @Test fun `start of a word and letters in order also match`() {
        assertEquals(listOf("Google Maps"), Finder.search(names, "maps") { it })
        assertEquals(listOf("WhatsApp"), Finder.search(names, "wsp") { it })
    }

    @Test fun `accents are ignored both ways`() {
        assertEquals(listOf("Café"), Finder.search(listOf("Café", "Notes"), "cafe") { it })
        assertEquals(listOf("Cafe"), Finder.search(listOf("Cafe", "Notes"), "café") { it })
    }

    @Test fun `empty query keeps everything and nonsense finds nothing`() {
        assertEquals(names, Finder.search(names, "  ") { it })
        assertEquals(emptyList<String>(), Finder.search(names, "zzz") { it })
    }

    private fun at(hour: Int, day: Int = 1) =
        LocalDateTime.of(2026, 11, day, hour, 10).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test fun `picks favour apps opened around this hour`() {
        val s = listOf(
            Session("mail", at(9, 1), at(9, 1) + 60_000),
            Session("mail", at(9, 2), at(9, 2) + 60_000),
            Session("maps", at(10, 1), at(10, 1) + 60_000),
            Session("maps", at(8, 2), at(8, 2) + 60_000),
            Session("game", at(22, 1), at(22, 1) + 60_000),
            Session("game", at(22, 2), at(22, 2) + 60_000),
        )
        assertEquals(listOf("mail", "maps"), Finder.picks(s, ZoneOffset.UTC, hour = 9, skip = emptySet()))
        assertEquals(listOf("game"), Finder.picks(s, ZoneOffset.UTC, hour = 22, skip = emptySet()))
    }

    @Test fun `picks skip haunted apps and wrap around midnight`() {
        val s = listOf(
            Session("late", at(23, 1), at(23, 1) + 1_000),
            Session("late", at(0, 2), at(0, 2) + 1_000),
            Session("bad", at(0, 1), at(0, 1) + 1_000),
            Session("bad", at(0, 2), at(0, 2) + 1_000),
        )
        assertEquals(listOf("late"), Finder.picks(s, ZoneOffset.UTC, hour = 0, skip = setOf("bad")))
    }
}
