package com.ajstudio.pomodecklauncher.overlay

import com.ajstudio.pomodecklauncher.domain.QuickChat
import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.WidgetGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassMathTest {
    private fun spec(n: String) = CardSpec("{\"n\":\"$n\"}", n, "cloud", 3, 2)

    // --- blur and size ---
    @Test fun blurIsLiveOnlyOnAndroid12WithTheSystemSwitchOn() {
        assertTrue(GlassBlur.live(31, true))
        assertTrue(GlassBlur.live(34, true))
        assertFalse(GlassBlur.live(30, true))
        assertFalse(GlassBlur.live(34, false))
    }

    @Test fun withoutBlurTheTintIsNearlySolid() {
        assertEquals(0.70f, GlassBlur.tintAlpha(true), 0f)
        assertEquals(0.92f, GlassBlur.tintAlpha(false), 0f)
        assertTrue(GlassBlur.tintAlpha(false) > GlassBlur.tintAlpha(true))
    }

    @Test fun panelIs88PercentUpTo380() {
        assertEquals(360.8f, GlassSize.panelWidthDp(410f), 0.01f)
        assertEquals(380f, GlassSize.panelWidthDp(600f), 0f)
        assertEquals(280.0f, GlassSize.panelWidthDp(318.18f), 0.01f)
    }

    @Test fun aCardAtRealSizeMatchesHome() {
        // 411 dp wide: cell (411 - 32) / 4 = 94.75, a 3 by 2 card is 276.25 by 181.5 dp
        assertEquals(276.25f, GlassSize.cardWidthDp(411f, 3), 0.01f)
        assertEquals(181.5f, GlassSize.cardHeightDp(411f, 2), 0.01f)
        assertTrue(GlassSize.cardFits(411f, 3))
        assertFalse(GlassSize.cardFits(411f, 4))
    }

    // --- revision chain and Undo ---
    @Test fun changeAddsAStepAndUndoGoesBackExactlyOne() {
        var c = SpecChain().push(spec("a"))
        assertFalse(c.canUndo)
        c = c.push(spec("b")).push(spec("c"))
        assertEquals("c", c.current?.name)
        assertEquals(2, c.revisions)
        c = c.undo()
        assertEquals("b", c.current?.name)
        c = c.undo()
        assertEquals("a", c.current?.name)
        assertFalse(c.canUndo)
        assertEquals("a", c.undo().current?.name)
    }

    @Test fun chainKeepsTheNewestEight() {
        var c = SpecChain()
        for (i in 1..12) c = c.push(spec("s$i"))
        assertEquals(SpecChain.MAX, c.steps.size)
        assertEquals("s12", c.current?.name)
        assertEquals("s5", c.steps.first().name)
    }

    @Test fun emptyChainHasNothingToUndo() {
        val c = SpecChain()
        assertNull(c.current)
        assertEquals(c, c.undo())
    }

    // --- routing ---
    @Test fun nextLineRevisesAfterChangeIt() {
        val r = GlassRoute.route("make it blue", true, QuickChat::isWidgetAsk)
        assertEquals(GlassIntent.Change("make it blue"), r)
    }

    @Test fun widgetAskStartsANewOneAndOtherLinesAreChat() {
        assertEquals(GlassIntent.Make("make a widget that shows the time in Tokyo"), GlassRoute.route("make a widget that shows the time in Tokyo", false, QuickChat::isWidgetAsk))
        assertEquals(GlassIntent.Chat("what is a pomodoro"), GlassRoute.route("what is a pomodoro", false, QuickChat::isWidgetAsk))
        assertNull(GlassRoute.route("   ", false, QuickChat::isWidgetAsk))
    }

    @Test fun askIsCutTo200() {
        val long = "make a widget " + "x".repeat(400)
        assertEquals(200, (GlassRoute.route(long, false, QuickChat::isWidgetAsk) as GlassIntent.Make).ask.length)
    }

    // --- free spot and drop target ---
    private val rows = 5

    @Test fun firstFreeSpotLooksPageByPage() {
        val full = listOf(Cells(0, 0, 4, 4), Cells(0, 4, 4, 1))
        val pages = listOf(full, listOf(Cells(0, 0, 2, 2)))
        val r = DropPlan.freeSpot(pages, 3, 2, rows, 3)
        assertEquals(1, r?.first)
        assertEquals(Cells(2, 0, 3, 2).let { Cells(0, 2, 3, 2) }, r?.second)
    }

    @Test fun emptyHomeGivesPageZeroTopLeft() {
        assertEquals(0 to Cells(0, 0, 3, 2), DropPlan.freeSpot(emptyList(), 3, 2, rows, 3))
    }

    @Test fun noFreeSpotAnywhereIsNull() {
        val full = (0 until 3).map { listOf(Cells(0, 0, 4, 4), Cells(0, 4, 4, 1)) }
        assertNull(DropPlan.freeSpot(full, 1, 1, rows, 3))
    }

    @Test fun dropTargetFollowsTheFingerAndSnapsToCells() {
        // pitch 100, side 16: a finger at the middle of cell (1,1) to (2,1) holds a 2 by 1 card at x 1
        val t = DropPlan.target(16f + 200f, 150f, 100f, 16f, 2, 1, emptyList(), rows)
        assertEquals(Cells(1, 1, 2, 1), t.cells)
        assertTrue(t.fits)
        assertNull(t.hint)
    }

    @Test fun dropTargetIsKeptInsideThePage() {
        val t = DropPlan.target(5000f, 5000f, 100f, 16f, 3, 2, emptyList(), rows)
        assertEquals(Cells(1, 3, 3, 2), t.cells)
        assertTrue(t.fits)
        val t2 = DropPlan.target(-500f, -500f, 100f, 16f, 3, 2, emptyList(), rows)
        assertEquals(Cells(0, 0, 3, 2), t2.cells)
    }

    @Test fun takenSpotDoesNotFitAndHintsTheNearestFreeOne() {
        val taken = listOf(Cells(0, 0, 4, 2))
        val t = DropPlan.target(16f + 200f, 100f, 100f, 16f, 2, 2, taken, rows)
        assertFalse(t.fits)
        assertNotNull(t.hint)
        assertTrue(WidgetGrid.fits(t.hint!!, taken, rows))
        assertEquals(2, t.hint!!.y)
    }

    @Test fun edgeZoneIsEitherSide() {
        assertTrue(DropPlan.nearEdge(10f, 1000f, 40f))
        assertTrue(DropPlan.nearEdge(990f, 1000f, 40f))
        assertFalse(DropPlan.nearEdge(500f, 1000f, 40f))
    }

    @Test fun handoffIsReadOnce() {
        val c = DropCard("c1", "Tokyo", "{}", 3, 2, "cloud", "ask")
        GlassHandoff.give(c)
        assertEquals(c, GlassHandoff.peek())
        assertEquals(c, GlassHandoff.take())
        assertNull(GlassHandoff.take())
    }
}
