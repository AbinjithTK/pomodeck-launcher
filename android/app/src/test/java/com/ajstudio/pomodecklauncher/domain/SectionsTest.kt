package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionsTest {
    private val apps = ('a'..'l').map { it.toString() }

    @Test fun seedsFromOrderInRowsOfFour() {
        assertEquals(listOf(Sec("Daily", 4), Sec("Work", 4)), Sections.seed(8))
        assertEquals(listOf(Sec("Daily", 4), Sec("Work", 2)), Sections.seed(6))
        assertEquals(emptyList<Sec>(), Sections.seed(0))
        assertEquals(3, Sections.seed(12).size)
    }

    @Test fun capIsClampedAndLimitedByWhatFits() {
        assertEquals(8, Sections.cap(8, 3))
        assertEquals(4, Sections.cap(8, 1))
        assertEquals(8, Sections.cap(20, 2))
        assertEquals(12, Sections.cap(12, 3))
        assertEquals(4, Sections.cap(1, 3))
        assertEquals(4, Sections.clampCap(-3))
    }

    @Test fun fitKeepsOneRowAndCoversEveryApp() {
        assertEquals(listOf(Sec("Daily", 4), Sec("Work", 3)), Sections.fit(listOf(Sec("Daily", 9), Sec("Work", 9)), 7))
        assertEquals(listOf(Sec("Daily", 4), Sec("Work", 1)), Sections.fit(listOf(Sec("Daily", 4)), 5))
        assertEquals(listOf(Sec("Mine", 4)), Sections.fit(listOf(Sec("Mine", 2)), 4))
        assertEquals(8, Sections.fit(emptyList(), 8).sumOf { it.size })
        assertEquals(12, Sections.fit(Sections.seed(4), 12).sumOf { it.size })
    }

    @Test fun renameKeepsNamesPlainAndShort() {
        val s = Sections.seed(8)
        assertEquals("Home", Sections.rename(s, 0, "  Home ")[0].name)
        assertEquals("Daily", Sections.rename(s, 0, "   ")[0].name)
        assertEquals(Sections.MAX_NAME, Sections.rename(s, 1, "x".repeat(40))[1].name.length)
        assertEquals(s, Sections.decode(Sections.encode(s)))
        assertEquals(s, Sections.rename(s, 9, "no"))
    }

    @Test fun moveBetweenSectionsKeepsTheSetAndOtherOrder() {
        val secs = Sections.seed(6)
        val m = Sections.moveToSection(apps, secs, 1, 1)!!
        assertEquals(apps.toSet(), m.apps.toSet())
        assertEquals(listOf(Sec("Daily", 3), Sec("Work", 3)), m.secs)
        assertEquals(listOf("a", "c", "d", "e", "f", "b"), m.apps.take(6))
        assertEquals(apps.drop(6), m.apps.drop(6))
    }

    @Test fun moveIntoAFullSectionSwaps() {
        val m = Sections.moveToSection(apps, Sections.seed(8), 0, 1)!!
        assertEquals(listOf(4, 4), m.secs.map { it.size })
        assertEquals(listOf("b", "c", "d", "h", "e", "f", "g", "a"), m.apps.take(8))
        assertEquals(apps.drop(8), m.apps.drop(8))
    }

    @Test fun movingTheLastAppOutDropsTheEmptySection() {
        val solo = Sections.moveToSection(apps, listOf(Sec("Daily", 3), Sec("Work", 1)), 3, 0)!!
        assertEquals(listOf(Sec("Daily", 4)), solo.secs)
        assertEquals(apps, solo.apps)
        val full = Sections.moveToSection(apps, listOf(Sec("Daily", 4), Sec("Work", 1)), 4, 0)!!
        assertEquals(listOf(4, 1), full.secs.map { it.size })
        assertEquals(listOf("a", "b", "c", "e", "d"), full.apps.take(5))
    }
    @Test fun badMovesChangeNothing() {
        val secs = Sections.seed(8)
        assertNull(Sections.moveToSection(apps, secs, 1, 0))
        assertNull(Sections.moveToSection(apps, secs, 1, 5))
        assertNull(Sections.moveToSection(apps, secs, 10, 0))
    }

    @Test fun placeAndSlotAgree() {
        val secs = listOf(Sec("Daily", 4), Sec("Work", 2))
        assertEquals(1 to 1, Sections.placeOf(secs, 5))
        assertNull(Sections.placeOf(secs, 6))
        // header 28, cell 108, gap 32: second row starts at 168 + 28.
        assertEquals(5, Sections.slotAt(secs, 100f, 200f, 90f, 28f, 108f, 32f, true))
        assertNull(Sections.slotAt(secs, 100f, 170f, 90f, 28f, 108f, 32f, true))
        assertNotNull(Sections.slotAt(secs, 100f, 170f, 90f, 28f, 108f, 32f, false))
        assertNull(Sections.slotAt(secs, 300f, 200f, 90f, 28f, 108f, 32f, true))
    }

    @Test fun fittingNeedsRoomForEachSection() {
        assertEquals(1, Sections.fitting(100f, 28f, 108f, 32f, 44f))
        assertEquals(2, Sections.fitting(352f, 28f, 108f, 32f, 44f))
        assertEquals(3, Sections.fitting(600f, 28f, 108f, 32f, 44f))
    }

    @Test fun layoutSwitchAndUndoTouchOnlyTheLook() {
        val saved = mutableMapOf<String, String>()
        val look = LookPrefs.from { null }
        assertEquals(HomeLayout.SECTIONS, look.layout)
        assertEquals(8, look.sectionCap)
        assertTrue(Sections.shouldIntro(look.layout, false, true))
        assertTrue(!Sections.shouldIntro(look.layout, true, true))
        val back = Sections.undoIntro(look)
        back.toMap().forEach { (k, v) -> saved[k] = v }
        assertEquals(HomeLayout.GRID, LookPrefs.from(saved::get).layout)
        // Nothing but look keys is written, so the saved app order and sections are untouched.
        assertTrue(saved.keys.all { it.startsWith("look.") })
        assertEquals(look.copy(layout = HomeLayout.GRID), LookPrefs.from(saved::get))
    }
}
