package com.ajstudio.pomodecklauncher.widget

import org.json.JSONArray
import org.json.JSONObject

/** The ready-made widgets. Each one builds a plain spec that goes through the same validator as any other. */
enum class TemplateId(val title: String, val blurb: String, val w: Int, val h: Int) {
    TRACKER("Tracker", "Add numbers through the day", 2, 3),
    COUNTER("Counter", "Plus, minus, reset", 2, 2),
    CHECKLIST("Checklist", "Tick things off", 2, 2),
    TIMER("Timer", "Count down a short stretch", 2, 1),
    NOTES("Notes", "Short lines, newest first", 2, 2),
    API("API card", "Show one number from a service", 2, 2),
}

/** What the API card needs: the connection to use, where on that service to look, and which value to show. Everything is cut and checked. */
data class ApiCardParams(
    val connRef: String = "conn_000000", val label: String = "Reading", val path: String = "/",
    /** Lines like `city=Kochi`. Each becomes a literal in the call; bad lines are dropped. */
    val query: List<String> = emptyList(),
    /** Where the value sits in the answer, like `/current/temperature`. Empty means the whole answer. */
    val pointer: String = "/value", val unit: String = "",
)

/** Small knobs a person (or the matcher) can set. Everything is cut to a safe length. */
data class TemplateParams(val name: String? = null, val unit: String? = null, val goal: Int? = null, val label: String? = null, val minutes: List<Int>? = null, val api: ApiCardParams? = null)

object Templates {
    private fun clean(s: String?, fallback: String, max: Int = 24): String =
        (s ?: "").filter { !it.isISOControl() && it != '{' && it != '}' }.replace(Regex("\\d{7,}"), "").trim().take(max).ifBlank { fallback }

    fun build(id: TemplateId, p: TemplateParams = TemplateParams()): String = when (id) {
        TemplateId.TRACKER -> tracker(clean(p.name, "Calories"), clean(p.unit, "kcal", 8), (p.goal ?: 2000).coerceIn(1, 99_999), clean(p.label, "Food", 12))
        TemplateId.COUNTER -> counter(clean(p.name, "Counter"), clean(p.unit, "", 12))
        TemplateId.CHECKLIST -> checklist(clean(p.name, "To do"))
        TemplateId.TIMER -> timer(clean(p.name, "Focus"), (p.minutes ?: listOf(25, 5)).filter { it in 1..180 }.take(4).ifEmpty { listOf(25) })
        TemplateId.NOTES -> notes(clean(p.name, "Notes"))
        TemplateId.API -> apiCard(p.api ?: ApiCardParams())
    }.toString()

    private fun o(vararg kv: Pair<String, Any?>) = JSONObject().also { j -> kv.forEach { (k, v) -> if (v != null) j.put(k, if (v is List<*>) JSONArray(v) else v) } }
    private fun comp(id: String, c: String, vararg kv: Pair<String, Any?>) = o("id" to id, "component" to c, *kv)
    private fun root(name: String, id: TemplateId, extra: JSONObject, comps: List<JSONObject>) = o(
        "v" to 1, "name" to name, "w" to id.w, "h" to id.h, "ui_root" to "n0", "components" to JSONArray(comps),
    ).also { j -> extra.keys().forEach { j.put(it, extra.get(it)) } }

    private fun tracker(name: String, unit: String, goal: Int, label: String) = root(name, TemplateId.TRACKER, o(
        "vars" to listOf(o("id" to "goal", "type" to "int", "init" to goal.toString())),
        "tables" to listOf(o("id" to "entries", "cols" to listOf("name:text", "amount:int"), "max" to 300, "keep_days" to 60)),
        "inputs" to listOf(o("id" to "in_name", "type" to "text"), o("id" to "in_amount", "type" to "int")),
        "calc" to listOf(
            o("id" to "total", "op" to "sum", "table" to "entries", "col" to "amount", "where" to "today"),
            o("id" to "left", "op" to "sub", "a" to "var.goal", "b" to "calc.total"),
            o("id" to "line", "op" to "fmt", "tpl" to "{calc.left} $unit left"),
        ),
        "steps" to listOf(
            o("action" to "add", "op" to "insert", "table" to "entries", "set" to listOf("name=input.in_name", "amount=input.in_amount")),
            o("action" to "add", "op" to "clear_input", "target" to "in_name"),
            o("action" to "add", "op" to "clear_input", "target" to "in_amount"),
            o("action" to "del", "op" to "delete_row", "table" to "entries"),
        ),
    ), listOf(
        comp("n0", "Column", "children" to listOf("n1", "n2", "n3", "n6", "n7")),
        comp("n1", "Stat", "label" to "Today", "text" to "{calc.total} $unit"),
        comp("n2", "Progress", "value" to "calc.total", "max" to "var.goal", "tone" to "good"),
        comp("n3", "Row", "children" to listOf("n4", "n5")),
        comp("n4", "TextInput", "label" to label, "bind" to "in_name"),
        comp("n5", "NumberInput", "label" to unit, "bind" to "in_amount"),
        comp("n6", "Button", "label" to "Add", "action" to "add"),
        comp("n7", "List", "table" to "entries", "limit" to 5, "order" to "newest", "long_action" to "del", "children" to listOf("n8")),
        comp("n8", "Row", "children" to listOf("n9", "n10")),
        comp("n9", "Text", "text" to "{row.name}"),
        comp("n10", "Text", "text" to "{row.amount}"),
    ))

    private fun counter(name: String, unit: String) = root(name, TemplateId.COUNTER, o(
        "vars" to listOf(o("id" to "count", "type" to "int", "init" to "0")),
        "steps" to listOf(
            o("action" to "plus", "op" to "add_var", "target" to "count", "n" to "'1"),
            o("action" to "minus", "op" to "add_var", "target" to "count", "n" to "'-1"),
            o("action" to "reset", "op" to "set_var", "target" to "count", "n" to "'0"),
        ),
    ), listOf(
        comp("n0", "Column", "children" to listOf("n1", "n2", "n3")),
        comp("n1", "Stat", "label" to unit.ifBlank { "Count" }, "text" to "{var.count}"),
        comp("n2", "Row", "children" to listOf("n4", "n5")),
        comp("n3", "Button", "label" to "Reset", "action" to "reset"),
        comp("n4", "Button", "label" to "-", "action" to "minus"),
        comp("n5", "Button", "label" to "+", "action" to "plus"),
    ))

    private fun checklist(name: String) = root(name, TemplateId.CHECKLIST, o(
        "tables" to listOf(o("id" to "items", "cols" to listOf("title:text"), "max" to 50, "keep_days" to 365)),
        "inputs" to listOf(o("id" to "in_item", "type" to "text")),
        "calc" to listOf(
            o("id" to "open", "op" to "count", "table" to "items", "where" to "all"),
            o("id" to "line", "op" to "fmt", "tpl" to "{calc.open} to do"),
        ),
        "steps" to listOf(
            o("action" to "add", "op" to "insert", "table" to "items", "set" to listOf("title=input.in_item")),
            o("action" to "add", "op" to "clear_input", "target" to "in_item"),
            o("action" to "done", "op" to "delete_row", "table" to "items"),
        ),
    ), listOf(
        comp("n0", "Column", "children" to listOf("n1", "n2", "n5")),
        comp("n1", "Stat", "label" to "Left", "text" to "{calc.line}"),
        comp("n2", "Row", "children" to listOf("n3", "n4")),
        comp("n3", "TextInput", "label" to "Add an item", "bind" to "in_item"),
        comp("n4", "Button", "label" to "Add", "action" to "add"),
        comp("n5", "List", "table" to "items", "limit" to 6, "order" to "oldest", "children" to listOf("n6")),
        comp("n6", "Row", "children" to listOf("n7", "n8")),
        comp("n7", "Text", "text" to "{row.title}"),
        comp("n8", "Button", "label" to "Done", "action" to "done"),
    ))

    private fun timer(name: String, minutes: List<Int>) = root(name, TemplateId.TIMER, JSONObject(), listOf(
        comp("n0", "Column", "children" to listOf("n1")),
        comp("n1", "Timer", "label" to name, "options" to minutes.map { it.toString() }),
    ))

    private fun apiCard(a: ApiCardParams): JSONObject {
        val unit = clean(a.unit, "", 8)
        val query = a.query.mapNotNull { line ->
            val i = line.indexOf('=')
            val k = if (i > 0) line.substring(0, i).trim() else return@mapNotNull null
            val v = line.substring(i + 1).trim().filter { !it.isISOControl() }.take(60)
            if (k.matches(Regex("^[A-Za-z][A-Za-z0-9_.-]{0,39}$"))) "$k='$v" else null
        }.take(6)
        val pointer = a.pointer.trim().take(100).let { if (it.isEmpty() || it.startsWith("/")) it else "/$it" }
        return root(clean(a.label, "Reading"), TemplateId.API, o(
            "vars" to listOf(o("id" to "val", "type" to "text", "init" to "-")),
            "connectors" to listOf(o("id" to "c", "ref" to a.connRef)),
            "calls" to listOf(o("id" to "get", "conn" to "c", "kind" to "http", "method" to "GET", "path" to a.path.trim(), "query" to query, "map" to listOf("$pointer>var.val:text"))),
            "steps" to listOf(o("action" to "load", "op" to "call", "call" to "get")),
            "schedules" to listOf(o("every_min" to 30, "action" to "load")),
        ), listOf(
            comp("n0", "Column", "children" to listOf("n1", "n2")),
            comp("n1", "Stat", "label" to clean(a.label, "Reading"), "text" to if (unit.isEmpty()) "{var.val}" else "{var.val} $unit"),
            comp("n2", "Button", "label" to "Refresh", "action" to "load"),
        ))
    }

    private fun notes(name: String) = root(name, TemplateId.NOTES, o(
        "tables" to listOf(o("id" to "notes", "cols" to listOf("line:text"), "max" to 50, "keep_days" to 365)),
        "inputs" to listOf(o("id" to "in_note", "type" to "text")),
        "steps" to listOf(
            o("action" to "add", "op" to "insert", "table" to "notes", "set" to listOf("line=input.in_note")),
            o("action" to "add", "op" to "clear_input", "target" to "in_note"),
            o("action" to "del", "op" to "delete_row", "table" to "notes"),
        ),
    ), listOf(
        comp("n0", "Column", "children" to listOf("n1", "n4")),
        comp("n1", "Row", "children" to listOf("n2", "n3")),
        comp("n2", "TextInput", "label" to "A short line", "bind" to "in_note"),
        comp("n3", "Button", "label" to "Add", "action" to "add"),
        comp("n4", "List", "table" to "notes", "limit" to 6, "order" to "newest", "long_action" to "del", "children" to listOf("n5")),
        comp("n5", "Text", "text" to "{row.line}"),
    ))
}

/** Lane R: plain words in the typed ask pick a template. Instant, offline, no model. */
object TemplateMatch {
    data class Match(val id: TemplateId, val params: TemplateParams)

    fun match(ask: String): Match? {
        val t = ask.lowercase()
        fun has(vararg w: String) = w.any { Regex("\\b" + Regex.escape(it)).containsMatchIn(t) }
        return when {
            has("calorie", "kcal", "protein", "macro", "meal", "food") -> Match(TemplateId.TRACKER, TemplateParams())
            has("expense", "spend", "spending", "budget") -> Match(TemplateId.TRACKER, TemplateParams(name = "Spending", unit = "spent", goal = 1000, label = "What"))
            has("water", "glass", "hydrat") -> Match(TemplateId.COUNTER, TemplateParams(name = "Water", unit = "Glasses"))
            has("counter", "count", "tally", "clicker") -> Match(TemplateId.COUNTER, TemplateParams())
            has("checklist", "to do", "todo", "to-do", "tasks", "shopping", "groceries") -> Match(TemplateId.CHECKLIST, TemplateParams())
            has("timer", "pomodoro", "focus", "countdown") -> Match(TemplateId.TIMER, TemplateParams())
            has("note", "notes", "journal", "jot") -> Match(TemplateId.NOTES, TemplateParams())
            else -> null
        }
    }
}
