package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskConsentTest {
    @Test fun `on-device model available answers on the phone and never offers the cloud`() {
        assertEquals(AskConsent.Decision.ANSWER_ON_DEVICE, AskConsent.decide(true, null))
        // Even a stray Send cannot move a question off the phone when the phone can answer it.
        assertEquals(AskConsent.Decision.ANSWER_ON_DEVICE, AskConsent.decide(true, AskConsent.Choice.SEND))
    }

    @Test fun `no on-device model offers the cloud and sends nothing yet`() {
        assertEquals(AskConsent.Decision.OFFER_CLOUD, AskConsent.decide(false, null))
    }

    @Test fun `not available then Send sends just that question`() {
        assertEquals(AskConsent.Decision.SEND_CLOUD, AskConsent.decide(false, AskConsent.Choice.SEND))
    }

    @Test fun `not available then Keep it here ends quietly`() {
        assertEquals(AskConsent.Decision.STAY, AskConsent.decide(false, AskConsent.Choice.KEEP))
    }

    @Test fun `only Send can reach the cloud`() {
        for (avail in listOf(true, false)) for (c in listOf(null) + AskConsent.Choice.entries) {
            val d = AskConsent.decide(avail, c)
            if (d == AskConsent.Decision.SEND_CLOUD) assertTrue(!avail && c == AskConsent.Choice.SEND)
        }
    }
}

class WarmCopyTest {
    private val all = listOf(Warm.CANT_REACH, Warm.NOT_SET_UP, Warm.ASK_CLOUD, Warm.retryLater("Friday's exam"))

    @Test fun `warm lines have no addresses, brand names, dashes or arrows`() {
        for (s in all) {
            assertFalse(s, s.contains("http", true) || s.contains(".com") || s.contains("firebase", true) || s.contains("gemini", true) || s.contains("google", true))
            assertFalse(s, s.contains('\u2014') || s.contains('\u2192') || s.contains("-->"))
            assertTrue(s, s.length < 90)
        }
    }

    @Test fun `retry line names the goal`() {
        assertTrue(Warm.retryLater("Friday's exam").contains("Friday's exam"))
    }

    @Test fun `waiting to retry shows on the task card`() {
        val t = TaskItem(1, "Exam", TaskState.ACTIVE, 0, 0)
        val s = listOf(TaskStep(1, 1, 0, StepKind.THINK_BIG, "p", ""))
        assertEquals("Step 1 of 1. Waiting to retry.", TaskText.status(t, s, 0, retrying = true))
        assertEquals("Step 1 of 1. Make a plan (cloud, goal text only).", TaskText.status(t, s, 0, retrying = false))
        assertEquals("Paused at step 1 of 1.", TaskText.status(t.copy(state = TaskState.PAUSED), s, 0, retrying = true))
    }

    @Test fun `privacy copy matches the consent rule`() {
        assertTrue(PrivacyCopy.CLOUD.contains("goal text"))
        assertTrue(PrivacyCopy.CLOUD.contains("only when you tap Send"))
        assertTrue(PrivacyCopy.onPhone.any { it.contains("unless you tap Send") })
    }
}
