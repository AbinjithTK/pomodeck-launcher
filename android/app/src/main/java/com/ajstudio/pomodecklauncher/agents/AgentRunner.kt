package com.ajstudio.pomodecklauncher.agents

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ajstudio.pomodecklauncher.ai.HybridAi
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.data.Ghosts
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.data.UsageIngestor
import com.ajstudio.pomodecklauncher.domain.AgentContext
import com.ajstudio.pomodecklauncher.domain.LearnSwitch
import com.ajstudio.pomodecklauncher.domain.Orchestrator
import com.ajstudio.pomodecklauncher.domain.Recall
import com.ajstudio.pomodecklauncher.domain.Route
import com.ajstudio.pomodecklauncher.domain.RoleModel
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Wires the pure agents to the phone: ingest usage, build the role model from Android's
 * app categories, run the orchestrator. Wording polish uses the ON-DEVICE model only,
 * because usage facts must not leave the phone. Background runs never phrase (on-device
 * inference only works in the foreground) and keep the agents' own text.
 */
object AgentRunner {
    private const val LAST_RUN = "agents_last_run"
    private const val MIN_GAP_MS = 15 * 60_000L

    suspend fun run(c: Context, foreground: Boolean, force: Boolean = false): Orchestrator.Report? {
        val store = SqliteUsageStore.get(c)
        val now = System.currentTimeMillis()
        val last = store.meta(LAST_RUN)?.toLongOrNull() ?: 0
        if (!force && now - last < MIN_GAP_MS) return null
        // Only throttle after a run that could read usage, so granting access takes effect at once.
        if (Ghosts.hasAccess(c)) store.setMeta(LAST_RUN, now.toString())

        UsageIngestor.ingest(c, store, now)
        val apps = Apps.load(c)
        val labels = apps.associate { it.component.packageName to it.label }
        val dock = Apps.dock(c, apps).map { it.component.packageName }.toSet()
        val ctx = AgentContext(
            store = store, now = now, zone = ZoneId.systemDefault(),
            roles = RoleModel(categories(c, labels.keys), essentials = dock),
            labels = { labels[it] ?: it },
            ghostCount = Ghosts.find(c, apps.filter { it.component.packageName !in dock }).size,
            memory = if (LearnSwitch.isOn(store::meta)) store else null,
        )
        val phrase: (suspend (com.ajstudio.pomodecklauncher.domain.Insight) -> String?)? =
            if (foreground) { i -> HybridAi.phraseOnDevice(i.text, Recall.pick(store.all(), i.text, Route.ON_DEVICE_ONLY)) } else null
        return Orchestrator().run(ctx, phrase)
    }

    internal fun categories(c: Context, pkgs: Set<String>): Map<String, String> {
        if (Build.VERSION.SDK_INT < 26) return emptyMap()
        val pm = c.packageManager
        return pkgs.mapNotNull { p ->
            val cat = runCatching { pm.getApplicationInfo(p, 0).category }.getOrNull() ?: return@mapNotNull null
            p to when (cat) {
                ApplicationInfo.CATEGORY_SOCIAL -> "social"
                ApplicationInfo.CATEGORY_VIDEO -> "video"
                ApplicationInfo.CATEGORY_GAME -> "game"
                ApplicationInfo.CATEGORY_NEWS -> "news"
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> "productivity"
                ApplicationInfo.CATEGORY_MAPS -> "maps"
                else -> "other"
            }
        }.toMap()
    }

    fun schedule(c: Context) {
        val req = PeriodicWorkRequestBuilder<AgentWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("pomo-agents", ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

class AgentWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result =
        runCatching { AgentRunner.run(applicationContext, foreground = false, force = true) }
            .fold({ Result.success() }, { Result.retry() })
}
