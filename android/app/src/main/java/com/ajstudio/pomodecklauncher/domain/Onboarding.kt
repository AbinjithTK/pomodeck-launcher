package com.ajstudio.pomodecklauncher.domain

/** The nine first-run screens, in order. */
enum class ObStep { HELLO, NAME, HELP, LOOK, APPS, ANSWER, HAUNT, ASK, HOME }

/** A permission the person can be asked about on the Ask first screen. [id] is the suffix of the `ob.skip.` key. */
enum class Primer(val id: String) { HOME("home"), USAGE("usage"), OVERLAY("overlay"), NOTIF("notif"), MIC("mic") }

/** Pomo's lines in onboarding. Each one is written by the on-phone model, with a plain fallback only when no model can run. */
enum class ObLine { NAME, GOALS, ANSWER, HAUNT, HOME }

/** One thing Pomo can help with, picked on screen 3. [mood] is the face while it is the last one tapped. */
data class ObGoal(val id: String, val label: String, val sub: String, val phrase: String, val mood: Mood)

data class ChecklistState(
    val nameSet: Boolean, val appsChosen: Boolean, val answered: Boolean,
    val hauntedCount: Int, val limitsCount: Int, val homeSkipped: Boolean, val homeHeld: Boolean,
)

data class CheckItem(val id: String, val label: String, val done: Boolean)

/** Pure rules of the first-run flow (docs/design/v15-onboarding.md, section 8). No Android types. */
object Onboarding {
    const val VERSION = 1
    const val DONE = "ob.done"
    const val VERSION_KEY = "ob.version"
    const val STEP = "ob.step"
    const val REACHED = "ob.reached"
    const val STARTED = "ob.started"
    const val NAME = "ob.pomo_name"
    const val GOALS = "ob.goals"
    const val FAV_PKGS = "ob.fav_pkgs"
    const val FAV_SKIP = "ob.fav_skip"
    const val ANSWERED = "ob.answered"
    const val HAUNT_SEEN = "ob.haunt_seen"
    const val SKIP_PREFIX = "ob.skip."
    const val CHECKLIST_HIDDEN = "ob.checklist_hidden"
    const val ERRORS = "ob.errors"
    const val DEFAULT_NAME = "Pomo"
    const val MAX_NAME = 16
    const val MAX_HOME_APPS = 24
    const val MAX_LINE = 160

    /** Show on launch? False for anyone with an existing set-up, unless a replay was asked for. */
    fun shouldShow(meta: (String) -> String?, hasEvents: Boolean, hasTasksOrWidgets: Boolean, replay: Boolean): Boolean {
        if (replay) return true
        return meta(DONE) == null && meta("layout.fav_seeded") != "1" && meta("home.asked") == null && !hasEvents && !hasTasksOrWidgets
    }

    /** Which steps exist for this person. HAUNT needs three apps to chase between; ASK needs a primer to show. */
    fun steps(goals: Set<String>, appCount: Int, primers: List<Primer>): List<ObStep> =
        ObStep.values().filter { !(it == ObStep.HAUNT && appCount < 3) && !(it == ObStep.ASK && primers.isEmpty()) }

    fun next(cur: ObStep, steps: List<ObStep>): ObStep? = steps.firstOrNull { it.ordinal > cur.ordinal }
    fun prev(cur: ObStep, steps: List<ObStep>): ObStep? = steps.lastOrNull { it.ordinal < cur.ordinal }

    /** A dot is tappable only when its step exists and is at or before the furthest one reached. */
    fun canJump(to: ObStep, reached: ObStep, steps: List<ObStep>): Boolean = to in steps && to.ordinal <= reached.ordinal

    fun reached(old: ObStep, now: ObStep): ObStep = if (now.ordinal > old.ordinal) now else old

    /** The primers to show, in order, from real state and the goals. */
    fun primers(
        goals: Set<String>, isHome: Boolean, hasUsage: Boolean, hasOverlay: Boolean,
        hasNotif: Boolean, sdk: Int, hasMic: Boolean, skipped: Set<String>,
    ): List<Primer> = buildList {
        if (!isHome) add(Primer.HOME)
        if (!hasUsage && goals.any { it == "time" || it == "scroll" || it == "focus" }) add(Primer.USAGE)
        if (!hasOverlay) add(Primer.OVERLAY)
        if (sdk >= NotifyPolicy.ANDROID_13 && !hasNotif && goals.any { it == "tasks" || it == "focus" || it == "sleep" }) add(Primer.NOTIF)
        if (!hasMic && goals.any { it == "tasks" || it == "find" }) add(Primer.MIC)
    }.filter { it.id !in skipped }

    /** Trim, collapse spaces, letters and - and ' only, at most 16. Empty or no letter left gives Pomo. */
    fun cleanName(raw: String): String {
        val kept = raw.filter { it.isLetter() || it == ' ' || it == '-' || it == '\'' || it == '\u2019' }
        val one = kept.replace(Regex("\\s+"), " ").trim().take(MAX_NAME).trim()
        return if (one.none { it.isLetter() }) DEFAULT_NAME else one
    }

    /** Add [add] unless it is already there or [limit] is reached. Order is kept. */
    fun pickLimit(selected: List<String>, add: String, limit: Int = MAX_HOME_APPS): List<String> =
        if (add in selected || selected.size >= limit) selected else selected + add

    fun fallbackLine(kind: ObLine, name: String, goal: String? = null): String = when (kind) {
        ObLine.NAME -> if (name == DEFAULT_NAME || name.isBlank()) "Nice to meet you." else "Nice to meet you, $name."
        ObLine.GOALS -> "Got it. I will keep that in mind."
        ObLine.HAUNT -> "Told you."
        ObLine.HOME -> "This is your home. Ask me anything, or just use it."
        ObLine.ANSWER -> OnboardingCopy.answerFallback(goal)
    }

    private val BANNED = listOf("\u2014", "\u2013", "\u2192", "\u2190", "->", "=>", "<-")
    private val BRANDS = listOf("google", "gemini", "firebase", "chatgpt", "openai", "instagram", "whatsapp", "youtube", "tiktok", "facebook", "snapchat", "netflix", "twitter", "samsung", "xiaomi", "redmi", "android")
    private val CLAIM = Regex("\\b(you have|you are suffering|you suffer|diagnos\\w*|you need medication)\\b|\\b(i am|i'm) (a |an )?(human|doctor|therapist)\\b", RegexOption.IGNORE_CASE)

    private fun hasEmoji(s: String) = s.codePoints().anyMatch { it >= 0x1F000 || it in 0x2600..0x27BF || it in 0x2B00..0x2BFF || it == 0xFE0F }

    /** Two sentences at most, then the checks. Null means reject (empty, over 160, dash, arrow, brand, emoji, medical claim). */
    fun cleanLine(raw: String?): String? {
        val t0 = raw?.trim()?.trim('"', '\u201C', '\u201D')?.replace(Regex("\\s*\\n+\\s*"), " ")?.replace(Regex(" {2,}"), " ")?.trim().orEmpty()
        if (t0.isEmpty()) return null
        val t = t0.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }.take(2).joinToString(" ")
        if (t.length < 4 || t.length > MAX_LINE) return null
        if (BANNED.any { t.contains(it) } || hasEmoji(t) || CLAIM.containsMatchIn(t)) return null
        val lower = t.lowercase()
        if (BRANDS.any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(lower) }) return null
        return t
    }

    /** The face for the goals in tap order: the last one tapped wins, none gives CALM. */
    fun moodFor(tapOrder: List<String>): Mood =
        tapOrder.lastOrNull()?.let { id -> OnboardingCopy.GOALS.firstOrNull { it.id == id }?.mood } ?: Mood.CALM

    /** Goals in the fixed order of the tiles, not tap order. */
    fun storeGoals(selected: Collection<String>): List<String> = OnboardingCopy.GOALS.map { it.id }.filter { it in selected }

    fun checklist(s: ChecklistState): List<CheckItem> = buildList {
        add(CheckItem("apps", OnboardingCopy.CHECK_APPS, s.appsChosen))
        add(CheckItem("name", OnboardingCopy.CHECK_NAME, s.nameSet))
        add(CheckItem("ask", OnboardingCopy.CHECK_ASK, s.answered))
        add(CheckItem("haunt", OnboardingCopy.CHECK_HAUNT, s.hauntedCount > 0))
        add(CheckItem("limit", OnboardingCopy.CHECK_LIMIT, s.limitsCount > 0))
        if (s.homeSkipped) add(CheckItem("home", OnboardingCopy.CHECK_HOME, s.homeHeld))
    }

    /** Where to resume after the process died. A bad value gives HELLO; a step that no longer exists gives the nearest earlier one. */
    fun resumeStep(meta: (String) -> String?, steps: List<ObStep>): ObStep {
        val n = meta(STEP)?.toIntOrNull()?.takeIf { it in 1..ObStep.values().size } ?: return ObStep.HELLO
        val s = ObStep.values()[n - 1]
        if (s in steps) return s
        return steps.lastOrNull { it.ordinal < s.ordinal } ?: steps.firstOrNull() ?: ObStep.HELLO
    }
}

/** A chosen line and where it came from. [model] is true only when the on-phone model wrote it. */
data class Picked(val text: String, val model: Boolean)

/** The decision "model line or plain fallback", as a pure function, and the rule that a shown line is never swapped. */
object OnboardingLine {
    fun pick(modelAvailable: Boolean, reply: String?, error: Boolean, timedOut: Boolean, fallback: String): Picked {
        if (!modelAvailable || error || timedOut) return Picked(fallback, false)
        val clean = Onboarding.cleanLine(reply) ?: return Picked(fallback, false)
        return Picked(clean, true)
    }

    /** A line that is already on screen stays. A late arrival is dropped. */
    fun keepShown(shown: String?, late: String): String = shown ?: late
}

/** The prompt for one onboarding line. It holds the Pomo voice, the Pomo name and the goal phrases, and nothing else. */
object OnboardingPrompt {
    const val MAX_OUT_TOKENS = 256

    fun build(kind: ObLine, name: String, goals: List<String>, ask: String = ""): DevicePrompt {
        val phrases = goals.mapNotNull { id -> OnboardingCopy.GOALS.firstOrNull { it.id == id }?.phrase }
        val sb = StringBuilder(Persona.TEXT)
        sb.append("\nThe person calls you ").append(Onboarding.cleanName(name)).append(".\n")
        if (phrases.isNotEmpty()) sb.append("They would like help with: ").append(phrases.joinToString(", ")).append(".\n")
        sb.append("Moment: ").append(
            when (kind) {
                ObLine.NAME -> "the person just chose your name; react to it with one warm, playful line"
                ObLine.GOALS -> "the person just chose what they want help with; say you will keep it in mind"
                ObLine.ANSWER -> "the person tapped this request in the first-run setup: \"${ask.take(80)}\"; answer it"
                ObLine.HAUNT -> "the person just chased an icon that ran away from their finger; say it with a smile"
                ObLine.HOME -> "setup is done and their home screen is ready; welcome them and say what you can help with"
            },
        ).append(".\n")
        sb.append("Write at most two short sentences. Ask, never order. Plain words, no dashes, no arrows, no emoji. Text only.")
        return DevicePrompt(sb.toString())
    }
}

/** Pure chase physics for the haunt demo. Offsets are visual only; the grid order is never touched. */
object HauntChase {
    const val MAX_MOVERS = 4
    /** The touch must land within this many icon widths of the ringed icon to start a chase. */
    const val TRIGGER = 1.0f
    const val RUN_ICONS = 2.6f
    const val PUSH = 1f / 3f

    data class P(val x: Float, val y: Float)

    /**
     * [icons] are the icon centres, [ringed] is the haunted one, [touch] the finger. Returns offsets per index: the ringed icon runs
     * away from the finger and stays inside the stage, up to three neighbours near its path get pushed about a third of an icon.
     * An empty map means nothing moves (touch too far, or nothing to chase).
     */
    fun run(icons: List<P>, ringed: Int, touch: P, size: Float, stageW: Float, stageH: Float): Map<Int, P> {
        if (ringed !in icons.indices || size <= 0f) return emptyMap()
        val c = icons[ringed]
        val dx = c.x - touch.x; val dy = c.y - touch.y
        val d = kotlin.math.sqrt(dx * dx + dy * dy)
        if (d > size * TRIGGER) return emptyMap()
        val (ux, uy) = if (d < 1e-3f) 1f to 0f else dx / d to dy / d
        val half = size / 2f
        val tx = (c.x + ux * size * RUN_ICONS).coerceIn(half, (stageW - half).coerceAtLeast(half))
        val ty = (c.y + uy * size * RUN_ICONS).coerceIn(half, (stageH - half).coerceAtLeast(half))
        val out = LinkedHashMap<Int, P>()
        out[ringed] = P(tx - c.x, ty - c.y)
        // Neighbours close to the line from the start to the end are shoved sideways, nearest the start first.
        val sx = tx - c.x; val sy = ty - c.y
        val len2 = sx * sx + sy * sy
        icons.indices.filter { it != ringed }.mapNotNull { i ->
            val p = icons[i]
            val t = if (len2 < 1e-3f) 0f else (((p.x - c.x) * sx + (p.y - c.y) * sy) / len2).coerceIn(0f, 1f)
            val qx = c.x + sx * t; val qy = c.y + sy * t
            val ox = p.x - qx; val oy = p.y - qy
            val dist = kotlin.math.sqrt(ox * ox + oy * oy)
            if (dist <= size * 1.1f) Triple(i, t, P(ox, oy)) else null
        }.sortedBy { it.second }.take(MAX_MOVERS - 1).forEach { (i, _, o) ->
            val l = kotlin.math.sqrt(o.x * o.x + o.y * o.y)
            val (nx, ny) = if (l < 1e-3f) 0f to 1f else o.x / l to o.y / l
            val p = icons[i]
            val px = (p.x + nx * size * PUSH).coerceIn(half, (stageW - half).coerceAtLeast(half))
            val py = (p.y + ny * size * PUSH).coerceIn(half, (stageH - half).coerceAtLeast(half))
            out[i] = P(px - p.x, py - p.y)
        }
        return out
    }
}
