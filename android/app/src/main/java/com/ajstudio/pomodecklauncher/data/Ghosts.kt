package com.ajstudio.pomodecklauncher.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings

/**
 * Ghost apps: apps you have not opened for a while fade to a ghost in their own spot.
 * Needs Usage Access (opt-in). Without it there are no ghosts and nothing else changes.
 * All of this runs and stays on the phone.
 */
object Ghosts {
    const val GHOST_AFTER_DAYS = 21
    private const val DAY = 24L * 60 * 60 * 1000

    fun hasAccess(c: Context): Boolean {
        val ops = c.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun accessIntent(c: Context): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + c.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** packageName -> last time used (0 = not in the last 60 days). Only ghost-worthy apps. */
    fun find(c: Context, apps: List<AppEntry>): Map<String, Long> {
        if (!hasAccess(c)) return emptyMap()
        val now = System.currentTimeMillis()
        val usm = c.getSystemService(UsageStatsManager::class.java)
        val stats = usm.queryAndAggregateUsageStats(now - 60 * DAY, now)
        val kept = keptSet(c)
        val pm = c.packageManager
        val cutoff = now - GHOST_AFTER_DAYS * DAY
        val out = HashMap<String, Long>()
        for (app in apps) {
            val pkg = app.component.packageName
            if (pkg in kept) continue
            // A newly installed app is not a ghost just because it has no history yet.
            val installed = runCatching { pm.getPackageInfo(pkg, 0).firstInstallTime }.getOrDefault(0L)
            if (installed > cutoff) continue
            val last = stats[pkg]?.lastTimeUsed ?: 0L
            if (last < cutoff) out[pkg] = last
        }
        return out
    }

    /** "Bring back": the user wants this app solid even if it stays unused. */
    fun keep(c: Context, pkg: String) {
        prefs(c).edit().putStringSet("kept", keptSet(c) + pkg).apply()
    }

    /** Part of "delete everything": forget which apps were kept solid. */
    fun forgetKept(c: Context) = prefs(c).edit().remove("kept").apply()

    fun uninstallIntent(pkg: String): Intent =
        Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun offerDismissed(c: Context) = prefs(c).getBoolean("offer_dismissed", false)
    fun dismissOffer(c: Context) = prefs(c).edit().putBoolean("offer_dismissed", true).apply()

    private fun keptSet(c: Context): Set<String> = prefs(c).getStringSet("kept", emptySet()) ?: emptySet()
    private fun prefs(c: Context) = c.getSharedPreferences("ghosts", Context.MODE_PRIVATE)

    /** Plain-words line for a ghost, e.g. "Shopping hasn't been opened since October." */
    fun line(label: String, lastUsed: Long): String {
        if (lastUsed == 0L) return "$label hasn't been opened in over two months."
        val month = java.text.SimpleDateFormat("MMMM", java.util.Locale.getDefault()).format(java.util.Date(lastUsed))
        val days = ((System.currentTimeMillis() - lastUsed) / DAY).toInt()
        return "$label hasn't been opened since $month, $days days ago."
    }
}
