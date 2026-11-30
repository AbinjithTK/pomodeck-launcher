package com.ajstudio.pomodecklauncher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostTravelTest {
    @Test fun `animations off holds the old order long enough for three quick taps`() {
        // Three taps about 0.4 s apart reach the third tap at 0.8 s.
        assertTrue(GhostTravel.flipDelayMs(peeks = 2, still = true) >= 1_200)
    }

    @Test fun `animations on keeps the start of the last leg`() {
        assertEquals(GhostTravel.flipAt(2), GhostTravel.flipDelayMs(peeks = 2, still = false))
    }
}
