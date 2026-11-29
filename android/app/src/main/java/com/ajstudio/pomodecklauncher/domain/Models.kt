package com.ajstudio.pomodecklauncher.domain

import java.time.LocalDate

/**
 * Pure Kotlin domain. Nothing in this package imports Android, so all of it runs in JVM
 * unit tests. All of it runs on the phone; none of it is sent anywhere.
 */

enum class EventType { FOREGROUND, BACKGROUND, SCREEN_OFF }

/** One raw usage event. For SCREEN_OFF the package is [ANY]. */
data class UsageEvent(val pkg: String, val type: EventType, val ts: Long) {
    companion object { const val ANY = "*" }
}

/** A stretch of time one app was on screen. */
data class Session(val pkg: String, val start: Long, val end: Long) {
    val durationMs: Long get() = end - start
}

/** Totals for one app on one calendar day. */
data class AppDay(
    val day: LocalDate,
    val pkg: String,
    val foregroundMs: Long,
    val opens: Int,
    /** Opens shorter than [Analytics.CHECK_MS]: the "just checking" habit. */
    val checks: Int,
)

/** How an app relates to the user's goals. */
enum class AppRole { FOCUS, DISTRACTION, ESSENTIAL, NEUTRAL }

/** Result of one haunted-app tap sequence. */
data class Dodge(val pkg: String, val ts: Long, val openedAnyway: Boolean)

enum class InsightKind {
    CHECKING_HABIT,
    PEAK_DISTRACTION,
    LATE_NIGHT,
    FOCUS_PROGRESS,
    HAUNT_WORKING,
    GHOSTS_WAITING,
}

/** Something an agent noticed, with the facts behind it. [text] is plain words for Pomo. */
data class Insight(
    val kind: InsightKind,
    val pkg: String?,
    /** 0..1, higher shows first. */
    val score: Double,
    val text: String,
    /** Optional one-tap follow-up the UI can offer. */
    val action: SuggestedAction? = null,
    val facts: Map<String, String> = emptyMap(),
) {
    /** Same kind about the same app counts as the same insight for cooldowns. */
    val key: String get() = kind.name + ":" + (pkg ?: "")
}

sealed class SuggestedAction {
    data class Haunt(val pkg: String) : SuggestedAction()
    data class SetWindDown(val hour: Int) : SuggestedAction()
    object ShowGhosts : SuggestedAction()
}
