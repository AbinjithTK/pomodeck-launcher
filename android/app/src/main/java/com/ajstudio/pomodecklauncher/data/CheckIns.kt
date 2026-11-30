package com.ajstudio.pomodecklauncher.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ajstudio.pomodecklauncher.MainActivity
import com.ajstudio.pomodecklauncher.R
import com.ajstudio.pomodecklauncher.agents.AgentRunner
import com.ajstudio.pomodecklauncher.domain.CheckIn
import com.ajstudio.pomodecklauncher.domain.QueuedLine
import com.ajstudio.pomodecklauncher.domain.RoleModel
import com.ajstudio.pomodecklauncher.domain.Sessionizer
import com.ajstudio.pomodecklauncher.domain.TimeWaste
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Background check-ins. Rules only: no model runs here, nothing leaves the phone.
 * A run reads local usage, may queue ONE short line, and stops. The line is said in the speech
 * bubble the next time home is shown. A notification is posted only if notifications were opted in.
 */
object CheckIns {
    private const val DAY = 24L * 60 * 60 * 1000
    private const val NOTE_ID = 4001

    fun schedule(c: Context) {
        val req = PeriodicWorkRequestBuilder<CheckInWorker>(3, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build()).build()
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("pomo-checkins", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** One run. Returns why it skipped, or null when it ran. Call off the main thread. */
    suspend fun run(c: Context, now: Long = System.currentTimeMillis()): CheckIn.Skip? {
        val store = SqliteUsageStore.get(c)
        val zone = ZoneId.systemDefault()
        CheckIn.gate(CheckIn.isOn(store::meta), Ghosts.hasAccess(c), CheckIn.runsToday(store.meta(CheckIn.KEY_RUNS), now, zone))
            ?.let { return it }
        store.setMeta(CheckIn.KEY_RUNS, CheckIn.bumpRuns(store.meta(CheckIn.KEY_RUNS), now, zone))

        UsageIngestor.ingest(c, store, now)
        val apps = Apps.load(c)
        val labels = apps.associate { it.component.packageName to it.label }
        val dock = Apps.dock(c, apps).map { it.component.packageName }.toSet()
        val roles = RoleModel(AgentRunner.categories(c, labels.keys), essentials = dock)
        val sessions = Sessionizer.build(store.events(now - 8 * DAY, now), now)
        val hits = TimeWaste.evaluate(sessions, now, zone, roles::role) { labels[it] ?: it }
        val hit = CheckIn.pick(hits, { store.meta(CheckIn.lastKey(it)) }, now) ?: return null

        store.setMeta(CheckIn.lastKey(hit.rule), now.toString())
        val q = CheckIn.add(CheckIn.decode(store.meta(CheckIn.KEY_QUEUE)), QueuedLine(now, hit.rule, hit.line))
        store.setMeta(CheckIn.KEY_QUEUE, CheckIn.encode(q))
        if (TaskNotifier.canNotify(c, store)) post(c, hit.line)
        return null
    }

    /** The next waiting line for the speech bubble, or null. Empty when the switch is off. Call off the main thread. */
    fun take(c: Context, now: Long = System.currentTimeMillis()): String? {
        val store = SqliteUsageStore.get(c)
        if (!CheckIn.isOn(store::meta)) return null
        val (line, rest) = CheckIn.take(CheckIn.decode(store.meta(CheckIn.KEY_QUEUE)), now)
        store.setMeta(CheckIn.KEY_QUEUE, CheckIn.encode(rest))
        return line?.text
    }

    fun clear(store: SqliteUsageStore) = store.setMeta(CheckIn.KEY_QUEUE, "")

    private fun post(c: Context, text: String) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("pomo-tasks", "Working on", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm.notify(NOTE_ID, NotificationCompat.Builder(c, "pomo-tasks")
            .setSmallIcon(R.drawable.ic_launcher_fg).setContentTitle("Pomo").setContentText(text)
            .setContentIntent(open).setAutoCancel(true).build())
    }
}

class CheckInWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result =
        // Haunted apps roam first: it is separate from the check-in switch, and only moves apps the person haunted.
        runCatching { HauntRoam.run(applicationContext) }.let {
            runCatching { CheckIns.run(applicationContext) }.fold({ Result.success() }, { Result.retry() })
        }
}
