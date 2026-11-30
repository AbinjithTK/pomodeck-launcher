package com.ajstudio.pomodecklauncher.data

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.ajstudio.pomodecklauncher.domain.NotifItem
import com.ajstudio.pomodecklauncher.domain.NotifRules
import com.ajstudio.pomodecklauncher.domain.NotifSeen
import java.util.concurrent.Executors

/**
 * Reads notifications for the opt-in digest. It does nothing until the person turns the digest on in the Deck,
 * even when Android's Notification access is already granted. It only reads: it never dismisses, snoozes or changes a notification.
 * Saved per notification: the app, the title, the text and the time. Nothing leaves the phone from here.
 */
class DigestListener : NotificationListenerService() {
    private val io = Executors.newSingleThreadExecutor()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val s = sbn ?: return
        val n = s.notification ?: return
        // Read everything we need now: the object may change after this call returns.
        val pkg = s.packageName ?: return
        val skip = pkg == packageName || s.isOngoing ||
            (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0 ||
            n.category == Notification.CATEGORY_TRANSPORT || n.category == Notification.CATEGORY_PROGRESS ||
            n.category == Notification.CATEGORY_SERVICE || n.category == Notification.CATEGORY_CALL
        if (skip) return
        val secret = n.visibility == Notification.VISIBILITY_SECRET
        val extras = n.extras
        val title = NotifRules.clip(extras?.getCharSequence(Notification.EXTRA_TITLE), NotifRules.TITLE_MAX)
        val text = NotifRules.clip(extras?.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras?.getCharSequence(Notification.EXTRA_TEXT), NotifRules.TEXT_MAX)
        val at = if (s.postTime > 0) s.postTime else System.currentTimeMillis()
        io.execute {
            try { save(pkg, title, text, at, secret) } catch (_: Exception) { /* a failed save must never disturb the real notification */ }
        }
    }

    private fun save(pkg: String, title: String, text: String, at: Long, secret: Boolean) {
        val store = SqliteUsageStore.get(this)
        if (store.meta(NotifRules.KEY_ON) != "1") return
        // Counts only, so the Deck can suggest the busiest apps. No text is kept for an app that was not included.
        store.setMeta(NotifRules.KEY_SEEN, NotifSeen.bump(store.meta(NotifRules.KEY_SEEN), pkg))
        if (secret) return
        val selected = NotifRules.decodeApps(store.meta(NotifRules.KEY_APPS))
        if (!NotifRules.accept(selected, pkg, packageName, title, text)) return
        val now = System.currentTimeMillis()
        if (NotifRules.isDuplicate(store.recent(now), pkg, title, text, now)) return
        store.add(NotifItem(0, pkg, title, text, at), now)
    }

    override fun onDestroy() { io.shutdown(); super.onDestroy() }
}
