package com.ajstudio.pomodecklauncher.overlay

/**
 * What the floating Pomo asks MainActivity to do through intent extras. Anything else is ignored.
 * [threadId] is the thread to show; null means the chat's normal opening (thread list, or a new chat when empty).
 */
data class ChatRoute(val threadId: Long?) {
    companion object {
        const val EXTRA_OPEN_CHAT = "pomo_open_chat"
        const val EXTRA_THREAD = "pomo_open_thread"

        /** [openChat] is the extra's value (null when absent), [thread] the thread extra (null or below 1 when absent). */
        fun from(openChat: Boolean?, thread: Long?): ChatRoute? =
            if (openChat != true) null else ChatRoute(thread?.takeIf { it > 0 })
    }
}
