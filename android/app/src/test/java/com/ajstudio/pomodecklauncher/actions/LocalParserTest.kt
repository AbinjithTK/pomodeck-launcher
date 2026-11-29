package com.ajstudio.pomodecklauncher.actions

import com.ajstudio.pomodecklauncher.home.Reorder.Spot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalParserTest {
    private fun p(s: String) = LocalParser.parse(s, emptyList())

    @Test fun `reminder with evening default`() {
        val a = p("remind me to call mum at 6")!!.action as Action.Alarm
        assertEquals(18, a.hour); assertEquals(0, a.minute); assertEquals("Call mum", a.label)
    }

    @Test fun `explicit am and minutes`() {
        val a = p("wake me at 7:30 am")!!.action as Action.Alarm
        assertEquals(7, a.hour); assertEquals(30, a.minute)
    }

    @Test fun `timer and break`() {
        assertEquals(Action.Timer(25, "Timer"), p("timer 25 min")!!.action)
        assertEquals(Action.Timer(5, "Break"), p("set a break for 5 min")!!.action)
    }

    @Test fun `note and goal`() {
        assertEquals(Action.Note("buy milk"), p("note: buy milk")!!.action)
        assertEquals(Action.SetGoal("Exam on Tuesday"), p("goal: Exam on Tuesday")!!.action)
    }

    @Test fun `plain questions go to the model`() {
        assertNull(p("what should I study first?"))
    }

    @Test fun `remember and forget commands`() {
        assertEquals(Action.Remember("I am vegetarian"), p("remember: I am vegetarian")!!.action)
        assertEquals(Action.Remember("exam is on Tuesday"), p("remember that exam is on Tuesday")!!.action)
        assertEquals(Action.Forget("vegetarian"), p("forget vegetarian")!!.action)
        assertEquals(Action.Forget("goal"), p("forget: goal")!!.action)
        assertNull(p("remember:"))
        assertNull(p("forget"))
    }

    @Test fun `move asks name the app and the place`() {
        assertEquals("Maps" to Spot.Dock, LocalParser.moveAsk("move Maps to the dock"))
        assertEquals("Notes" to Spot.Page(2), LocalParser.moveAsk("put Notes on page 2"))
        assertEquals("Notes" to Spot.Page(2), LocalParser.moveAsk("move Notes to the second page"))
        assertEquals("Clock" to Spot.Beside("Calendar"), LocalParser.moveAsk("move Clock next to Calendar."))
        assertEquals("Chrome" to Spot.First, LocalParser.moveAsk("move Chrome to the front"))
        assertNull(LocalParser.moveAsk("move on with my day"))
        assertNull(LocalParser.moveAsk("what should I move to"))
    }
}