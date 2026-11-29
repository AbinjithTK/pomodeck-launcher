package com.ajstudio.pomodecklauncher.chat

data class ChatThread(val id: Long, val title: String, val updatedAt: Long)

/** [role] is "user" or "pomo". [cardJson] holds the card (see Cards.kt) so history shows it without running anything again. */
data class ChatMessage(val id: Long, val threadId: Long, val role: String, val text: String, val cardJson: String?, val at: Long)

/** Threads are for the person to read back. They are never replayed to a model. */
interface ChatStore {
    fun threads(): List<ChatThread>
    fun createThread(title: String, now: Long): Long
    fun renameThread(id: Long, title: String)
    fun deleteThread(id: Long)
    fun deleteAllThreads()
    fun messages(threadId: Long): List<ChatMessage>
    fun addMessage(threadId: Long, role: String, text: String, cardJson: String?, now: Long): Long
    /** Replaces what a message shows, e.g. a Confirm card that was answered. */
    fun updateMessage(id: Long, text: String, cardJson: String?)

    companion object {
        const val MAX_THREADS = 30
        const val MAX_MESSAGES = 200
        const val NEW_CHAT = "New chat"
    }
}

/** Removes threads still named "New chat" with nothing in them, so leaving without typing leaves nothing behind. Returns how many. */
fun ChatStore.dropEmptyThreads(keep: Long? = null): Int {
    val gone = threads().filter { it.id != keep && it.title == ChatStore.NEW_CHAT && messages(it.id).isEmpty() }
    gone.forEach { deleteThread(it.id) }
    return gone.size
}

data class AppLimit(val pkg: String, val minutesPerDay: Int, val enabled: Boolean)

/** One number per app. Nothing here blocks anything; the launcher reads it (see domain/LimitGate.kt). */
interface LimitStore {
    fun limits(): List<AppLimit>
    fun setLimit(pkg: String, minutes: Int, enabled: Boolean)
    fun removeLimit(pkg: String)
}
