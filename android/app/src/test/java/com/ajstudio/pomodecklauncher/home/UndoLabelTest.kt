package com.ajstudio.pomodecklauncher.home

import com.ajstudio.pomodecklauncher.data.Essential
import org.junit.Assert.assertEquals
import org.junit.Test

class UndoLabelTest {
    private val ess = Essential.default()

    @Test fun `hiding a quick button names it`() {
        val after = ess.map { if (it.id == Essential.ASK) it.copy(shown = false) else it }
        assertEquals("Undo hide Ask Pomo", UndoLabel.of(listOf("a"), listOf("d"), ess, listOf("a"), listOf("d"), after))
        assertEquals("Undo show Ask Pomo", UndoLabel.of(listOf("a"), listOf("d"), after, listOf("a"), listOf("d"), ess))
    }

    @Test fun `moving an app names the one that travelled`() {
        assertEquals("Undo move a", UndoLabel.of(listOf("a", "b", "c"), listOf(), ess, listOf("b", "c", "a"), listOf(), ess))
    }

    @Test fun `dock change names the app`() {
        assertEquals("Undo add c to dock", UndoLabel.of(listOf("a", "c"), listOf("d"), ess, listOf("a"), listOf("d", "c"), ess))
    }
}
