package com.ajstudio.pomodecklauncher.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.ajstudio.pomodecklauncher.domain.UsageStore
import java.time.ZoneId

/** The launcher's side of the floating Pomo: the Deck switch and the checks when home opens. Call off the main thread for store access. */
object OverlayControl {
    private const val KEY_PENDING = "overlay_pending"

    fun canDraw(c: Context) = Settings.canDrawOverlays(c)

    /** The Deck switch was turned on. Returns what happened so the Deck can show the Xiaomi steps. */
    fun turnOn(c: Context, store: UsageStore): OverlayState.Step {
        val step = OverlayState.stepForTurnOn(canDraw(c))
        if (step == OverlayState.Step.NEED_PERMISSION) {
            store.setMeta(KEY_PENDING, "1")
            c.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + c.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } else {
            store.setMeta(OverlayState.KEY_ON, "1")
            store.setMeta(OverlayState.KEY_HIDE_UNTIL, "0")
            start(c)
        }
        return step
    }

    fun turnOff(c: Context, store: UsageStore) {
        store.setMeta(OverlayState.KEY_ON, "0")
        store.setMeta(KEY_PENDING, "0")
        c.stopService(Intent(c, PomoOverlayService::class.java))
    }

    /** Runs each time home is shown. Returns a line for Pomo to say when the bubble was stopped by the phone. */
    fun onHomeShown(c: Context, store: UsageStore, now: Long = System.currentTimeMillis()): String? {
        if (store.meta(KEY_PENDING) == "1" && canDraw(c)) {
            store.setMeta(KEY_PENDING, "0")
            store.setMeta(OverlayState.KEY_ON, "1")
            store.setMeta(OverlayState.KEY_HIDE_UNTIL, "0")
        }
        val on = OverlayState.isOn(store::meta)
        val hidden = OverlayState.hiddenUntil(store::meta)
        val running = PomoOverlayService.running
        val killed = OverlayState.wasKilled(on, hidden, now, store.meta(OverlayState.KEY_ALIVE), running)
        if (killed) store.setMeta(OverlayState.KEY_ALIVE, "0")
        if (OverlayState.shouldRun(on, canDraw(c), hidden, now) && !running) start(c)
        return if (killed) OverlayCopy.KILLED else null
    }

    /** Called from the launcher's onResume and onPause: the floating Pomo hides while our home screen is in front. Main thread. */
    fun setLauncherInFront(front: Boolean) = PomoOverlayService.onLauncherFront(front)

    /** Called from PeekActivity onStart and onStop: the floating face hides while the panel is open. Main thread. */
    fun setPanelOpen(open: Boolean) = PomoOverlayService.onPanelOpen(open)

    fun start(c: Context) {
        runCatching { ContextCompat.startForegroundService(c, Intent(c, PomoOverlayService::class.java)) }
    }

    fun midnight(now: Long) = OverlayState.nextMidnight(now, ZoneId.systemDefault())
}
