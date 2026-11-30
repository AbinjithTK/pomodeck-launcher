package com.ajstudio.pomodecklauncher.widget

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.floor

/** One entry in a widget table. [data] holds a text per column id. */
data class WRow(val id: Long, val data: Map<String, String>, val at: Long)

/** Everything a widget remembers: its values and its table rows. */
data class WState(val vars: Map<String, String> = emptyMap(), val tables: Map<String, List<WRow>> = emptyMap()) {
    fun rows(table: String) = tables[table].orEmpty()
}

/** What a calc or template slot can read. [row] is only set inside a List row. */
class Env(
    val spec: WidgetSpec, val state: WState, val inputs: Map<String, String> = emptyMap(),
    val now: Long, val zone: ZoneId, val row: WRow? = null,
) {
    val today: LocalDate get() = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    fun withRow(r: WRow?) = Env(spec, state, inputs, now, zone, r).also { it.cache = cache }
    internal var cache: MutableMap<String, String> = HashMap()
}

object WidgetCalc {
    /** Plain number text: no trailing zeros, at most 4 decimals. */
    fun numText(d: Double): String {
        if (d.isNaN() || d.isInfinite()) return "0"
        if (abs(d) < 1e15 && d == floor(d)) return d.toLong().toString()
        return java.math.BigDecimal(d).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }

    fun num(s: String?): Double = s?.trim()?.toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0

    /** Round half up for int columns. */
    fun roundHalfUp(d: Double): Long = floor(d + 0.5).toLong()

    fun read(ref: Ref, env: Env): String = when (ref) {
        is Ref.Lit -> ref.text
        Ref.Now -> env.now.toString()
        Ref.Today -> env.today.toString()
        is Ref.Var -> env.state.vars[ref.id] ?: env.spec.vars.firstOrNull { it.id == ref.id }?.init ?: ""
        is Ref.Input -> env.inputs[ref.id] ?: ""
        is Ref.RowCol -> env.row?.data?.get(ref.col) ?: ""
        is Ref.Calc -> calc(ref.id, env)
    }

    fun read(s: String, env: Env): String = Ref.parse(s)?.let { read(it, env) } ?: ""

    /** The value of one calc. A cycle or unknown id gives an empty text, never a crash. */
    fun calc(id: String, env: Env): String {
        env.cache[id]?.let { return it }
        val def = env.spec.calc.firstOrNull { it.id == id } ?: return ""
        env.cache[id] = "" // cycle guard: a self reference reads empty
        val v = eval(def, env)
        env.cache[id] = v
        return v
    }

    fun all(env: Env): Map<String, String> = env.spec.calc.associate { it.id to calc(it.id, env) }

    private fun eval(d: CalcDef, env: Env): String {
        fun a() = num(d.a?.let { read(it, env) })
        fun b() = num(d.b?.let { read(it, env) })
        return when (d.op) {
            "sum", "count", "avg", "min", "max", "last" -> table(d, env)
            "add" -> numText(a() + b())
            "sub" -> numText(a() - b())
            "mul" -> numText(a() * b())
            "div" -> numText(if (b() == 0.0) 0.0 else a() / b())
            "pct" -> numText(if (b() == 0.0) 0.0 else a() / b() * 100)
            "fmt" -> fmt(d.tpl.orEmpty(), env)
            "if_gt" -> read((if (a() > b()) d.then else d.otherwise).orEmpty(), env)
            else -> ""
        }
    }

    private fun table(d: CalcDef, env: Env): String {
        val rows = filter(env.state.rows(d.table.orEmpty()), d.where ?: "all", env)
        if (d.op == "count") return rows.size.toString()
        val col = d.col.orEmpty()
        if (d.op == "last") return rows.maxByOrNull { it.at }?.data?.get(col).orEmpty().let { it }
        val xs = rows.map { num(it.data[col]) }
        if (xs.isEmpty()) return "0"
        return numText(when (d.op) { "sum" -> xs.sum(); "avg" -> xs.sum() / xs.size; "min" -> xs.min(); else -> xs.max() })
    }

    /** `where`: all, today, week (since Monday 00:00 local), last7 (the last 7 local days including today). */
    fun filter(rows: List<WRow>, where: String, env: Env): List<WRow> {
        if (where == "all") return rows
        val today = env.today
        val from: LocalDate = when (where) {
            "today" -> today
            "week" -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            "last7" -> today.minusDays(6)
            else -> return rows
        }
        val start = from.atStartOfDay(env.zone).toInstant().toEpochMilli()
        val end = today.plusDays(1).atStartOfDay(env.zone).toInstant().toEpochMilli()
        return rows.filter { it.at in start until end }
    }

    /** A text with `{ref}` and `{ref:d}` slots. Missing values show 0 or nothing, never the word null. */
    fun fmt(tpl: String, env: Env): String {
        val parts = parseTpl(tpl) ?: return tpl
        return buildString {
            for (p in parts) when (p) {
                is TplPart.Text -> append(p.s)
                is TplPart.Slot -> {
                    val raw = read(p.ref, env)
                    append(if (p.decimals != null) java.math.BigDecimal(num(raw)).setScale(p.decimals, java.math.RoundingMode.HALF_UP).toPlainString() else raw)
                }
            }
        }
    }
}
