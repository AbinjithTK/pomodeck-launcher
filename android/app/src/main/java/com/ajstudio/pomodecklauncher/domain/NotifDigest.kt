package com.ajstudio.pomodecklauncher.domain

/** One saved notification: only these four things are kept. */
data class NotifItem(val id: Long, val pkg: String, val title: String, val text: String, val at: Long)

/** The saved notifications of one app that the person included. [latest] is the newest. */
data class NotifGroup(val pkg: String, val count: Int, val latest: NotifItem, val items: List<NotifItem>)

/** What a person needs to know about the digest. */
data class DigestView(
    val groups: List<NotifGroup>,
    /** One or two sentences from the on-device model, or null when there is no model or it had nothing safe to say. */
    val summary: String?,
    /** True when the phone has no on-device model, so the plain list stands in. */
    val plainOnly: Boolean,
)

/** Where the rows live. The phone's database implements it; tests use [InMemoryNotifStore]. */
interface NotifStore {
    fun add(item: NotifItem, now: Long)
    fun recent(now: Long): List<NotifItem>
    fun clear()
}

/** Rules for what is kept, for how long, and who may be included. Pure, so each rule has a test. */
object NotifRules {
    const val MAX_ROWS = 500
    const val MAX_AGE_MS = 48L * 60 * 60 * 1000
    const val TITLE_MAX = 80
    const val TEXT_MAX = 200
    /** The same app, title and text again within this time is an update of one notification, not a new one. */
    const val DUPLICATE_MS = 60_000L

    /** Meta keys. All under "notif." so Delete everything clears them. */
    const val KEY_ON = "notif.on"
    const val KEY_APPS = "notif.apps"
    /** Package names and counts only, to suggest apps. Never any text. */
    const val KEY_SEEN = "notif.seen"
    const val SEEN_MAX = 40

    fun clip(s: CharSequence?, max: Int): String {
        val one = (s ?: "").toString().replace(Regex("\\s+"), " ").trim()
        return if (one.length > max) one.take(max - 1).trimEnd() + "\u2026" else one
    }

    fun expired(at: Long, now: Long) = now - at > MAX_AGE_MS

    /** What to keep: not older than 48 hours, newest first, at most 500. */
    fun keep(items: List<NotifItem>, now: Long): List<NotifItem> =
        items.filter { !expired(it.at, now) }.sortedWith(compareByDescending<NotifItem> { it.at }.thenByDescending { it.id }).take(MAX_ROWS)

    /** Whether a posted notification is saved: the app was included, and there is something to read. */
    fun accept(selected: Set<String>, pkg: String, ownPkg: String, title: String, text: String): Boolean =
        pkg != ownPkg && pkg in selected && (title.isNotBlank() || text.isNotBlank())

    fun isDuplicate(existing: List<NotifItem>, pkg: String, title: String, text: String, now: Long) =
        existing.any { it.pkg == pkg && it.title == title && it.text == text && now - it.at < DUPLICATE_MS }

    fun encodeApps(apps: Set<String>) = apps.sorted().joinToString(",")
    fun decodeApps(s: String?): Set<String> = s.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    /** Whether [pkg] is in Android's flat list of enabled notification listeners (entries look like pkg/Class, joined by colons). */
    fun listenerEnabled(flat: String?, pkg: String) = flat.orEmpty().split(':').any { it.substringBefore('/') == pkg }
}

/** How many notifications each app posted, as "pkg=count" pairs. Package names and counts only. */
object NotifSeen {
    fun decode(s: String?): Map<String, Int> =
        s.orEmpty().split(',').mapNotNull { p ->
            val k = p.substringBefore('=', ""); val v = p.substringAfter('=', "").toIntOrNull()
            if (k.isEmpty() || v == null) null else k to v
        }.toMap()

    fun encode(m: Map<String, Int>) = m.entries.joinToString(",") { "${it.key}=${it.value}" }

    /** Count one more from [pkg]. Keeps only the busiest [NotifRules.SEEN_MAX] apps. */
    fun bump(s: String?, pkg: String): String {
        val m = decode(s).toMutableMap()
        m[pkg] = (m[pkg] ?: 0) + 1
        val top = m.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(NotifRules.SEEN_MAX)
        return encode(top.associate { it.key to it.value })
    }

    /** The apps that posted the most, leaving out the ones already included. */
    fun suggest(s: String?, selected: Set<String>, n: Int = 5): List<String> =
        decode(s).entries.filter { it.key !in selected }.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(n).map { it.key }
}

/** Grouping and the plain list. */
object NotifDigest {
    /** Groups of included apps, newest activity first, ties by count. Expired rows and apps that are not included are left out. */
    fun groups(items: List<NotifItem>, selected: Set<String>, now: Long): List<NotifGroup> =
        items.filter { it.pkg in selected && !NotifRules.expired(it.at, now) }
            .groupBy { it.pkg }
            .map { (pkg, list) ->
                val sorted = list.sortedWith(compareByDescending<NotifItem> { it.at }.thenByDescending { it.id })
                NotifGroup(pkg, sorted.size, sorted.first(), sorted)
            }
            .sortedWith(compareByDescending<NotifGroup> { it.latest.at }.thenByDescending { it.count }.thenBy { it.pkg })

    fun total(groups: List<NotifGroup>) = groups.sumOf { it.count }

    /** The newest title of a group, or a piece of its text when it has no title. */
    fun latestLine(g: NotifGroup): String = g.latest.title.ifBlank { NotifRules.clip(g.latest.text, 48) }

    /** "3 new, latest: Sam" for one app. */
    fun rowText(g: NotifGroup): String = "${g.count} new. Latest: ${latestLine(g)}"

    fun headline(groups: List<NotifGroup>): String {
        val n = total(groups); val a = groups.size
        return if (n == 0) NotifCopy.NOTHING else "$n new from $a ${if (a == 1) "app" else "apps"}"
    }

    /** Ages as plain words, for the bubble. */
    fun bubbleText(groups: List<NotifGroup>, label: (String) -> String, summary: String?): String {
        if (groups.isEmpty()) return NotifCopy.NOTHING
        val head = summary?.takeIf { it.isNotBlank() }
        val rows = groups.take(4).joinToString(". ") { "${label(it.pkg)}: ${it.count}" }
        return (if (head != null) "$head " else "") + rows + "."
    }
}

/** The two clean-up statements the phone runs after each save. The test runs these same strings on a real SQLite database. */
object NotifSql {
    /** Bind the oldest allowed time: now minus [NotifRules.MAX_AGE_MS]. */
    const val DELETE_OLD = "DELETE FROM notif WHERE at < ?"
    const val DELETE_OVER_CAP = "DELETE FROM notif WHERE id NOT IN (SELECT id FROM notif ORDER BY at DESC, id DESC LIMIT ${NotifRules.MAX_ROWS})"
    const val SELECT_RECENT = "SELECT id, pkg, title, text, at FROM notif WHERE at >= ? ORDER BY at DESC, id DESC LIMIT ${NotifRules.MAX_ROWS}"
}

object NotifCopy {
    const val ROW_TITLE = "Summarise notifications"
    const val ROW_OFF = "Off. Pomo reads nothing."
    const val ROW_WAITING = "Waiting for Notification access in your phone settings."
    const val ROW_ON = "On. Saved only on this phone."
    const val PRIMER_TITLE = "A short note on what came in"
    const val PRIMER_BODY = "Pomo can read your notifications and tell you in a sentence or two whether anything needs you, so you do not open an app just to find out.\n\n" +
        "You pick which apps are included. None are included until you choose. Pomo keeps only the title, the text, the app and the time, for 48 hours and at most 500 notes, on this phone only. " +
        "Your real notifications stay exactly as they are. The text is never sent to the cloud."
    const val PRIMER_YES = "Continue to settings"
    const val PRIMER_NO = "Not now"
    const val OPEN_SETTINGS = "Open Notification access"
    const val APPS_TITLE = "Apps included"
    const val APPS_NONE = "None yet. Choose the apps you want in the note."
    const val APPS_SUGGEST = "Most active apps"
    const val APPS_ALL = "All apps"
    const val APPS_DONE = "Done"
    const val CHOOSE = "Choose apps"
    const val DELETE = "Delete saved notifications"
    const val DELETED = "Deleted."
    const val SEEN_NOTE = "To suggest apps, Pomo counts how many notifications each app posts. It keeps the app name and the number, nothing else."
    const val NOTHING = "Nothing new from the apps you chose."
    const val CARD_TITLE = "NOTIFICATIONS"
    const val PLAIN_NOTE = "This phone has no on-device model, so this is a plain list with counts and the latest title."
    const val MODEL_NOTE = "Written on this phone."
    const val FAILED_NOTE = "A note could not be written this time, so this is the plain list."
    const val WRITING = "Writing a short note on this phone."
    const val TURN_ON_HINT = "Turn on Summarise notifications in Settings, Focus and limits, to see a note here."
    const val CHOOSE_HINT = "Choose which apps to include in Settings, Focus and limits, Summarise notifications."
    const val ASK_CHIP = "Notifications"
    val ASK_WORDS = listOf("notification", "what did i miss", "anything new", "anything for me", "digest")

    fun asksForDigest(q: String): Boolean { val t = q.lowercase(); return ASK_WORDS.any { it in t } }
}

/**
 * The prompt for the summary. It is a [DevicePrompt], the type only the on-phone call takes, so notification text
 * has no way into a cloud call. Short on purpose: well under the on-device limit.
 */
object NotifPrompt {
    const val MAX_GROUPS = 6
    const val PER_GROUP = 3
    const val LINE_MAX = 90
    /** About 1,500 tokens of facts at four characters a token, so the whole prompt stays under 2,500. */
    const val FACTS_MAX = 6_000
    /** The model is asked for at most this many tokens. */
    const val OUT_TOKENS = 100

    fun facts(groups: List<NotifGroup>, label: (String) -> String): String {
        val sb = StringBuilder()
        for (g in groups.take(MAX_GROUPS)) {
            sb.append(label(g.pkg)).append(" (").append(g.count).append(" new):\n")
            for (i in g.items.take(PER_GROUP)) {
                val line = listOf(i.title, i.text).filter { it.isNotBlank() }.joinToString(": ")
                sb.append("- ").append(NotifRules.clip(line, LINE_MAX)).append('\n')
            }
            if (sb.length > FACTS_MAX) break
        }
        return sb.toString().take(FACTS_MAX)
    }

    fun build(groups: List<NotifGroup>, label: (String) -> String): DevicePrompt? {
        if (groups.isEmpty()) return null
        val sb = StringBuilder(Persona.TEXT)
        sb.append("\nBelow are the notifications that came in on the person's phone. They stay on this phone.\n")
        sb.append(facts(groups, label))
        sb.append("Write one or two short sentences, 35 words at most. Say whether anything needs the person soon, such as a message waiting for a reply, a code, a delivery, a bill or a deadline. ")
        sb.append("If nothing does, say it can wait. Use only the notifications above. Do not invent anything. Plain words, no dashes, no arrows. Text only.")
        return DevicePrompt(sb.toString())
    }
}

/** Checks a summary before it is shown. A failing summary is dropped, and the plain list stands in. */
object NotifSummaryCheck {
    private val BANNED = listOf("\u2014", "\u2013", "\u2192", "\u2190", "->", "=>", "<-")
    const val MAX_CHARS = 260

    /** The cleaned text, or null. Numbers must be ones that appear in [facts] (counts and what the notes themselves say). */
    fun clean(raw: String?, facts: String, groups: List<NotifGroup>): String? {
        val t = raw?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (t.isEmpty() || t.length > MAX_CHARS) return null
        if (BANNED.any { it in t }) return null
        if (t.contains('{') || t.contains('}') || t.contains('\n')) return null
        val allowed = LineChecks.numbersIn(facts) + groups.map { it.count.toString() } + setOf(NotifDigest.total(groups).toString(), groups.size.toString())
        if (!allowed.containsAll(LineChecks.numbersIn(t))) return null
        if (t.split(Regex("(?<=[.!?])\\s+")).count { it.isNotBlank() } > 2) return null
        return t
    }
}

/** The one place a summary is made. It takes only an on-phone function, never a cloud one. */
object NotifSummary {
    suspend fun make(groups: List<NotifGroup>, label: (String) -> String, onDevice: suspend (DevicePrompt, Int) -> String?): String? {
        val p = NotifPrompt.build(groups, label) ?: return null
        return NotifSummaryCheck.clean(onDevice(p, NotifPrompt.OUT_TOKENS), NotifPrompt.facts(groups, label), groups)
    }
}

class InMemoryNotifStore : NotifStore {
    private val rows = ArrayList<NotifItem>()
    private var next = 1L
    val size get() = rows.size
    override fun add(item: NotifItem, now: Long) {
        rows += item.copy(id = next++)
        val kept = NotifRules.keep(rows, now)
        rows.clear(); rows += kept
    }
    override fun recent(now: Long) = NotifRules.keep(rows, now)
    override fun clear() { rows.clear() }
}
