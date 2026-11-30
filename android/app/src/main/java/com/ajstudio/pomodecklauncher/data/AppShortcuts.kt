package com.ajstudio.pomodecklauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Process
import android.provider.Settings
import com.ajstudio.pomodecklauncher.domain.ShortcutRef

/** Platform calls behind the long-press "More" step. Shortcuts need PomoDeck to be the phone's home app. */
object AppShortcuts {
    /** Call off the main thread. Empty when we are not the home app (Android then refuses) or the app has none. */
    fun list(c: Context, pkg: String): List<ShortcutRef> = try {
        val la = c.getSystemService(LauncherApps::class.java)
        val q = LauncherApps.ShortcutQuery().setPackage(pkg).setQueryFlags(
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
        la.getShortcuts(q, Process.myUserHandle()).orEmpty()
            .filter { it.isEnabled }
            .map { ShortcutRef(it.id, (it.shortLabel ?: it.longLabel ?: "").toString()) }
    } catch (_: SecurityException) { emptyList() } catch (_: RuntimeException) { emptyList() }

    fun start(c: Context, pkg: String, id: String): Boolean = try {
        c.getSystemService(LauncherApps::class.java).startShortcut(pkg, id, null, null, Process.myUserHandle()); true
    } catch (_: SecurityException) { false } catch (_: RuntimeException) { false }

    fun isSystem(c: Context, pkg: String): Boolean = try {
        val f = c.packageManager.getApplicationInfo(pkg, 0).flags
        (f and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
    } catch (_: Exception) { true }

    fun infoIntent(pkg: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
