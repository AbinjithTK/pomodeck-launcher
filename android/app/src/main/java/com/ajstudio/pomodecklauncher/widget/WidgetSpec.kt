package com.ajstudio.pomodecklauncher.widget

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The widget spec: plain data that describes a widget. It is never code. The model is read from
 * JSON by [WidgetSpecJson.parse] and checked by [WidgetValidator]; nothing here runs anything.
 */
enum class VType(val id: String) {
    TEXT("text"), INT("int"), NUM("num"), BOOL("bool");
    val numeric get() = this == INT || this == NUM
    companion object { fun of(s: String) = entries.firstOrNull { it.id == s } }
}

data class Col(val id: String, val type: VType)
data class VarDef(val id: String, val type: VType, val init: String)
data class TableDef(val id: String, val cols: List<Col>, val max: Int, val keepDays: Int)
data class InputDef(val id: String, val type: VType)
data class CalcDef(
    val id: String, val op: String, val table: String? = null, val col: String? = null, val where: String? = null,
    val a: String? = null, val b: String? = null, val tpl: String? = null, val then: String? = null, val otherwise: String? = null,
)
data class Step(
    val action: String, val op: String, val table: String? = null, val set: List<String> = emptyList(),
    val target: String? = null, val n: String? = null, val call: String? = null, val app: String? = null, val text: String? = null,
)
data class Schedule(val everyMin: Int, val dailyAt: String?, val action: String)
data class ConnRef(val id: String, val ref: String)
data class CallDef(
    val id: String, val conn: String, val kind: String, val method: String? = null, val path: String? = null, val tool: String? = null,
    val query: List<String> = emptyList(), val args: List<String> = emptyList(), val list: String? = null, val map: List<String> = emptyList(),
)
data class Comp(
    val id: String, val component: String, val text: String? = null, val label: String? = null, val value: String? = null, val max: String? = null,
    val bind: String? = null, val table: String? = null, val limit: Int? = null, val order: String? = null, val action: String? = null,
    val longAction: String? = null, val tone: String? = null, val app: String? = null,
    val options: List<String> = emptyList(), val children: List<String> = emptyList(),
)

data class WidgetSpec(
    val v: Int, val name: String, val w: Int, val h: Int, val notes: String?,
    val vars: List<VarDef>, val tables: List<TableDef>, val inputs: List<InputDef>, val calc: List<CalcDef>,
    val steps: List<Step>, val schedules: List<Schedule>, val connectors: List<ConnRef>, val calls: List<CallDef>,
    val uiRoot: String, val components: List<Comp>,
) {
    fun comp(id: String) = components.firstOrNull { it.id == id }
    fun table(id: String) = tables.firstOrNull { it.id == id }
    fun stepsOf(action: String) = steps.filter { it.action == action }
    val actions: Set<String> get() = steps.map { it.action }.toSet()
}

/** Why a spec was refused: a code from [WidgetValidator], where, and one plain line. */
class SpecError(val code: String, val path: String, val reason: String) : Exception("$code $path $reason") {
    override fun toString() = "$code $path: $reason"
}

/** A value in a set, query or n entry: a reference, or a literal written with a leading apostrophe. */
sealed class Ref {
    data class Var(val id: String) : Ref()
    data class Calc(val id: String) : Ref()
    data class Input(val id: String) : Ref()
    data class RowCol(val col: String) : Ref()
    data object Now : Ref()
    data object Today : Ref()
    data class Lit(val text: String) : Ref()

    companion object {
        fun parse(s: String): Ref? = when {
            s.startsWith("'") -> Lit(s.substring(1))
            s == "now" -> Now
            s == "today" -> Today
            s.startsWith("var.") -> s.substring(4).takeIf { isId(it) }?.let(::Var)
            s.startsWith("calc.") -> s.substring(5).takeIf { isId(it) }?.let(::Calc)
            s.startsWith("input.") -> s.substring(6).takeIf { isId(it) }?.let(::Input)
            s.startsWith("row.") -> s.substring(4).takeIf { isId(it) }?.let(::RowCol)
            else -> null
        }
    }
}

val ID_RE = Regex("^[a-z][a-z0-9_]{0,23}$")
fun isId(s: String) = ID_RE.matches(s)

/** `key=ref` split once. Null when there is no key or the key is not an id. */
fun parseEntry(s: String): Pair<String, String>? {
    val i = s.indexOf('=')
    if (i <= 0) return null
    val k = s.substring(0, i)
    return if (isId(k)) k to s.substring(i + 1) else null
}

/** A text with `{ref}` and `{ref:d}` slots. */
sealed class TplPart {
    data class Text(val s: String) : TplPart()
    data class Slot(val ref: Ref, val decimals: Int?) : TplPart()
}

/** Null when a slot is unclosed or holds no valid, non-literal ref. */
fun parseTpl(s: String): List<TplPart>? {
    val out = ArrayList<TplPart>()
    var i = 0
    val sb = StringBuilder()
    while (i < s.length) {
        val c = s[i]
        if (c == '}') return null
        if (c != '{') { sb.append(c); i++; continue }
        val end = s.indexOf('}', i)
        if (end < 0) return null
        if (sb.isNotEmpty()) { out += TplPart.Text(sb.toString()); sb.clear() }
        val body = s.substring(i + 1, end)
        val colon = body.lastIndexOf(':')
        val (r, d) = if (colon >= 0) body.substring(0, colon) to body.substring(colon + 1).toIntOrNull() else body to null
        if (colon >= 0 && (d == null || d !in 0..2)) return null
        val ref = Ref.parse(r) ?: return null
        if (ref is Ref.Lit) return null
        out += TplPart.Slot(ref, d)
        i = end + 1
    }
    if (sb.isNotEmpty()) out += TplPart.Text(sb.toString())
    return out
}

object WidgetSpecJson {
    fun parse(o: JSONObject): WidgetSpec = WidgetSpec(
        v = int(o, "v", "$"), name = str(o, "name", "$"), w = int(o, "w", "$"), h = int(o, "h", "$"),
        notes = optStr(o, "notes", "$"),
        vars = objs(o, "vars").map { VarDef(id(it, "id", "vars"), type(it, "type", "vars"), optStr(it, "init", "vars") ?: "") },
        tables = objs(o, "tables").map { t ->
            TableDef(id(t, "id", "tables"), strs(t, "cols", "tables").map { c ->
                val p = c.split(":")
                Col(p[0], p.getOrNull(1)?.let(VType::of) ?: throw SpecError("E_TYPE", "tables.cols", "bad column '$c'"))
            }, optInt(t, "max", "tables") ?: 100, optInt(t, "keep_days", "tables") ?: 365)
        },
        inputs = objs(o, "inputs").map { InputDef(id(it, "id", "inputs"), type(it, "type", "inputs")) },
        calc = objs(o, "calc").map {
            CalcDef(id(it, "id", "calc"), str(it, "op", "calc"), optStr(it, "table", "calc"), optStr(it, "col", "calc"), optStr(it, "where", "calc"),
                optStr(it, "a", "calc"), optStr(it, "b", "calc"), optStr(it, "tpl", "calc"), optStr(it, "then", "calc"), optStr(it, "else", "calc"))
        },
        steps = objs(o, "steps").map {
            Step(str(it, "action", "steps"), str(it, "op", "steps"), optStr(it, "table", "steps"), strs(it, "set", "steps"),
                optStr(it, "target", "steps"), optStr(it, "n", "steps"), optStr(it, "call", "steps"), optStr(it, "app", "steps"), optStr(it, "text", "steps"))
        },
        schedules = objs(o, "schedules").map { Schedule(int(it, "every_min", "schedules"), optStr(it, "daily_at", "schedules"), str(it, "action", "schedules")) },
        connectors = objs(o, "connectors").map { ConnRef(id(it, "id", "connectors"), str(it, "ref", "connectors")) },
        calls = objs(o, "calls").map {
            CallDef(id(it, "id", "calls"), str(it, "conn", "calls"), str(it, "kind", "calls"), optStr(it, "method", "calls"), optStr(it, "path", "calls"),
                optStr(it, "tool", "calls"), strs(it, "query", "calls"), strs(it, "args", "calls"), optStr(it, "list", "calls"), strs(it, "map", "calls"))
        },
        uiRoot = str(o, "ui_root", "$"),
        components = objs(o, "components", required = true).map {
            Comp(id(it, "id", "components"), str(it, "component", "components"), optStr(it, "text", "components"), optStr(it, "label", "components"),
                optStr(it, "value", "components"), optStr(it, "max", "components"), optStr(it, "bind", "components"), optStr(it, "table", "components"),
                optInt(it, "limit", "components"), optStr(it, "order", "components"), optStr(it, "action", "components"), optStr(it, "long_action", "components"),
                optStr(it, "tone", "components"), optStr(it, "app", "components"), strs(it, "options", "components"), strs(it, "children", "components"))
        },
    )

    private fun str(o: JSONObject, k: String, p: String): String {
        if (!o.has(k)) throw SpecError("E_JSON", p, "missing '$k'")
        return optStr(o, k, p)!!
    }
    private fun optStr(o: JSONObject, k: String, p: String): String? {
        if (!o.has(k) || o.isNull(k)) return null
        val v = o.get(k)
        if (v is String) return v
        if (v is Number || v is Boolean) return v.toString()
        throw SpecError("E_TYPE", "$p.$k", "expected text")
    }
    private fun id(o: JSONObject, k: String, p: String) = str(o, k, p)
    private fun type(o: JSONObject, k: String, p: String) = VType.of(str(o, k, p)) ?: throw SpecError("E_UNKNOWN", "$p.$k", "unknown type")
    private fun int(o: JSONObject, k: String, p: String): Int = optInt(o, k, p) ?: throw SpecError("E_JSON", p, "missing '$k'")
    private fun optInt(o: JSONObject, k: String, p: String): Int? {
        if (!o.has(k) || o.isNull(k)) return null
        val v = o.get(k)
        if (v is Int) return v
        if (v is Long && v in Int.MIN_VALUE..Int.MAX_VALUE) return v.toInt()
        if (v is String) v.toIntOrNull()?.let { return it }
        throw SpecError("E_TYPE", "$p.$k", "expected a whole number")
    }
    private fun arr(o: JSONObject, k: String, p: String): JSONArray? {
        if (!o.has(k) || o.isNull(k)) return null
        return o.get(k) as? JSONArray ?: throw SpecError("E_TYPE", "$p.$k", "expected a list")
    }
    private fun objs(o: JSONObject, k: String, required: Boolean = false): List<JSONObject> {
        val a = arr(o, k, "$") ?: if (required) throw SpecError("E_JSON", "$", "missing '$k'") else return emptyList()
        return List(a.length()) { a.get(it) as? JSONObject ?: throw SpecError("E_TYPE", "$k[$it]", "expected an object") }
    }
    private fun strs(o: JSONObject, k: String, p: String): List<String> {
        val a = arr(o, k, p) ?: return emptyList()
        return List(a.length()) {
            val v = a.get(it)
            if (v is String || v is Number) v.toString() else throw SpecError("E_TYPE", "$p.$k[$it]", "expected text")
        }
    }
}

fun parseJsonObject(text: String): JSONObject? = try { JSONObject(text) } catch (_: JSONException) { null }
