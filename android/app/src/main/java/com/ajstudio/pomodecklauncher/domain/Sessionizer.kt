package com.ajstudio.pomodecklauncher.domain

/**
 * Turns raw foreground/background events into sessions.
 *
 * Rules:
 * - Only one app is in the foreground: a FOREGROUND event closes any other open app.
 * - SCREEN_OFF closes everything (people lock the phone without leaving the app).
 * - A session still open at the end is closed at `now`, capped at [MAX_SESSION_MS]
 *   (a missing BACKGROUND event must not create a 3-day session).
 * - Back-to-back sessions of the same app with a gap under [MERGE_GAP_MS] are one session
 *   (rotating the screen or a permission dialog should not count as a second open).
 * - Zero-length sessions are dropped.
 */
object Sessionizer {
    const val MERGE_GAP_MS = 5_000L
    const val MAX_SESSION_MS = 4L * 60 * 60 * 1000

    fun build(events: List<UsageEvent>, now: Long): List<Session> {
        // At the same timestamp, closing events go before opening ones.
        val sorted = events.sortedWith(compareBy<UsageEvent>({ it.ts }, { if (it.type == EventType.FOREGROUND) 1 else 0 }))
        val open = LinkedHashMap<String, Long>()
        val raw = ArrayList<Session>()

        fun close(pkg: String, at: Long) {
            val start = open.remove(pkg) ?: return
            raw += Session(pkg, start, minOf(at, start + MAX_SESSION_MS))
        }

        for (e in sorted) {
            when (e.type) {
                EventType.FOREGROUND -> {
                    open.keys.filter { it != e.pkg }.forEach { close(it, e.ts) }
                    if (e.pkg !in open) open[e.pkg] = e.ts
                }
                EventType.BACKGROUND -> close(e.pkg, e.ts)
                EventType.SCREEN_OFF -> open.keys.toList().forEach { close(it, e.ts) }
            }
        }
        open.keys.toList().forEach { close(it, now) }

        return merge(raw.filter { it.durationMs > 0 }.sortedBy { it.start })
    }

    private fun merge(sessions: List<Session>): List<Session> {
        val out = ArrayList<Session>()
        for (s in sessions) {
            val last = out.lastOrNull()
            if (last != null && last.pkg == s.pkg && s.start - last.end in 0..MERGE_GAP_MS) {
                out[out.size - 1] = last.copy(end = maxOf(last.end, s.end))
            } else {
                out += s
            }
        }
        return out
    }
}
