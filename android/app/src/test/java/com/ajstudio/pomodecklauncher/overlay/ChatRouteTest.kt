package com.ajstudio.pomodecklauncher.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatRouteTest {
    @Test fun openChatOpensChat() = assertEquals(ChatRoute(null), ChatRoute.from(true, null))

    @Test fun threadExtraIsKept() = assertEquals(ChatRoute(7L), ChatRoute.from(true, 7L))

    @Test fun badThreadFallsBackToNormalOpening() {
        assertEquals(ChatRoute(null), ChatRoute.from(true, 0L))
        assertEquals(ChatRoute(null), ChatRoute.from(true, -3L))
    }

    @Test fun missingOrFalseExtraIsIgnored() {
        assertNull(ChatRoute.from(null, null))
        assertNull(ChatRoute.from(false, 7L))
        assertNull(ChatRoute.from(null, 7L))
    }
}
