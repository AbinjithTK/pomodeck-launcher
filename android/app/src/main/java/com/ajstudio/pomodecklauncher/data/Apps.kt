package com.ajstudio.pomodecklauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Process
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** Name and component only. Icons are loaded per tile, because some phones (MIUI)
 *  re-render every icon and loading them all up front left the grid empty for seconds. */
data class AppEntry(
    val label: String,
    val component: ComponentName,
    /** The work profile this app belongs to (its serial number), or null for the person's own apps. */
    val work: Long? = null,
) {
    /** The saved name. Same as the old one for the person's own apps, so earlier layouts still resolve. */
    val key: String get() = com.ajstudio.pomodecklauncher.domain.AppKey.of(component.flattenToString(), work)
}

/** Start-up timing notes for logcat (tag PomoStartup): ms since the process started. Nothing is stored or sent. */
object Startup {
    private var n = 0
    private fun ms() = android.os.SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()
    fun icon() { if (n < 8) android.util.Log.i("PomoStartup", "icon ${++n} ready at ${ms()} ms") }
    fun grid(count: Int) { if (count > 0 && !gridDone) { gridDone = true; android.util.Log.i("PomoStartup", "grid of $count apps shown at ${ms()} ms") } }
    private var gridDone = false
}

object Apps {
    private val iconCache = LruCache<String, ImageBitmap>(200)

    fun load(context: Context): List<AppEntry> {
        val la = context.getSystemService(LauncherApps::class.java)
        val um = context.getSystemService(android.os.UserManager::class.java)
        val me = Process.myUserHandle()
        // Our own entry (the HOME + LAUNCHER activity) stays out of the list, search and Pomo's open-app tool.
        // shortcut: work profile apps are told apart by profile only in the layout; haunting, ghosts and limits still go by package.
        return la.profiles.flatMap { user ->
            val work = if (user == me) null else um.getSerialNumberForUser(user)
            com.ajstudio.pomodecklauncher.domain.AppMenu
                .withoutOwn(runCatching { la.getActivityList(null, user) }.getOrDefault(emptyList()), context.packageName) { it.componentName.packageName }
                .map { AppEntry(if (work == null) it.label.toString() else context.packageManager.getUserBadgedLabel(it.label, user).toString(), it.componentName, work) }
        }.sortedBy { it.label.lowercase() }
    }

    /** The profile an app belongs to. */
    fun userOf(context: Context, app: AppEntry): android.os.UserHandle {
        val work = app.work ?: return Process.myUserHandle()
        val um = context.getSystemService(android.os.UserManager::class.java)
        return context.getSystemService(LauncherApps::class.java).profiles.firstOrNull { um.getSerialNumberForUser(it) == work } ?: Process.myUserHandle()
    }

    /** Fill the icon cache in the order the screen needs it: dock, page one, then the rest. Call off the main thread. */
    fun warm(context: Context, ordered: List<AppEntry>, tint: Int, original: Boolean, limit: Int = 40) {
        ordered.take(limit).forEach { runCatching { icon(context, it, tint, original = original) } }
    }

    /** Call off the main thread. */
    /** One-colour glyph of the app icon in [tint], or the app's own icon when [original]. Call off the main thread. */
    fun icon(context: Context, app: AppEntry, tint: Int, size: Int = 144, original: Boolean = false): ImageBitmap? {
        val key = app.key + "#" + tint + if (original) "o" else ""
        iconCache.get(key)?.let { return it }
        val la = context.getSystemService(LauncherApps::class.java)
        val info = la.getActivityList(app.component.packageName, userOf(context, app))
            .firstOrNull { it.componentName == app.component } ?: return null
        val bmp = if (original) {
            Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { b ->
                val d = info.getIcon(0)
                d.setBounds(0, 0, size, size)
                d.draw(Canvas(b))
            }
        } else IconStyler.glyph(info.getIcon(0), size, tint)
        return bmp.asImageBitmap().also { iconCache.put(key, it); Startup.icon() }
    }

    /** The phone's own default Phone, Messages, Camera and Browser, for the dock. */
    fun dock(context: Context, all: List<AppEntry>): List<AppEntry> {
        val pm = context.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:")),
            Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com")),
        )
        val labels = listOf("phone", "messages", "camera", "chrome")
        return intents.mapIndexedNotNull { i, intent ->
            // resolveActivity can return the system chooser (MIUI does this for the camera),
            // so check every handler, then fall back to the app's name.
            val default = pm.resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName
            all.firstOrNull { it.component.packageName == default }?.let { return@mapIndexedNotNull it }
            // No single default: prefer the built-in (system) handler over third-party apps.
            val handlers = pm.queryIntentActivities(intent, 0).map { it.activityInfo }
            val system = handlers.filter {
                (it.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            }.map { it.packageName }
            val names = labels[i]
            all.firstOrNull { it.component.packageName in system && it.label.lowercase().contains(names) }
                ?: all.firstOrNull { it.component.packageName in system }
                ?: all.firstOrNull { it.label.lowercase() == names }
                ?: all.firstOrNull { it.component.packageName in handlers.map { h -> h.packageName } }
        }.distinctBy { it.component }
    }

    fun launch(context: Context, app: AppEntry) {
        if (app.work != null) {
            runCatching { context.getSystemService(LauncherApps::class.java).startMainActivity(app.component, userOf(context, app), null, null) }
            return
        }
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        // An app that was just uninstalled (the saved list shows before the phone's list returns) must not crash the launcher.
        runCatching { context.startActivity(intent) }
    }
}
