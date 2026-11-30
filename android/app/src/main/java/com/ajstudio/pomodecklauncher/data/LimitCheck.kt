package com.ajstudio.pomodecklauncher.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ajstudio.pomodecklauncher.MainActivity
import com.ajstudio.pomodecklauncher.R
import com.ajstudio.pomodecklauncher.domain.LimitCopy
import com.ajstudio.pomodecklauncher.domain.LimitGate
import com.ajstudio.pomodecklauncher.domain.LimitNotice
import java.time.LocalDate

/** Android side of limits. Reads Usage Access on the phone; nothing here leaves it. */
object LimitCheck {
    private fun startOfToday(): Long = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Foreground time today per package. Empty without Usage Access. */
    fun todayMs(c: Context): Map<String, Long> {
        if (!Ghosts.hasAccess(c)) return emptyMap()
        return runCatching {
            c.getSystemService(UsageStatsManager::class.java)
                .queryAndAggregateUsageStats(startOfToday(), System.currentTimeMillis())
                .mapValues { it.value.totalTimeInForeground }
        }.getOrDefault(emptyMap())
    }

    /** Called when an app is opened from home. Never throws. */
    fun check(c: Context, pkg: String): LimitGate.Result = runCatching {
        LimitGate.check(SqliteUsageStore.get(c), Ghosts.hasAccess(c), { todayMs(c)[it] ?: 0L }, pkg)
    }.getOrDefault(LimitGate.Result.Allow)
}

/**
 * For apps opened some other way (a notification, another launcher). Runs on return to home and on
 * screen-on from the floating Pomo service. No polling, no accessibility service. At most one quiet
 * notification per app per day, only when notifications were already opted in.
 */
object LimitNotifier {
    private const val CHANNEL = "pomo-limits"
    @Volatile private var lastRun = 0L

    fun runAsync(c: Context) {
        val app = c.applicationContext
        val now = System.currentTimeMillis()
        if (now - lastRun < 60_000L) return
        lastRun = now
        Thread { runCatching { run(app) } }.start()
    }

    /** Returns how many notifications were posted. */
    fun run(c: Context, today: LocalDate = LocalDate.now()): Int {
        val store = SqliteUsageStore.get(c)
        if (store.limits().none { it.enabled } || !Ghosts.hasAccess(c)) return 0
        UsageIngestor.ingest(c, store)
        val day = today.toEpochDay()
        val due = LimitNotice.due(store.limits(), LimitCheck.todayMs(c), store, day)
        if (due.isEmpty() || !TaskNotifier.canNotify(c, store)) return 0
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Check-ins about limits", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val pm = c.packageManager
        var n = 0
        for (d in due) {
            val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(d.pkg, 0)).toString() }.getOrDefault(d.pkg)
            val public = NotificationCompat.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_launcher_fg)
                .setContentTitle(LimitCopy.PUBLIC_NOTE).build()
            val note = NotificationCompat.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_launcher_fg)
                .setContentTitle("Pomo").setContentText(LimitCopy.noteText(label, d.usedMin, d.limitMin))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(public)
                .setPriority(NotificationCompat.PRIORITY_LOW).setContentIntent(open).setAutoCancel(true).build()
            nm.notify(("limit." + d.pkg).hashCode(), note)
            LimitNotice.markSent(store, d.pkg, day)
            n++
        }
        return n
    }
}
