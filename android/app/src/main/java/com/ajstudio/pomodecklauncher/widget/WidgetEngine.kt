package com.ajstudio.pomodecklauncher.widget

import com.ajstudio.pomodecklauncher.widget.connector.CallFetcher
import com.ajstudio.pomodecklauncher.widget.connector.CallOutcome
import java.time.ZoneId

/** Things a run asks the phone to do after the state is saved. */
sealed class Effect {
    data class OpenApp(val label: String) : Effect()
    data class Notify(val text: String) : Effect()
}

sealed class RunResult {
    /** [state] is the new state. [clearInputs] lists inputs to empty. [changed] is false for a quiet no-op. */
    data class Ok(val state: WState, val effects: List<Effect> = emptyList(), val clearInputs: List<String> = emptyList(), val changed: Boolean = true) : RunResult()
    /** Nothing was written. The caller keeps the old state. */
    data class Failed(val code: String, val reason: String) : RunResult()
}

/**
 * Runs one action of a spec against a state. Pure: the new state is built on a copy and returned only
 * when every step finished, so a failed run leaves the old state exactly as it was.
 */
object WidgetEngine {
    const val MAX_STEPS_PER_RUN = 12
    const val TEXT_CAP = 200

    fun initial(spec: WidgetSpec) = WState(vars = spec.vars.associate { it.id to it.init }, tables = spec.tables.associate { it.id to emptyList() })

    /** Drops rows older than `keep_days` and over `max`. Called when a widget draws and when a row is added. */
    fun prune(spec: WidgetSpec, s: WState, now: Long): WState {
        var out = s
        for (t in spec.tables) {
            val rows = s.rows(t.id)
            val cutoff = now - t.keepDays * 86_400_000L
            val kept = rows.filter { it.at >= cutoff }.sortedBy { it.at }.let { if (it.size > t.max) it.takeLast(t.max) else it }
            if (kept.size != rows.size) out = out.copy(tables = out.tables + (t.id to kept))
        }
        return out
    }

    fun run(
        spec: WidgetSpec, state: WState, action: String, rowId: Long? = null, inputs: Map<String, String> = emptyMap(),
        now: Long, zone: ZoneId = ZoneId.systemDefault(), fetcher: CallFetcher? = null,
    ): RunResult {
        val steps = spec.stepsOf(action)
        if (steps.isEmpty()) return RunResult.Failed("E_ACTION", "no steps for '$action'")
        if (steps.size > MAX_STEPS_PER_RUN) return RunResult.Failed("E_CAP", "too many steps")
        var s = state
        val effects = ArrayList<Effect>()
        val clear = ArrayList<String>()
        val rowCtx = rowId?.let { id -> spec.tables.firstNotNullOfOrNull { t -> s.rows(t.id).firstOrNull { it.id == id } } }
        var touched = false
        for (st in steps) {
            val env = Env(spec, s, inputs, now, zone, rowCtx)
            when (st.op) {
                "insert" -> {
                    val t = spec.table(st.table.orEmpty()) ?: return RunResult.Failed("E_REF", "unknown table")
                    // An add with every value blank (a tap on Add with empty fields) is a quiet no-op.
                    val refs = st.set.mapNotNull { parseEntry(it)?.second?.let(Ref::parse) }
                    if (refs.isNotEmpty() && refs.all { it is Ref.Input } && refs.all { WidgetCalc.read(it, env).isBlank() }) return RunResult.Ok(state, changed = false)
                    val data = HashMap<String, String>()
                    for (c in t.cols) data[c.id] = zero(c.type)
                    for (e in st.set) {
                        val (k, r) = parseEntry(e) ?: return RunResult.Failed("E_REF", "bad entry")
                        val col = t.cols.firstOrNull { it.id == k } ?: return RunResult.Failed("E_REF", "unknown column '$k'")
                        data[k] = coerce(col.type, WidgetCalc.read(r, env))
                    }
                    val next = (spec.tables.flatMap { s.rows(it.id) }.maxOfOrNull { it.id } ?: 0L) + 1
                    s = s.copy(tables = s.tables + (t.id to s.rows(t.id) + WRow(next, data, now)))
                    s = prune(spec, s, now)
                    touched = true
                }
                "update_row" -> {
                    val t = spec.table(st.table.orEmpty()) ?: return RunResult.Failed("E_REF", "unknown table")
                    val ctx = rowCtx ?: return RunResult.Failed("E_ROW", "no row")
                    val data = HashMap(ctx.data)
                    for (e in st.set) {
                        val (k, r) = parseEntry(e) ?: return RunResult.Failed("E_REF", "bad entry")
                        val col = t.cols.firstOrNull { it.id == k } ?: return RunResult.Failed("E_REF", "unknown column '$k'")
                        data[k] = coerce(col.type, WidgetCalc.read(r, env))
                    }
                    s = s.copy(tables = s.tables + (t.id to s.rows(t.id).map { if (it.id == ctx.id) it.copy(data = data) else it }))
                    touched = true
                }
                "delete_row" -> {
                    val t = spec.table(st.table.orEmpty()) ?: return RunResult.Failed("E_REF", "unknown table")
                    val ctx = rowCtx ?: return RunResult.Failed("E_ROW", "no row")
                    s = s.copy(tables = s.tables + (t.id to s.rows(t.id).filter { it.id != ctx.id }))
                    touched = true
                }
                "set_var" -> {
                    val v = spec.vars.firstOrNull { it.id == st.target } ?: return RunResult.Failed("E_REF", "unknown var")
                    s = s.copy(vars = s.vars + (v.id to coerce(v.type, WidgetCalc.read(st.n.orEmpty(), env))))
                    touched = true
                }
                "add_var" -> {
                    val v = spec.vars.firstOrNull { it.id == st.target } ?: return RunResult.Failed("E_REF", "unknown var")
                    if (!v.type.numeric) return RunResult.Failed("E_TYPE", "not a number")
                    val sum = WidgetCalc.num(s.vars[v.id] ?: v.init) + WidgetCalc.num(WidgetCalc.read(st.n.orEmpty(), env))
                    s = s.copy(vars = s.vars + (v.id to coerce(v.type, WidgetCalc.numText(sum))))
                    touched = true
                }
                "clear_input" -> st.target?.let { clear += it }
                "open_app" -> effects += Effect.OpenApp(st.app.orEmpty())
                "notify" -> effects += Effect.Notify(WidgetCalc.fmt(st.text.orEmpty(), env).take(TEXT_CAP))
                "call" -> {
                    // A call is a segment break: the phone fetches, the answer is mapped, and only if the whole run finishes is anything kept.
                    val f = fetcher ?: return RunResult.Failed("E_CONN", "not available here")
                    val c = spec.calls.firstOrNull { it.id == st.call } ?: return RunResult.Failed("E_REF", "unknown call")
                    when (val o = f.fetch(c, env)) {
                        is CallOutcome.Fail -> return RunResult.Failed(o.code, o.code)
                        is CallOutcome.Ok -> {
                            for ((k, v) in o.mapped.vars) {
                                val d = spec.vars.firstOrNull { it.id == k } ?: return RunResult.Failed("E_REF", "unknown var")
                                s = s.copy(vars = s.vars + (k to coerce(d.type, v)))
                            }
                            for ((tid, feed) in o.mapped.rows) {
                                val t = spec.table(tid) ?: return RunResult.Failed("E_REF", "unknown table")
                                var next = (spec.tables.filter { it.id != tid }.flatMap { s.rows(it.id) }.maxOfOrNull { it.id } ?: 0L) + 1
                                val rows = feed.take(t.max).map { r -> WRow(next++, t.cols.associate { col -> col.id to coerce(col.type, r[col.id] ?: zero(col.type)) }, now) }
                                s = s.copy(tables = s.tables + (tid to rows))
                            }
                            touched = true
                        }
                    }
                }
                else -> return RunResult.Failed("E_CONN", "not available yet")
            }
        }
        return RunResult.Ok(s, effects, clear, changed = touched || effects.isNotEmpty() || clear.isNotEmpty())
    }

    private fun zero(t: VType) = when (t) { VType.TEXT -> ""; VType.BOOL -> "false"; else -> "0" }

    fun coerce(t: VType, raw: String): String = when (t) {
        VType.TEXT -> raw.trim().take(TEXT_CAP)
        VType.INT -> WidgetCalc.roundHalfUp(WidgetCalc.num(raw)).toString()
        VType.NUM -> WidgetCalc.numText(WidgetCalc.num(raw))
        VType.BOOL -> if (raw.trim().lowercase() in setOf("true", "1", "yes", "on")) "true" else "false"
    }

    /** Edit by request: rows are kept when every table and column the new spec uses still has the same id and type. */
    fun sameShape(old: WidgetSpec, new: WidgetSpec): Boolean =
        old.tables.all { ot -> new.table(ot.id)?.let { nt -> ot.cols.all { oc -> nt.cols.any { it == oc } } } == true } &&
            old.vars.all { ov -> new.vars.any { it.id == ov.id && it.type == ov.type } }
}
