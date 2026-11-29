package com.ajstudio.pomodecklauncher.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/**
 * "Working on": a goal plus ordered steps. Pure Kotlin; the phone side (database, WorkManager,
 * model calls) lives in data/TaskRunner.kt and only asks this file what to do next.
 */
enum class StepKind { APP, THINK_SMALL, THINK_BIG, WAIT }
enum class StepState { PENDING, DONE, SKIPPED }
enum class TaskState { ACTIVE, PAUSED, DONE, CANCELLED }

data class NewStep(val kind: StepKind, val text: String, val arg: String = "")

data class TaskStep(
    val id: Long, val taskId: Long, val idx: Int, val kind: StepKind, val text: String, val arg: String,
    val state: StepState = StepState.PENDING,
    /** For a started wait: when it ends. 0 means not started. */
    val dueAt: Long = 0,
    val result: String? = null,
)

data class TaskItem(val id: Long, val goal: String, val state: TaskState, val created: Long, val updated: Long)

/** What the runner should do for a task right now. */
sealed class Next {
    object Finished : Next()
    /** Paused, stopped or done: nothing to do. */
    object Idle : Next()
    /** Big think: goal text to the cloud. Allowed any time. */
    data class RunBig(val step: TaskStep) : Next()
    /** Small think: on the phone, so only while home is showing. */
    data class RunSmall(val step: TaskStep) : Next()
    /** An app action. Pomo asks first; the user taps to do or skip it. */
    data class AskUser(val step: TaskStep) : Next()
    data class StartWait(val step: TaskStep) : Next()
    data class WaitUntil(val step: TaskStep, val at: Long) : Next()
    data class WaitDue(val step: TaskStep) : Next()
    /** A small think is next but home is not showing. */
    data class NeedsHome(val step: TaskStep) : Next()
}

object TaskEngine {
    fun current(steps: List<TaskStep>): TaskStep? = steps.sortedBy { it.idx }.firstOrNull { it.state == StepState.PENDING }

    /** The state machine: looks at the first pending step and says what to do. */
    fun next(task: TaskItem, steps: List<TaskStep>, homeShowing: Boolean, now: Long): Next {
        if (task.state == TaskState.PAUSED || task.state == TaskState.CANCELLED || task.state == TaskState.DONE) return Next.Idle
        val s = current(steps) ?: return Next.Finished
        return when (s.kind) {
            StepKind.THINK_BIG -> Next.RunBig(s)
            StepKind.THINK_SMALL -> if (homeShowing) Next.RunSmall(s) else Next.NeedsHome(s)
            StepKind.APP -> Next.AskUser(s)
            StepKind.WAIT -> when {
                s.dueAt == 0L -> Next.StartWait(s)
                now >= s.dueAt -> Next.WaitDue(s)
                else -> Next.WaitUntil(s, s.dueAt)
            }
        }
    }

    fun doneCount(steps: List<TaskStep>) = steps.count { it.state != StepState.PENDING }

    /** The earliest moment any started wait ends, so the scheduler knows when to wake. */
    fun wakeAt(next: Next): Long? = (next as? Next.WaitUntil)?.at
}

/** A wait is "in:<minutes>" or "at:HH:MM" (next time that clock reads HH:MM). */
object WaitSpec {
    fun inMinutes(m: Int) = "in:$m"
    fun atClock(h: Int, m: Int) = "at:%02d:%02d".format(h, m)

    fun dueAt(arg: String, from: Long, zone: ZoneId): Long? = when {
        arg.startsWith("in:") -> arg.removePrefix("in:").toLongOrNull()?.takeIf { it in 1..60 * 24 * 14 }?.let { from + it * 60_000 }
        arg.startsWith("at:") -> arg.removePrefix("at:").split(":").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 }?.let { (h, m) ->
            // Same DST-safe rule as helpers: a local date and time, never "plus 24 hours".
            if (h in 0..23 && m in 0..59) Helpers.nextFire(Helper(0, h, m, Days.ALL, HelperAction.SAY, ""), from, zone) else null
        }
        else -> null
    }

    fun label(arg: String): String = when {
        arg.startsWith("in:") -> "Wait " + arg.removePrefix("in:") + " min"
        arg.startsWith("at:") -> "Wait until " + arg.removePrefix("at:")
        else -> "Wait"
    }
}

/** What an app step does. Only these two; both open the phone's clock app after the user agrees. */
sealed class StepAction {
    data class Timer(val minutes: Int, val label: String) : StepAction()
    data class Alarm(val hour: Int, val minute: Int, val label: String) : StepAction()

    companion object {
        fun timer(m: Int, label: String) = "timer:$m:$label"
        fun parse(arg: String): StepAction? {
            val p = arg.split(":", limit = 3)
            return when (p.firstOrNull()) {
                "timer" -> p.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 600)?.let { Timer(it, p.getOrNull(2).orEmpty().ifBlank { "Timer" }) }
                else -> null
            }
        }
    }
}

object TaskText {
    fun step(s: TaskStep): String = when (s.kind) {
        StepKind.WAIT -> WaitSpec.label(s.arg)
        StepKind.APP -> s.text
        StepKind.THINK_SMALL -> "Check in (on this phone)"
        StepKind.THINK_BIG -> "Make a plan (cloud, goal text only)"
    }

    /** Plain progress for the Deck, e.g. "Day 2 of 5, next at 09:00". Falls back to step counts for tasks with no check-ins. */
    fun status(task: TaskItem, steps: List<TaskStep>, now: Long, retrying: Boolean = false, zone: ZoneId = ZoneId.systemDefault()): String {
        val where = progress(steps)
        return when (task.state) {
            TaskState.DONE -> "Done."
            TaskState.CANCELLED -> "Stopped."
            TaskState.PAUSED -> "Paused. $where."
            TaskState.ACTIVE -> if (retrying) "$where. Waiting to retry." else "$where, ${nextWords(steps, zone)}."
        }
    }

    /** "Day 2 of 5", or "Making the plan" before day 1. Days are the check-ins in the plan. */
    fun progress(steps: List<TaskStep>): String {
        val days = steps.count { it.kind == StepKind.THINK_SMALL }
        if (days == 0) return "Step ${TaskEngine.doneCount(steps) + 1} of ${steps.size}"
        if (TaskEngine.current(steps)?.kind == StepKind.THINK_BIG) return "Making the plan"
        val day = (steps.count { it.kind == StepKind.THINK_SMALL && it.state != StepState.PENDING } + 1).coerceAtMost(days)
        return "Day $day of $days"
    }

    private fun nextWords(steps: List<TaskStep>, zone: ZoneId): String {
        val cur = TaskEngine.current(steps) ?: return "finishing"
        return when (cur.kind) {
            StepKind.THINK_BIG -> "cloud plan, goal text only"
            StepKind.THINK_SMALL -> "check-in on this phone"
            StepKind.APP -> "waiting for you: ${cur.text.replaceFirstChar { it.lowercase() }}"
            StepKind.WAIT -> {
                val at = if (cur.dueAt > 0) java.time.Instant.ofEpochMilli(cur.dueAt).atZone(zone).toLocalTime().let { "%02d:%02d".format(it.hour, it.minute) }
                else if (cur.arg.startsWith("at:")) cur.arg.removePrefix("at:") else null
                if (at != null) "next at $at" else "next soon"
            }
        }
    }
}

/** Prompts for the two think kinds. Both are built from the goal text and the step only. */
object TaskPrompts {
    const val MAX_PROMPT_CHARS = 6_000   // about 1,500 tokens, well under the 2,500 token rule
    const val MAX_RESULT_CHARS = 700     // short output, about 175 tokens

    private const val PERSONA = "You are Pomo, a warm, brief helper on the user's phone. Ask, never order. Never claim to be human or a doctor.\n"

    /** Cloud. Goal text and the step wording only: no usage, no notes, no memories. */
    fun big(goal: String, instruction: String): String =
        (PERSONA + "Goal: ${goal.take(200)}\nTask: ${instruction.take(400)}\nAnswer in at most 120 words, plain text, short lines. No greeting.").take(MAX_PROMPT_CHARS)

    /** Prefers the phone. Also goal text only, because it may fall back to the cloud on a phone without the model. */
    fun small(goal: String, instruction: String, plan: String?): String =
        (PERSONA + "Goal: ${goal.take(200)}\n" + (plan?.let { "Plan so far: ${it.take(500)}\n" } ?: "") +
            "Task: ${instruction.take(400)}\nReply in at most 2 short sentences. No greeting.").take(MAX_PROMPT_CHARS)

    fun clean(result: String): String = stripGreeting(result).take(MAX_RESULT_CHARS)

    private val greeting = Regex("""^\s*(?:(?:hi|hello|hey)\b|good (?:morning|afternoon|evening)\b|i'?m pomo\b|i am pomo\b|ready to\b)[^.!?]*[.!?]+\s*""", RegexOption.IGNORE_CASE)

    /** Drops opening greeting sentences ("Hi! I'm Pomo.", "Ready to prep?"). Keeps the text if nothing else is left. */
    fun stripGreeting(text: String): String {
        var s = text.trim()
        var guard = 0
        while (guard++ < 6) {
            val m = greeting.find(s) ?: break
            s = s.substring(m.range.last + 1)
        }
        return s.trim().ifBlank { text.trim() }
    }

    /** At most two short sentences, no greeting, for the speech bubble. */
    fun bubble(text: String): String {
        val parts = Regex("""[^.!?]+[.!?]+""").findAll(stripGreeting(text)).map { it.value.trim() }.take(2).toList()
        val out = parts.joinToString(" ").ifBlank { stripGreeting(text) }
        return if (out.length <= 160) out else out.take(157).trimEnd() + "..."
    }

    /** Bubble for a finished cloud plan. The plan itself stays on the Deck card. */
    fun planReady(days: Int): String =
        if (days > 0) "Your $days-day plan is ready. It's on your Deck." else "Your plan is ready. It's on your Deck."
}

/** Notifications are opt-in and never sent without the permission. */
object NotifyPolicy {
    const val ANDROID_13 = 33

    /** The user said yes in Pomo's bubble, and (on Android 13 and later) the system permission is granted. */
    fun canNotify(sdk: Int, permissionGranted: Boolean, optedIn: Boolean) = optedIn && (sdk < ANDROID_13 || permissionGranted)

    /** Ask once, only when a task has a wait step, and never again after "Not now". */
    fun shouldAsk(hasWait: Boolean, declined: Boolean, optedIn: Boolean, sdk: Int, permissionGranted: Boolean) =
        hasWait && !declined && !(optedIn && canNotify(sdk, permissionGranted, optedIn))
}

/** The ready-made example: "prepare for Friday's exam". */
object TaskTemplates {
    private val ask = Regex("""^\s*prepare for\s+(.+)$""", RegexOption.IGNORE_CASE)

    /** The goal text if [text] is a prepare ask. */
    fun match(text: String): String? = ask.find(text.trim())?.groupValues?.get(1)?.trim()?.trimEnd('.', '!')?.ifBlank { null }

    fun daysUntil(goal: String, today: LocalDate): Int {
        val g = goal.lowercase()
        val target = DayOfWeek.entries.firstOrNull { g.contains(it.name.lowercase()) } ?: return 3
        val d = (target.value - today.dayOfWeek.value + 7) % 7
        return d.coerceIn(1, 5)
    }

    /**
     * One cloud plan, then for each day left: wait for 09:00, offer a 25 minute timer, wait
     * 30 minutes, and check in on the phone.
     */
    fun prepare(goal: String, today: LocalDate): List<NewStep> {
        val days = daysUntil(goal, today)
        val steps = ArrayList<NewStep>()
        steps += NewStep(StepKind.THINK_BIG, "Write a short study plan for $goal. $days days left, one 25 minute block a day. One focus topic per day.")
        repeat(days) {
            steps += NewStep(StepKind.WAIT, "Morning", WaitSpec.atClock(9, 0))
            steps += NewStep(StepKind.APP, "Start a 25 minute study timer", StepAction.timer(25, "Study block"))
            steps += NewStep(StepKind.WAIT, "After the block", WaitSpec.inMinutes(30))
            steps += NewStep(StepKind.THINK_SMALL, "Ask how the study block went and suggest one tiny next step.")
        }
        return steps
    }

    fun hasWait(steps: List<NewStep>) = steps.any { it.kind == StepKind.WAIT }
}

interface TaskStore {
    fun tasks(): List<TaskItem>
    fun steps(taskId: Long): List<TaskStep>
    fun create(goal: String, steps: List<NewStep>, now: Long): Long
    fun updateStep(id: Long, state: StepState, result: String?, dueAt: Long)
    fun setTaskState(id: Long, state: TaskState, now: Long)
    fun clearTasks()
}

class InMemoryTaskStore : TaskStore {
    private val items = ArrayList<TaskItem>()
    private val all = ArrayList<TaskStep>()
    private var nextTask = 1L
    private var nextStep = 1L

    override fun tasks() = items.toList()
    override fun steps(taskId: Long) = all.filter { it.taskId == taskId }.sortedBy { it.idx }

    override fun create(goal: String, steps: List<NewStep>, now: Long): Long {
        val id = nextTask++
        items += TaskItem(id, goal, TaskState.ACTIVE, now, now)
        steps.forEachIndexed { i, s -> all += TaskStep(nextStep++, id, i, s.kind, s.text, s.arg) }
        return id
    }

    override fun updateStep(id: Long, state: StepState, result: String?, dueAt: Long) {
        val i = all.indexOfFirst { it.id == id }
        if (i >= 0) all[i] = all[i].copy(state = state, result = result ?: all[i].result, dueAt = dueAt)
    }

    override fun setTaskState(id: Long, state: TaskState, now: Long) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = items[i].copy(state = state, updated = now)
    }

    override fun clearTasks() { items.clear(); all.clear() }
}
