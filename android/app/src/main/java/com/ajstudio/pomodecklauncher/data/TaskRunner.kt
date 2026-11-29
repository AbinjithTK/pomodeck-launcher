package com.ajstudio.pomodecklauncher.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ajstudio.pomodecklauncher.MainActivity
import com.ajstudio.pomodecklauncher.R
import com.ajstudio.pomodecklauncher.ai.AiReply
import com.ajstudio.pomodecklauncher.ai.HybridAi
import com.ajstudio.pomodecklauncher.ai.Source
import com.ajstudio.pomodecklauncher.domain.Next
import com.ajstudio.pomodecklauncher.domain.NotifyPolicy
import com.ajstudio.pomodecklauncher.domain.StepKind
import com.ajstudio.pomodecklauncher.domain.StepState
import com.ajstudio.pomodecklauncher.domain.TaskEngine
import com.ajstudio.pomodecklauncher.domain.TaskItem
import com.ajstudio.pomodecklauncher.domain.TaskPrompts
import com.ajstudio.pomodecklauncher.domain.TaskState
import com.ajstudio.pomodecklauncher.domain.TaskStep
import com.ajstudio.pomodecklauncher.domain.WaitSpec
import com.ajstudio.pomodecklauncher.domain.Warm
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Runs "Working on" tasks on the phone. It only asks [TaskEngine] what is next and does it.
 * Small thinks run only while home is showing (on-device AI needs the app in front); waits and
 * big thinks can run from WorkManager. App steps are never run here: Pomo asks, the user taps.
 */
object TaskRunner {
    private val lock = Mutex()
    private const val RETRY_MS = 15 * 60_000L
    fun retryKey(taskId: Long) = "task.retry.$taskId"

    enum class SurfaceKind { ASK, RESULT, NEEDS_HOME, DONE, FAILED }

    data class Surface(val kind: SurfaceKind, val task: TaskItem, val step: TaskStep?, val text: String, val source: Source? = null)
    data class Outcome(val surfaces: List<Surface>, val wakeAt: Long? = null)

    suspend fun advance(c: Context, homeShowing: Boolean): Outcome = lock.withLock {
        val store = SqliteUsageStore.get(c)
        val zone = ZoneId.systemDefault()
        val out = ArrayList<Surface>()
        var wake: Long? = null
        fun wakeAt(t: Long) { wake = minOf(wake ?: t, t) }

        for (task in store.tasks().filter { it.state == TaskState.ACTIVE }) {
            var guard = 0
            loop@ while (guard++ < 80) {
                val steps = store.steps(task.id)
                val now = System.currentTimeMillis()
                when (val n = TaskEngine.next(task, steps, homeShowing, now)) {
                    Next.Idle -> break@loop
                    Next.Finished -> {
                        store.setTaskState(task.id, TaskState.DONE, now)
                        out += Surface(SurfaceKind.DONE, task, null, "${task.goal} is done. Nice work.")
                        break@loop
                    }
                    is Next.RunBig -> if (!think(store, task, n.step, HybridAi.askCloud(TaskPrompts.big(task.goal, n.step.text)), homeShowing, out)) {
                        wakeAt(now + RETRY_MS); break@loop
                    }
                    is Next.RunSmall -> {
                        val plan = steps.firstOrNull { it.kind == StepKind.THINK_BIG && it.state == StepState.DONE }?.result
                        if (!think(store, task, n.step, HybridAi.ask(TaskPrompts.small(task.goal, n.step.text, plan), com.ajstudio.pomodecklauncher.ai.Job.TASK), homeShowing, out)) {
                            wakeAt(now + RETRY_MS); break@loop
                        }
                    }
                    is Next.AskUser -> { out += Surface(SurfaceKind.ASK, task, n.step, n.step.text); break@loop }
                    is Next.NeedsHome -> { out += Surface(SurfaceKind.NEEDS_HOME, task, n.step, "A check-in is ready for ${task.goal}."); break@loop }
                    is Next.StartWait -> {
                        val due = WaitSpec.dueAt(n.step.arg, now, zone)
                        if (due == null) store.updateStep(n.step.id, StepState.SKIPPED, null, 0)
                        else store.updateStep(n.step.id, StepState.PENDING, null, due)
                    }
                    is Next.WaitDue -> store.updateStep(n.step.id, StepState.DONE, null, n.step.dueAt)
                    is Next.WaitUntil -> { wakeAt(n.at); break@loop }
                }
            }
        }
        wake?.let { TaskScheduler.schedule(c, it) }
        Outcome(out, wake)
    }

    private fun think(store: SqliteUsageStore, task: TaskItem, step: TaskStep, reply: AiReply, homeShowing: Boolean, out: MutableList<Surface>): Boolean {
        if (reply.error != null || reply.text.isBlank()) {
            store.setMeta(retryKey(task.id), "1")
            if (homeShowing) out += Surface(SurfaceKind.FAILED, task, step, Warm.retryLater(task.goal))
            return false
        }
        store.setMeta(retryKey(task.id), "0")
        val text = TaskPrompts.clean(reply.text)
        store.updateStep(step.id, StepState.DONE, text, 0)
        out += Surface(SurfaceKind.RESULT, task, step, text, reply.source)
        return true
    }

    /** The user agreed to an app step (or skipped it). */
    fun finishStep(c: Context, stepId: Long, skipped: Boolean) {
        SqliteUsageStore.get(c).updateStep(stepId, if (skipped) StepState.SKIPPED else StepState.DONE, null, 0)
    }
}

object TaskScheduler {
    /** Wakes the runner at [at]. One request per minute, so repeats do not pile up. */
    fun schedule(c: Context, at: Long) {
        val delay = (at - System.currentTimeMillis()).coerceAtLeast(0)
        val req = OneTimeWorkRequestBuilder<TaskWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(c).enqueueUniqueWork("pomo-tasks-" + at / 60_000, ExistingWorkPolicy.KEEP, req)
    }

    /** Called when the app starts, so waits survive a reboot even if no request is left. */
    fun ensure(c: Context) {
        val req = OneTimeWorkRequestBuilder<TaskWorker>().setInitialDelay(1, TimeUnit.MINUTES).build()
        WorkManager.getInstance(c).enqueueUniqueWork("pomo-tasks-boot", ExistingWorkPolicy.KEEP, req)
    }
}

class TaskWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result = runCatching {
        val o = TaskRunner.advance(applicationContext, homeShowing = false)
        TaskNotifier.maybe(applicationContext, o.surfaces)
    }.fold({ Result.success() }, { Result.retry() })
}

/** Notifications are opt-in: Pomo asks once in a bubble, and nothing is posted without the permission. */
object TaskNotifier {
    const val OPT_IN = "notif.optin"
    const val DECLINED = "notif.declined"
    private const val CHANNEL = "pomo-tasks"

    fun granted(c: Context) = Build.VERSION.SDK_INT < NotifyPolicy.ANDROID_13 ||
        c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun canNotify(c: Context, store: SqliteUsageStore) =
        NotifyPolicy.canNotify(Build.VERSION.SDK_INT, granted(c), store.meta(OPT_IN) == "1")

    fun shouldAsk(c: Context, store: SqliteUsageStore, hasWait: Boolean) =
        NotifyPolicy.shouldAsk(hasWait, store.meta(DECLINED) == "1", store.meta(OPT_IN) == "1", Build.VERSION.SDK_INT, granted(c))

    fun maybe(c: Context, surfaces: List<TaskRunner.Surface>) {
        val store = SqliteUsageStore.get(c)
        if (!canNotify(c, store)) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Working on", NotificationManager.IMPORTANCE_DEFAULT))
        for (s in surfaces) {
            val step = s.step ?: continue
            if (s.kind != TaskRunner.SurfaceKind.ASK && s.kind != TaskRunner.SurfaceKind.NEEDS_HOME) continue
            val key = "notified." + step.id
            if (store.meta(key) != null) continue
            store.setMeta(key, "1")
            val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_fg).setContentTitle("Pomo").setContentText(s.text)
                .setContentIntent(open).setAutoCancel(true).build()
            nm.notify(step.id.toInt(), n)
        }
    }
}
