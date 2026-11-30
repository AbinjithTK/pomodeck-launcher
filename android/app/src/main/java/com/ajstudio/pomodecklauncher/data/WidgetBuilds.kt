package com.ajstudio.pomodecklauncher.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ajstudio.pomodecklauncher.MainActivity
import com.ajstudio.pomodecklauncher.R
import com.ajstudio.pomodecklauncher.ai.AiConfig
import com.ajstudio.pomodecklauncher.ai.HybridAi
import com.ajstudio.pomodecklauncher.widget.BuildCopy
import com.ajstudio.pomodecklauncher.widget.BuildFail
import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.DailyCap
import com.ajstudio.pomodecklauncher.widget.RepairLoop
import com.ajstudio.pomodecklauncher.widget.WidgetRec
import java.util.UUID
import java.util.concurrent.TimeUnit

/** The states a cloud build moves through. A placed widget is [WidgetRec.PLACED]; these are the ones before that. */
object BuildState {
    const val BUILDING = "building"
    const val READY = WidgetRec.READY
    /** The build stopped with a reason in `err`: a [BuildFail] name. */
    const val FAILED = "failed"
    /** Three tries and the spec still did not pass the phone's checks. The best try is kept in `spec`. */
    const val INVALID = "invalid"

    val ALL = setOf(BUILDING, READY, FAILED, INVALID)

    /** A build that has shown no progress for this long is called failed, so a person is never left looking at a bar that does not move. */
    const val STALE_MS = 15L * 60 * 1000
    /** A ready draft that was never placed is cleared after a week. */
    const val DRAFT_MS = 7L * 24 * 60 * 60 * 1000

    fun isStale(rec: WidgetRec, now: Long) = rec.state == BUILDING && now - rec.updated > STALE_MS
}

/**
 * Cloud builds that keep going when the person leaves the screen. One WorkManager job per build. The drawn frame is held by a
 * `widget` row in state [BuildState.BUILDING] that holds the ask and the current step, so the home screen can show it, and a
 * restarted app picks the job up again. Nothing here sends anything: the consent was given before [start].
 */
object WidgetBuilds {
    private const val CHANNEL = "widgets"
    private const val TAG = "widget-build"

    fun online(c: Context): Boolean {
        val cm = c.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** Builds used today, and the cap from Remote Config (or the in-app default). */
    fun usedToday(store: SqliteUsageStore, now: Long = System.currentTimeMillis()) = DailyCap.used(store::meta, now)

    fun capReached(store: SqliteUsageStore, now: Long = System.currentTimeMillis()) = !DailyCap.allowed(usedToday(store, now), AiConfig.build.dailyCap)

    /** Counts one new build for today. A repair is part of its build, and a retry after a failure is not counted again. */
    private fun count(store: SqliteUsageStore, now: Long) {
        store.setMeta(DailyCap.key(now), (usedToday(store, now) + 1).toString())
    }

    /** Starts a build in the drawn frame. The caller has checked consent, the cloud switch and the daily cap. Returns the draft id. */
    fun start(c: Context, store: SqliteUsageStore, page: Int, cells: Cells, ask: String, now: Long = System.currentTimeMillis()): String {
        val id = "b" + UUID.randomUUID().toString().replace("-", "").take(10)
        val first = if (online(c)) BuildCopy.READING else BuildCopy.WAITING
        store.saveWidget(WidgetRec(id, "New widget", "{}", 1, BuildState.BUILDING, "cloud", page, cells, "card", ask, first, "", 0, now, now))
        count(store, now)
        enqueue(c, id)
        return id
    }

    /** Same idea, same frame, no new count. */
    fun retry(c: Context, store: SqliteUsageStore, rec: WidgetRec, now: Long = System.currentTimeMillis()) {
        store.saveWidget(rec.copy(state = BuildState.BUILDING, step = if (online(c)) BuildCopy.READING else BuildCopy.WAITING, err = "", updated = now))
        enqueue(c, rec.id)
    }

    fun enqueue(c: Context, id: String) {
        val req = OneTimeWorkRequestBuilder<BuildWorker>()
            .setInputData(workDataOf("id" to id)).addTag(TAG)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork("widget-build-$id", ExistingWorkPolicy.REPLACE, req)
    }

    /** Stops the job and removes the draft. Whatever the model was still writing is dropped. */
    fun cancel(c: Context, store: SqliteUsageStore, id: String) {
        WorkManager.getInstance(c).cancelUniqueWork("widget-build-$id")
        store.softDelete(id, 1)
    }

    /** Delete everything: stop every job. The rows and the day's count are cleared with the database. */
    fun cancelAll(c: Context) {
        runCatching { WorkManager.getInstance(c).cancelAllWorkByTag(TAG) }
    }

    private fun canNotify(c: Context) = TaskNotifier.granted(c) && c.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() != false

    /** Only when notifications are already allowed. Never asks. Low importance, no sound. */
    fun notifyDone(c: Context, id: String, ok: Boolean) {
        if (!canNotify(c)) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Widgets", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle(if (ok) BuildCopy.NOTE_TITLE else BuildCopy.NOTE_FAIL_TITLE)
            .setContentText(if (ok) BuildCopy.NOTE_BODY else BuildCopy.NOTE_FAIL_BODY)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_launcher_fg).setContentTitle("Pomo has something for you").build())
            .setContentIntent(open).setAutoCancel(true).build()
        nm.notify(id.hashCode(), n)
    }
}

/** Runs one build: the loop, then one write of the result. Safe to run again after a restart. */
class BuildWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.success()
        val ctx = applicationContext
        val store = SqliteUsageStore.get(ctx)
        fun current() = store.widgets().firstOrNull { it.id == id }?.takeIf { it.state == BuildState.BUILDING }
        val rec = current() ?: return Result.success() // cancelled or already finished
        val step = { s: String -> current()?.let { store.saveWidget(it.copy(step = s, updated = System.currentTimeMillis())) }; Unit }
        // Read only now, after Send: the shapes of saved connections (no keys, no values), exactly what the consent sheet showed.
        val shapes = com.ajstudio.pomodecklauncher.widget.connector.ConnShapes.forPrompt(store.connections(), com.ajstudio.pomodecklauncher.widget.connector.WidgetRefresh.meta(store))
        val outcome = RepairLoop.run(rec.ask, rec.cells.w, rec.cells.h, AiConfig.build, { HybridAi.buildWidget(it) }, step, shapes)
        val now = System.currentTimeMillis()
        val live = current() ?: return Result.success() // cancelled while the model was answering: drop the result
        return when (outcome) {
            is RepairLoop.Outcome.Ready -> {
                store.saveWidget(live.copy(name = outcome.spec.name.take(30), spec = outcome.json, state = BuildState.READY, step = BuildCopy.READY,
                    source = outcome.source.name.lowercase(), err = "", updated = now))
                WidgetBuilds.notifyDone(ctx, id, true); Result.success()
            }
            is RepairLoop.Outcome.Invalid -> {
                // Codes and paths only. In a debug build the model's own spec is also logged, to tune the prompt.
                if (com.ajstudio.pomodecklauncher.BuildConfig.DEBUG) outcome.best?.chunked(900)?.forEachIndexed { i, s -> android.util.Log.i("WidgetBuild", "spec[$i] $s") }
                android.util.Log.i("WidgetBuild", "invalid after ${outcome.tries} tries: " + outcome.errors.joinToString("; ") { "${it.code} ${it.path} ${it.reason}" })
                store.saveWidget(live.copy(spec = outcome.best ?: "{}", state = BuildState.INVALID, step = "", err = BuildFail.INVALID.name, updated = now))
                WidgetBuilds.notifyDone(ctx, id, false); Result.success()
            }
            is RepairLoop.Outcome.Failed -> when (outcome.why) {
                // No network: wait here. The job runs again when a connection is back.
                BuildFail.OFFLINE -> { store.saveWidget(live.copy(step = BuildCopy.WAITING, updated = now)); Result.retry() }
                else -> {
                    android.util.Log.i("WidgetBuild", "failed: ${outcome.why}")
                    store.saveWidget(live.copy(spec = outcome.best ?: "{}", state = BuildState.FAILED, step = "", err = outcome.why.name, updated = now))
                    WidgetBuilds.notifyDone(ctx, id, false); Result.success()
                }
            }
        }
    }
}
