package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionizerTest {
    private val now = at(29, 12)

    @Test fun `foreground then background is one session`() {
        val s = Sessionizer.build(listOf(fg("a", at(29, 9)), bg("a", at(29, 9, 10))), now)
        assertEquals(listOf(Session("a", at(29, 9), at(29, 9, 10))), s)
    }

    @Test fun `switching apps closes the previous one without a background event`() {
        val s = Sessionizer.build(listOf(fg("a", at(29, 9)), fg("b", at(29, 9, 5)), bg("b", at(29, 9, 6))), now)
        assertEquals(listOf(Session("a", at(29, 9), at(29, 9, 5)), Session("b", at(29, 9, 5), at(29, 9, 6))), s)
    }

    @Test fun `screen off closes the open app`() {
        val s = Sessionizer.build(listOf(fg("a", at(29, 9)), off(at(29, 9, 3))), now)
        assertEquals(listOf(Session("a", at(29, 9), at(29, 9, 3))), s)
    }

    @Test fun `still open at the end is closed at now`() {
        val s = Sessionizer.build(listOf(fg("a", at(29, 11, 30))), now)
        assertEquals(listOf(Session("a", at(29, 11, 30), now)), s)
    }

    @Test fun `missing close is capped at four hours`() {
        val s = Sessionizer.build(listOf(fg("a", at(28, 9))), now)
        assertEquals(Sessionizer.MAX_SESSION_MS, s.single().durationMs)
    }

    @Test fun `short gaps in the same app merge`() {
        val s = Sessionizer.build(listOf(
            fg("a", at(29, 9)), bg("a", at(29, 9, 1)),
            fg("a", at(29, 9, 1, 3)), bg("a", at(29, 9, 2)),
        ), now)
        assertEquals(listOf(Session("a", at(29, 9), at(29, 9, 2))), s)
    }

    @Test fun `longer gaps stay separate`() {
        val s = Sessionizer.build(listOf(
            fg("a", at(29, 9)), bg("a", at(29, 9, 1)),
            fg("a", at(29, 9, 3)), bg("a", at(29, 9, 4)),
        ), now)
        assertEquals(2, s.size)
    }

    @Test fun `input order does not matter`() {
        val s = Sessionizer.build(listOf(bg("a", at(29, 9, 1)), fg("a", at(29, 9))), now)
        assertEquals(listOf(Session("a", at(29, 9), at(29, 9, 1))), s)
    }

    @Test fun `zero length sessions are dropped`() {
        // b is replaced by a in the same millisecond, so b never really showed.
        val s = Sessionizer.build(listOf(fg("b", at(29, 10)), fg("a", at(29, 10)), bg("a", at(29, 10, 1))), now)
        assertEquals(listOf(Session("a", at(29, 10), at(29, 10, 1))), s)
    }
}
