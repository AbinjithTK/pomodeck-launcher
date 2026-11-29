package com.ajstudio.pomodecklauncher.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.ajstudio.pomodecklauncher.domain.EventType
import com.ajstudio.pomodecklauncher.domain.UsageEvent
import com.ajstudio.pomodecklauncher.domain.UsageStore

/** Copies new foreground/background/screen-off events from Android into the local store. */
object UsageIngestor {
    private const val CURSOR = "ingest_cursor"
    private const val DAY = 24L * 60 * 60 * 1000

    /** Returns how many events were copied. Does nothing without Usage access. */
    fun ingest(c: Context, store: UsageStore, now: Long = System.currentTimeMillis()): Int {
        if (!Ghosts.hasAccess(c)) return 0
        val from = store.meta(CURSOR)?.toLongOrNull() ?: (now - 7 * DAY)
        val usm = c.getSystemService(UsageStatsManager::class.java)
        val events = usm.queryEvents(from, now)
        val e = UsageEvents.Event()
        val out = ArrayList<UsageEvent>()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.packageName == c.packageName) continue
            val type = when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> EventType.FOREGROUND
                UsageEvents.Event.ACTIVITY_PAUSED -> EventType.BACKGROUND
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN -> EventType.SCREEN_OFF
                else -> null
            } ?: continue
            out += UsageEvent(if (type == EventType.SCREEN_OFF) UsageEvent.ANY else e.packageName, type, e.timeStamp)
        }
        store.addEvents(out)
        store.setMeta(CURSOR, now.toString())
        return out.size
    }
}
