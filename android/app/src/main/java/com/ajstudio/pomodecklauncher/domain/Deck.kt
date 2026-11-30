package com.ajstudio.pomodecklauncher.domain

/** One line in the Memory page. [editable] is false for learned items: those can only be forgotten. */
data class MemRow(val id: Long, val text: String, val source: String, val editable: Boolean)
data class MemGroup(val title: String, val rows: List<MemRow>)

/** "What I remember": the memory table in plain words, grouped. */
object MemoryView {
    const val TOLD = "you told me"
    const val LEARNED = "learned from your week"

    private fun topic(key: String): String? = when (key) {
        Learning.HAUNT_OFFER -> "offers to haunt an app"
        else -> key.removePrefix("insight:").takeIf { key.startsWith("insight:") }?.let {
            when (it) {
                InsightKind.CHECKING_HABIT.name -> "notes about quick checking"
                InsightKind.PEAK_DISTRACTION.name -> "notes about your busiest distraction time"
                InsightKind.LATE_NIGHT.name -> "late night notes"
                InsightKind.FOCUS_PROGRESS.name -> "notes about your focus"
                InsightKind.HAUNT_WORKING.name -> "notes about haunting"
                InsightKind.GHOSTS_WAITING.name -> "notes about unused apps"
                else -> null
            }
        }
    }

    fun worksText(m: MemoryItem): String {
        val t = topic(m.text) ?: m.text
        return if (m.weight >= 0) "You like $t" else "You skip $t"
    }

    fun groups(items: List<MemoryItem>): List<MemGroup> {
        fun row(m: MemoryItem) = MemRow(
            m.id, if (m.kind == MemKind.WORKS) worksText(m) else m.text,
            if (m.source == MemSource.TOLD) TOLD else LEARNED, editable = m.source == MemSource.TOLD && m.kind != MemKind.WORKS,
        )
        val sorted = items.sortedByDescending { it.updated }
        return listOf(
            MemGroup("About you", sorted.filter { it.kind == MemKind.FACT || it.kind == MemKind.NOTE }.map(::row)),
            MemGroup("Your goals", sorted.filter { it.kind == MemKind.GOAL }.map(::row)),
            MemGroup("What works", sorted.filter { it.kind == MemKind.WORKS }.map(::row)),
        )
    }
}

/** Real counts of what is stored on this phone. */
data class DataCounts(val memories: Int, val events: Int, val insights: Int, val dodges: Int, val haunted: Int, val helpers: Int) {
    val total get() = memories + events + insights + dodges + haunted + helpers

    companion object {
        fun of(mem: MemoryStore, usage: UsageStore, helpers: HelperStore) = DataCounts(
            memories = mem.all().size,
            events = usage.events(0, Long.MAX_VALUE).size,
            insights = usage.latestInsights(Int.MAX_VALUE).size,
            dodges = usage.dodges(0, Long.MAX_VALUE).size,
            haunted = usage.haunted().size,
            helpers = helpers.helpers().size,
        )
    }
}

/** The Privacy page words. Plain, and true to what the code does. */
object PrivacyCopy {
    val onPhone = listOf(
        "Which apps you open and for how long",
        "Your notes and what you ask Pomo to remember",
        "What you type into the ask box, unless you tap Send on a question or turn on cloud for a chat",
        "Your chats with Pomo and your app limits",
        "Your helpers, your look settings and your haunted apps",
        "Your Pomo name and your answers in setup",
        "Titles and text of notifications from apps you pick, only if you turn the notification note on. Never sent to the cloud.",
    )
    const val CLOUD = "Your goal text, when Pomo writes a line for the home screen. A typed question only when you tap Send on that one question. " +
        "In a chat with the cloud switch on, each message you type and up to two of your earlier typed lines go too. That switch is per chat and starts off. " +
        "Working on steps send your goal and the step wording. Check-ins never send anything. Never your notes or your app list. " +
        "Your usage stays here unless you turn on the usage summary switch below. When it is on, and only on a phone with no on-device model, " +
        "a short summary goes with a home line or an answer: today's total, a usual day, late night time, your top three apps, quick checks and pickups. " +
        "Never raw events, never minute-by-minute logs. Turn it off and nothing more is sent. You can see the exact text first."
    /** Widgets, connections, keys and tool servers. Plain, and true to what the code does. */
    val widgetLines = listOf(
        "A widget idea goes to the cloud only after you tap Send on the sheet that shows the exact words. Your entries, keys and usage are not in it.",
        "A connection sends requests only to the one web address you gave it. What it returns is used on this phone.",
        "Keys you paste are kept on this phone and are never put in a backup file or sent to the cloud.",
        "A tool server you connect can see what a widget asks it for. A tool that might change things asks you first.",
    )
    const val DELETE_WARNING = "This removes memories, usage history, insights, dodges, haunted apps, helpers, tasks, chats, app limits, hidden apps, launch counts, side panel settings, widgets, connections, keys, saved notifications and tidy history from this phone. It cannot be undone."

    fun countLines(c: DataCounts): List<Pair<String, Int>> = listOf(
        "Memories" to c.memories, "Usage events" to c.events, "Insights" to c.insights,
        "Dodges" to c.dodges, "Haunted apps" to c.haunted, "Helpers" to c.helpers,
    )
}

/** Stop haunting one app. Only that app's haunt and ghost spot go; the others stay. */
object HauntStop {
    fun one(pkg: String, usage: UsageStore, spots: HauntSpotStore) { usage.setHaunted(pkg, false); spots.clearSpot(pkg) }
}

/** "Delete everything on this phone". */
object DeleteAll {
    /** Every meta prefix wiped by Delete everything. A slice that adds a meta family adds its prefix here. */
    val META_PREFIXES = listOf("launch.", "peek.", "live.", "ob.", "w.", "chat.", "tidy.", "haunt.", "notif.", "pomo.")

    fun run(mem: MemoryStore, usage: UsageStore, helpers: HelperStore, tasks: TaskStore, layout: com.ajstudio.pomodecklauncher.data.LayoutStorage? = null) {
        mem.clearAll()
        META_PREFIXES.forEach { usage.clearMeta(it) }
        layout?.layoutRemove(com.ajstudio.pomodecklauncher.data.LayoutStore.HIDDEN)
        usage.wipe()
        helpers.clearHelpers()
        tasks.clearTasks()
    }
}

/** The "Let Pomo learn from my week" switch. Off means nothing new is learned and nothing learned is used. */
object LearnSwitch {
    const val KEY = "learn.enabled"
    fun isOn(meta: (String) -> String?) = meta(KEY) != "0"
    fun record(on: Boolean, store: MemoryStore, key: String, accepted: Boolean, now: Long) {
        if (on) Learning.record(store, key, accepted, now)
    }
}
