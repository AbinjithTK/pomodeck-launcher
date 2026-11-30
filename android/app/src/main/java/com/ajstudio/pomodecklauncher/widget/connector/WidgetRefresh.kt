package com.ajstudio.pomodecklauncher.widget.connector

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ajstudio.pomodecklauncher.data.KeyVault
import com.ajstudio.pomodecklauncher.data.KeystoreBackend
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.RunResult
import com.ajstudio.pomodecklauncher.widget.WidgetEngine
import com.ajstudio.pomodecklauncher.widget.WidgetRec
import com.ajstudio.pomodecklauncher.widget.WidgetSchedule
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import com.ajstudio.pomodecklauncher.widget.WidgetValidator
import com.ajstudio.pomodecklauncher.widget.mcp.CallRouter
import com.ajstudio.pomodecklauncher.widget.mcp.HttpUrlMcpTransport
import com.ajstudio.pomodecklauncher.widget.mcp.McpRunner
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Runs actions that hold a call, from a button, the lazy refresh when a widget is shown, and the background job.
 * The network part happens first and holds no lock; the state is then read again and written in one short step, so a refresh
 * never overwrites an entry the person added while it waited.
 */
object WidgetRefresh {
    private const val TAG = "widget-refresh"
    /** The system runs a periodic job a little early or late; a job two minutes early still counts as on time. */
    private const val EARLY_MS = 120_000L
    private val lock = ReentrantLock()

    fun meta(store: SqliteUsageStore) = object : Meta {
        override fun get(key: String) = store.meta(key)
        override fun put(key: String, value: String) = store.setMeta(key, value)
    }

    fun vault() = KeyVault(KeystoreBackend())

    /** Key for the last time a refresh was tried (drives "is it due"), and the last time it worked (drives "updated 2 h ago"). */
    fun tryKey(id: String) = "w.try.$id"
    fun okKey(id: String) = "w.last.$id"
    fun failKey(id: String) = "w.fail.$id"

    /**
     * Runs [action] for a placed widget. Returns null when the widget is gone or the spec cannot be read.
     * shortcut: a call's query reads the state as it was when the run started, so a step before the call cannot feed it.
     */
    fun run(ctx: Context, widgetId: String, action: String, inputs: Map<String, String> = emptyMap(), rowId: Long? = null, now: Long = System.currentTimeMillis(), confirmed: Boolean = false): RunResult? {
        val store = SqliteUsageStore.get(ctx)
        val rec = store.widgets().firstOrNull { it.id == widgetId && (it.state == WidgetRec.PLACED || it.state == WidgetRec.CHAT) } ?: return null
        val spec = WidgetValidator.validate(rec.spec).spec ?: return null
        val zone = ZoneId.systemDefault()
        val m = meta(store)
        m.put(tryKey(widgetId), now.toString())
        val v = vault()
        val runner = CallRouter(CallRunner(widgetId, spec, store, v, m, zone = zone), McpRunner(widgetId, spec, store, v, m, SystemResolver, HttpUrlMcpTransport(), zone, confirmed))
        // 1. The network, with no lock held. Each call is asked for once, in order; the first failure stops the run.
        val snapshot = store.loadState(spec, widgetId)
        val got = LinkedHashMap<String, CallOutcome>()
        for (st in spec.stepsOf(action).filter { it.op == "call" }) {
            val call = spec.calls.firstOrNull { it.id == st.call } ?: continue
            val o = got.getOrPut(call.id) { runner.fetch(call, Env(spec, snapshot, inputs, now, zone)) }
            if (o is CallOutcome.Fail) return failed(store, m, widgetId, action, now, o.code)
        }
        // 2. Read the state again, run the steps with the answers already in hand, and save once.
        lock.withLock {
            val fresh = store.loadState(spec, widgetId)
            val r = WidgetEngine.run(spec, fresh, action, rowId, inputs, now, zone, Prefetched(got))
            return when (r) {
                is RunResult.Ok -> {
                    if (r.changed && r.state != fresh) store.saveState(widgetId, r.state)
                    store.logRun(widgetId, now, action, true, "")
                    m.put(okKey(widgetId), now.toString()); store.clearMeta(failKey(widgetId))
                    r
                }
                is RunResult.Failed -> failed(store, m, widgetId, action, now, r.code)
            }
        }
    }

    private fun failed(store: SqliteUsageStore, m: Meta, id: String, action: String, now: Long, code: String): RunResult.Failed {
        store.logRun(id, now, action, false, code)
        if (code.startsWith("C_")) m.put(failKey(id), "$code:$now")
        return RunResult.Failed(code, code)
    }

    private class Prefetched(val got: Map<String, CallOutcome>) : CallFetcher {
        override fun fetch(call: com.ajstudio.pomodecklauncher.widget.CallDef, env: Env) = got[call.id] ?: CallOutcome.Fail(ConnFail.UNEXPECTED.code)
    }

    // --- background job ---

    /** One periodic job per placed widget that has a schedule with a call. Never faster than 15 minutes. UPDATE keeps one job per widget when the spec changes. */
    fun schedule(ctx: Context, widgetId: String, spec: WidgetSpec) {
        val wm = WorkManager.getInstance(ctx)
        val period = WidgetSchedule.periodMinutes(spec)
        if (period == null) { wm.cancelUniqueWork(name(widgetId)); return }
        val req = PeriodicWorkRequestBuilder<RefreshWorker>(period.toLong(), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf("id" to widgetId)).addTag(TAG).build()
        wm.enqueueUniquePeriodicWork(name(widgetId), ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun cancel(ctx: Context, widgetId: String) { runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(name(widgetId)) } }

    /** Delete everything: stop every refresh job and forget every saved key. The connector rows go with the widget tables. */
    fun purge(ctx: Context) {
        runCatching { WorkManager.getInstance(ctx).cancelAllWorkByTag(TAG) }
        vault().forgetAll()
    }

    private fun name(id: String) = "widget-refresh-$id"

    class RefreshWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
        override suspend fun doWork(): Result {
            val id = inputData.getString("id") ?: return Result.success()
            val store = SqliteUsageStore.get(applicationContext)
            val rec = store.widgets().firstOrNull { it.id == id && it.state == WidgetRec.PLACED } ?: return Result.success()
            val spec = WidgetValidator.validate(rec.spec).spec ?: return Result.success()
            val now = System.currentTimeMillis()
            val last = store.meta(tryKey(id))?.toLongOrNull()
            val action = WidgetSchedule.dueAction(spec, last, now + EARLY_MS, ZoneId.systemDefault()) ?: return Result.success()
            run(applicationContext, id, action, now = now)
            return Result.success() // a failed refresh keeps the old numbers and shows its strip; the next period tries again
        }
    }
}
