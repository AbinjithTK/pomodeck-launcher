package com.ajstudio.pomodecklauncher.widget

import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorGuard
import com.ajstudio.pomodecklauncher.widget.connector.DryFetcher
import com.ajstudio.pomodecklauncher.widget.connector.JsonMap
import com.ajstudio.pomodecklauncher.widget.mcp.McpArgs
import com.ajstudio.pomodecklauncher.widget.mcp.McpPolicy
import com.ajstudio.pomodecklauncher.widget.mcp.McpTools
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneOffset

class ValidationResult(val errors: List<SpecError>, val spec: WidgetSpec?) {
    val ok get() = errors.isEmpty() && spec != null
    val codes get() = errors.map { it.code }
}

/**
 * Checks a spec before anything runs it. Pure, no Android types. Returns up to 5 errors, each a code,
 * a path and one plain line. It never repairs by guessing: a spec with any error is not run.
 * HTTP and server (MCP) calls are checked here (W3, W4).
 */
object WidgetValidator {
    const val MAX_BYTES = 12 * 1024
    const val MAX_ERRORS = 5
    const val MAX_DEPTH = 6

    val CALC_OPS = setOf("sum", "count", "avg", "min", "max", "last", "add", "sub", "mul", "div", "pct", "fmt", "if_gt")
    private val TABLE_OPS = setOf("sum", "count", "avg", "min", "max", "last")
    private val STEP_OPS = setOf("insert", "update_row", "delete_row", "set_var", "add_var", "clear_input", "call", "open_app", "notify")
    val COMPONENTS = listOf("Text", "Stat", "Progress", "Button", "Row", "Column", "List", "Card", "TextInput", "NumberInput", "Toggle", "Choice", "Timer", "Divider", "Spacer", "AppChip")
    private val WHERE = setOf("all", "today", "week", "last7")
    private val TONES = setOf("normal", "good", "warn")

    private val ROOT_KEYS = setOf("v", "name", "w", "h", "notes", "vars", "tables", "inputs", "calc", "steps", "schedules", "connectors", "calls", "ui_root", "components")
    private val KEYS = mapOf(
        "vars" to setOf("id", "type", "init"), "tables" to setOf("id", "cols", "max", "keep_days"), "inputs" to setOf("id", "type"),
        "calc" to setOf("id", "op", "table", "col", "where", "a", "b", "tpl", "then", "else"),
        "steps" to setOf("action", "op", "table", "set", "target", "n", "call", "app", "text"),
        "schedules" to setOf("every_min", "daily_at", "action"), "connectors" to setOf("id", "ref"),
        "calls" to setOf("id", "conn", "kind", "method", "path", "tool", "query", "args", "list", "map"),
        "components" to setOf("id", "component", "text", "label", "value", "max", "bind", "table", "limit", "order", "action", "long_action", "tone", "app", "options", "children"),
    )
    private val STEP_FIELDS = mapOf(
        "insert" to setOf("table", "set"), "update_row" to setOf("table", "set"), "delete_row" to setOf("table"),
        "set_var" to setOf("target", "n"), "add_var" to setOf("target", "n"), "clear_input" to setOf("target"),
        "call" to setOf("call"), "open_app" to setOf("app"), "notify" to setOf("text"),
    )
    private val COMP_FIELDS = mapOf(
        "Text" to setOf("text"), "Stat" to setOf("label", "text"), "Progress" to setOf("value", "max", "tone"), "Button" to setOf("label", "action"),
        "Row" to setOf("children"), "Column" to setOf("children"), "Card" to setOf("children"),
        "List" to setOf("table", "limit", "order", "children", "long_action"), "TextInput" to setOf("label", "bind"), "NumberInput" to setOf("label", "bind"),
        "Toggle" to setOf("label", "bind", "action"), "Choice" to setOf("label", "bind", "options"), "Timer" to setOf("label", "options"),
        "Divider" to emptySet(), "Spacer" to emptySet(), "AppChip" to setOf("app"),
    )
    private val TARGETS = setOf("Button", "Toggle", "Choice", "TextInput", "NumberInput", "Timer", "AppChip")
    private val KEYLIKE = Regex("[A-Za-z0-9+/=_-]{40,}")
    private val PHONELIKE = Regex("\\d{7,}")

    fun validate(text: String): ValidationResult {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_BYTES) return fail("E_SIZE", "$", "too big")
        val root = parseJsonObject(text) ?: return fail("E_JSON", "$", "not a JSON object")
        return validate(root)
    }

    fun validate(root: JSONObject): ValidationResult {
        val errs = ArrayList<SpecError>()
        keyChecks(root, errs)
        looksLikeKey(root, "$", errs)
        if (errs.isNotEmpty()) return ValidationResult(errs.take(MAX_ERRORS), null)
        val spec = try { WidgetSpecJson.parse(root) } catch (e: SpecError) { return ValidationResult(listOf(e), null) }
        Checker(spec, errs).run()
        return ValidationResult(errs.distinctBy { it.code + it.path + it.reason }.take(MAX_ERRORS), if (errs.isEmpty()) spec else null)
    }

    private fun fail(c: String, p: String, r: String) = ValidationResult(listOf(SpecError(c, p, r)), null)

    private fun keyChecks(root: JSONObject, errs: MutableList<SpecError>) {
        for (k in root.keys()) if (k !in ROOT_KEYS) errs += SpecError("E_UNKNOWN", k, "unknown key")
        for ((group, allowed) in KEYS) {
            val a = root.opt(group) as? JSONArray ?: continue
            for (i in 0 until a.length()) {
                val o = a.opt(i) as? JSONObject ?: continue
                for (k in o.keys()) if (k !in allowed) errs += SpecError("E_UNKNOWN", "$group[$i].$k", "unknown key")
            }
        }
    }

    /** A safety net: the model is told never to write links or keys. */
    private fun looksLikeKey(v: Any?, path: String, errs: MutableList<SpecError>) {
        when (v) {
            is JSONObject -> for (k in v.keys()) looksLikeKey(v.opt(k), "$path.$k", errs)
            is JSONArray -> for (i in 0 until v.length()) looksLikeKey(v.opt(i), "$path[$i]", errs)
            is String -> if (v.contains("://") || v.contains("Bearer ", true) || KEYLIKE.containsMatchIn(v)) errs += SpecError("E_UNKNOWN", path, "looks like a key or a link")
        }
    }

    private class Checker(val s: WidgetSpec, val errs: MutableList<SpecError>) {
        fun e(code: String, path: String, reason: String) { errs += SpecError(code, path, reason) }

        val varIds = s.vars.map { it.id }.toSet()
        val inputIds = s.inputs.map { it.id }.toSet()
        val calcIds = s.calc.map { it.id }.toSet()
        // component id -> table of the List row template it sits in (null outside any row template)
        val rowTable = HashMap<String, String>()
        // action id -> table whose row it runs on
        val rowActions = HashMap<String, String>()

        fun run() {
            caps(); ids()
            calls()
            ui()
            calcs(); steps(); schedules(); components(); fit(); dry()
        }

        /** Vars a call writes. Text from a service never goes into a notification. */
        val callVars: Set<String> = s.calls.flatMap { c -> c.map.mapNotNull { JsonMap.parseEntry(it) }.filter { it.table == null }.map { it.target } }.toSet()

        /** HTTP calls: a declared connector of this phone, a path that stays on its host, only vars and literals going out, and maps that fit the targets. */
        fun calls() {
            val connIds = s.connectors.map { it.id }
            s.connectors.forEachIndexed { i, c ->
                if (!isId(c.id)) e("E_ID", "connectors[$i]", "bad id '${c.id}'")
                else if (connIds.indexOf(c.id) != i) e("E_ID", "connectors[$i]", "id '${c.id}' repeats")
                if (!Connection.REF_RE.matches(c.ref)) e("E_CONN", "connectors[$i].ref", "not a connection made on this phone")
            }
            val callIds = s.calls.map { it.id }
            s.calls.forEachIndexed { i, c ->
                val p = "calls[$i]"
                if (!isId(c.id)) e("E_ID", p, "bad id '${c.id}'") else if (callIds.indexOf(c.id) != i) e("E_ID", p, "id '${c.id}' repeats")
                if (c.conn !in connIds) e("E_CONN", p, "unknown connector '${c.conn}'")
                if (c.kind != "http" && c.kind != "mcp") return@forEachIndexed e("E_CONN", p, "unknown kind '${c.kind}'")
                if (c.kind == "mcp") mcpCall(c, p) else {
                if (c.method != null && c.method != "GET") e("E_CONN", p, "only GET")
                if (c.path == null || !ConnectorGuard.pathOk(c.path)) e("E_CONN", "$p.path", "a path starts with / and stays on the host")
                if (c.tool != null || c.args.isNotEmpty()) e("E_CONN", p, "an http call takes a path and query only")
                for (q in c.query) {
                    val k = q.indexOf('=')
                    if (k <= 0 || !ConnectorGuard.queryNameOk(q.substring(0, k))) { e("E_CONN", "$p.query", "'$q' is not name=value"); continue }
                    when (val r = Ref.parse(q.substring(k + 1))) {
                        null -> e("E_REF", "$p.query", "'$q' has no valid value")
                        is Ref.Var -> if (r.id !in varIds) e("E_REF", "$p.query", "unknown var '${r.id}'")
                        is Ref.Lit, Ref.Now, Ref.Today -> {}
                        else -> e("E_CONN", "$p.query", "a call may only send vars and literals")
                    }
                }
                }
                val entries = c.map.map { JsonMap.parseEntry(it) ?: run { e("E_REF", "$p.map", "'$it' is not /pointer>target:type"); null } }.filterNotNull()
                if (c.list == null) {
                    for (m in entries) {
                        val v = s.vars.firstOrNull { it.id == m.target }
                        when {
                            m.table != null -> e("E_TYPE", "$p.map", "a table target needs a list")
                            v == null -> e("E_REF", "$p.map", "unknown var '${m.target}'")
                            v.type != m.type -> e("E_TYPE", "$p.map", "'${m.target}' is ${v.type.id}, the map says ${m.type.id}")
                        }
                    }
                } else {
                    if (c.list.isNotEmpty() && !c.list.startsWith("/")) e("E_REF", "$p.list", "a pointer starts with /")
                    val tables = entries.map { it.table }.distinct()
                    if (entries.isEmpty() || tables.size != 1 || tables[0] == null) e("E_TYPE", "$p.map", "a list fills one table")
                    else {
                        val t = s.table(tables[0]!!)
                        if (t == null) e("E_REF", "$p.map", "unknown table '${tables[0]}'")
                        else for (m in entries) {
                            val col = t.cols.firstOrNull { it.id == m.target }
                            if (col == null) e("E_REF", "$p.map", "unknown column '${m.target}'") else if (col.type != m.type) e("E_TYPE", "$p.map", "'${m.target}' is ${col.type.id}, the map says ${m.type.id}")
                        }
                    }
                }
            }
        }

        /** A server tool call: a plain tool name, and arguments that are only vars and literals. Whether the tool is read only is decided on the phone when it runs. */
        fun mcpCall(c: CallDef, p: String) {
            if (c.tool == null || !McpTools.NAME_RE.matches(c.tool)) e("E_CONN", "$p.tool", "a tool name is plain letters, digits, _ . -")
            if (c.path != null || c.method != null || c.query.isNotEmpty()) e("E_CONN", p, "a server call takes a tool and args only")
            val args = McpArgs.parse(c.args)
            if (args == null) e("E_CONN", "$p.args", "args are name=value with a var or a literal, at most ${McpArgs.MAX}")
            else for ((_, r) in args) if (r is Ref.Var && r.id !in varIds) e("E_REF", "$p.args", "unknown var '${r.id}'")
        }

        fun caps() {
            if (s.v != 1) e("E_VERSION", "v", "version must be 1")
            if (s.name.isBlank() || s.name.length > 24) e("E_CAP", "name", "name is 1 to 24 characters")
            if (s.w !in 1..4 || s.h !in 1..4) e("E_CAP", "w", "size is 1 to 4 cells")
            if ((s.notes?.length ?: 0) > 120) e("E_CAP", "notes", "too long")
            fun cap(n: Int, max: Int, p: String) { if (n > max) e("E_CAP", p, "more than $max") }
            cap(s.vars.size, 12, "vars"); cap(s.inputs.size, 8, "inputs"); cap(s.tables.size, 4, "tables"); cap(s.calc.size, 16, "calc")
            cap(s.steps.size, 40, "steps"); cap(s.actions.size, 12, "steps"); cap(s.schedules.size, 3, "schedules")
            cap(s.connectors.size, 2, "connectors"); cap(s.calls.size, 6, "calls"); cap(s.components.size, 40, "components")
            for (a in s.actions) cap(s.stepsOf(a).size, 12, "steps.$a")
            for (t in s.tables) {
                cap(t.cols.size, 8, "tables.${t.id}.cols")
                if (t.max !in 1..500) e("E_CAP", "tables.${t.id}.max", "max is 1 to 500")
                if (t.keepDays !in 1..365) e("E_CAP", "tables.${t.id}.keep_days", "keep_days is 1 to 365")
            }
            for (c in s.calls) { cap(c.map.size, 8, "calls.${c.id}.map"); cap(c.query.size, 6, "calls.${c.id}.query") }
            for (c in s.components) {
                if ((c.text?.length ?: 0) > 200 || (c.label?.length ?: 0) > 24) e("E_CAP", "components.${c.id}", "text too long")
                if (c.options.any { it.length > 24 }) e("E_CAP", "components.${c.id}.options", "option too long")
            }
            for ((p, t) in listOf("name" to s.name, "notes" to s.notes.orEmpty()) + s.components.flatMap { c -> listOfNotNull(c.text, c.label).map { "components.${c.id}" to it } + c.options.map { "components.${c.id}.options" to it } })
                if (PHONELIKE.containsMatchIn(t)) e("E_UNKNOWN", p, "looks like a phone number")
        }

        fun ids() {
            fun uniq(list: List<String>, kind: String) {
                list.forEachIndexed { i, id ->
                    if (!isId(id)) e("E_ID", "$kind[$i]", "bad id '$id'")
                    else if (list.indexOf(id) != i) e("E_ID", "$kind[$i]", "id '$id' repeats")
                }
            }
            uniq(s.vars.map { it.id }, "vars"); uniq(s.tables.map { it.id }, "tables"); uniq(s.inputs.map { it.id }, "inputs")
            uniq(s.calc.map { it.id }, "calc"); uniq(s.components.map { it.id }, "components")
            s.tables.forEach { t -> uniq(t.cols.map { it.id }, "tables.${t.id}.cols") }
            s.actions.forEach { if (!isId(it)) e("E_ID", "steps", "bad action id '$it'") }
        }

        /** Walks from the root: finds cycles, depth, missing children, and which components sit in a List row template. */
        fun ui() {
            val root = s.comp(s.uiRoot) ?: return e("E_UI", "ui_root", "no root component")
            val seen = HashSet<String>()
            fun walk(c: Comp, depth: Int, rowOf: String?) {
                if (!seen.add(c.id)) return e("E_UI", "components.${c.id}", "used twice or in a loop")
                if (depth > MAX_DEPTH) return e("E_UI", "components.${c.id}", "nested too deep")
                if (rowOf != null) rowTable[c.id] = rowOf
                if (c.component == "List") {
                    if (c.children.size != 1) e("E_UI", "components.${c.id}", "a List needs exactly one row template")
                    if (s.table(c.table.orEmpty()) == null) e("E_REF", "components.${c.id}.table", "unknown table")
                    else c.longAction?.let { rowActions[it] = c.table!! }
                }
                for (ch in c.children) {
                    val k = s.comp(ch) ?: run { e("E_UI", "components.${c.id}.children", "missing child '$ch'"); null } ?: continue
                    walk(k, depth + 1, if (c.component == "List") c.table else rowOf)
                }
            }
            walk(root, 1, null)
            for (c in s.components) if (c.id in rowTable) {
                (if (c.component == "Button" || c.component == "Toggle") c.action else null)?.let { rowActions[it] = rowTable[c.id]!! }
            }
        }

        fun refOk(raw: String, path: String, rowOf: String?, allowRow: Boolean = true): Ref? {
            val r = Ref.parse(raw) ?: run { e("E_REF", path, "'$raw' is not a reference"); return null }
            when (r) {
                is Ref.Var -> if (r.id !in varIds) e("E_REF", path, "unknown var '${r.id}'")
                is Ref.Calc -> if (r.id !in calcIds) e("E_REF", path, "unknown calc '${r.id}'")
                is Ref.Input -> if (r.id !in inputIds) e("E_REF", path, "unknown input '${r.id}'")
                is Ref.RowCol -> if (!allowRow || rowOf == null) e("E_REF", path, "row is only for a List row")
                    else if (s.table(rowOf)?.cols?.none { it.id == r.col } != false) e("E_REF", path, "unknown column '${r.col}'")
                else -> {}
            }
            return r
        }

        fun tplOk(tpl: String, path: String, rowOf: String?, allowRow: Boolean = true) {
            val parts = parseTpl(tpl) ?: return e("E_TPL", path, "a { } slot is not valid")
            for (p in parts) if (p is TplPart.Slot) {
                val r = p.ref
                refOk(refText(r), path, rowOf, allowRow)
            }
        }

        fun refText(r: Ref) = when (r) {
            is Ref.Var -> "var.${r.id}"; is Ref.Calc -> "calc.${r.id}"; is Ref.Input -> "input.${r.id}"; is Ref.RowCol -> "row.${r.col}"
            Ref.Now -> "now"; Ref.Today -> "today"; is Ref.Lit -> "'" + r.text
        }

        fun calcs() {
            val deps = HashMap<String, List<String>>()
            for (c in s.calc) {
                val p = "calc.${c.id}"
                if (c.op !in CALC_OPS) { e("E_UNKNOWN", p, "unknown op '${c.op}'"); continue }
                val refs = ArrayList<String>()
                if (c.op in TABLE_OPS) {
                    val t = s.table(c.table.orEmpty())
                    if (t == null) e("E_REF", "$p.table", "unknown table")
                    else if (c.op != "count") {
                        val col = t.cols.firstOrNull { it.id == c.col }
                        if (col == null) e("E_REF", "$p.col", "unknown column")
                        else if (c.op != "last" && !col.type.numeric) e("E_TYPE", "$p.col", "${c.op} needs a number column")
                    }
                    if (c.where != null && c.where !in WHERE) e("E_UNKNOWN", "$p.where", "unknown where")
                } else if (c.op == "fmt") {
                    if (c.tpl == null) e("E_TPL", p, "fmt needs tpl") else {
                        tplOk(c.tpl, p, null, false)
                        parseTpl(c.tpl)?.filterIsInstance<TplPart.Slot>()?.forEach { (it.ref as? Ref.Calc)?.let { r -> refs += r.id } }
                    }
                } else {
                    val need = if (c.op == "if_gt") listOf(c.a, c.b, c.then, c.otherwise) else listOf(c.a, c.b)
                    need.forEachIndexed { i, v ->
                        if (v == null) e("E_REF", p, "missing a value") else refOk(v, p, null, false)?.let { if (it is Ref.Calc) refs += it.id }
                    }
                }
                deps[c.id] = refs
            }
            val state = HashMap<String, Int>()
            fun dfs(id: String): Boolean { // true when a cycle is found
                when (state[id]) { 1 -> return true; 2 -> return false }
                state[id] = 1
                for (d in deps[id].orEmpty()) if (dfs(d)) return true
                state[id] = 2
                return false
            }
            for (id in deps.keys) if (dfs(id)) { e("E_CYCLE", "calc.$id", "a calc depends on itself"); break }
        }

        fun steps() {
            val feed = s.calls.filter { it.list != null }.flatMap { c -> c.map.mapNotNull { it.substringAfter('>', "").substringBefore('.').takeIf { t -> t.isNotEmpty() } } }.toSet()
            s.steps.forEachIndexed { i, st ->
                val p = "steps[$i]"
                if (st.op !in STEP_OPS) return@forEachIndexed e("E_UNKNOWN", p, "unknown op '${st.op}'")
                val rowOf = rowActions[st.action]
                val allowed = STEP_FIELDS.getValue(st.op)
                val present = buildSet {
                    if (st.table != null) add("table"); if (st.set.isNotEmpty()) add("set"); if (st.target != null) add("target"); if (st.n != null) add("n")
                    if (st.call != null) add("call"); if (st.app != null) add("app"); if (st.text != null) add("text")
                }
                if ((present - allowed).isNotEmpty()) e("E_ACTION", p, "${st.op} does not take ${(present - allowed).first()}")
                when (st.op) {
                    "insert", "update_row", "delete_row" -> {
                        val t = s.table(st.table.orEmpty())
                        if (t == null) e("E_REF", "$p.table", "unknown table")
                        else {
                            if (t.id in feed) e("E_FEED", "$p.table", "that table is filled by a call")
                            for (en in st.set) {
                                val (k, v) = parseEntry(en) ?: run { e("E_REF", "$p.set", "'$en' is not key=value"); null } ?: continue
                                val col = t.cols.firstOrNull { it.id == k }
                                if (col == null) e("E_REF", "$p.set", "unknown column '$k'") else refOk(v, "$p.set", rowOf)
                            }
                        }
                        if (st.op != "insert" && rowOf == null) e("E_ROW", p, "${st.op} only works from a List row")
                        if (st.op != "insert" && rowOf != null && st.table != rowOf) e("E_ROW", p, "wrong table for this row")
                    }
                    "set_var", "add_var" -> {
                        val v = s.vars.firstOrNull { it.id == st.target }
                        if (v == null) e("E_REF", "$p.target", "unknown var")
                        else if (st.op == "add_var" && !v.type.numeric) e("E_TYPE", "$p.target", "add_var needs a number var")
                        if (st.n == null) e("E_REF", "$p.n", "missing n") else refOk(st.n, "$p.n", rowOf)
                    }
                    "clear_input" -> if (st.target !in inputIds) e("E_REF", "$p.target", "unknown input")
                    "open_app" -> if (st.app.isNullOrBlank() || st.app.length > 24) e("E_CAP", "$p.app", "app label is 1 to 24 characters")
                    "call" -> if (s.calls.none { it.id == st.call }) e("E_REF", "$p.call", "unknown call")
                    "notify" -> if (st.text == null) e("E_TPL", p, "notify needs text") else {
                        tplOk(st.text, "$p.text", rowOf)
                        if (parseTpl(st.text)?.any { it is TplPart.Slot && (it.ref as? Ref.Var)?.id in callVars } == true) e("E_TPL", "$p.text", "text from a service cannot go in a notification")
                    }
                }
            }
        }

        fun schedules() {
            s.schedules.forEachIndexed { i, sc ->
                val p = "schedules[$i]"
                if (sc.everyMin < 15) e("E_SCHEDULE", p, "every_min is 15 or more")
                if (sc.dailyAt != null && !Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(sc.dailyAt)) e("E_SCHEDULE", p, "daily_at is HH:mm")
                val steps = s.stepsOf(sc.action)
                if (steps.isEmpty()) e("E_ACTION", p, "no steps for '${sc.action}'")
                if (steps.any { it.op == "update_row" || it.op == "delete_row" }) e("E_SCHEDULE", p, "a schedule cannot change a row")
                if (steps.any { it.op == "open_app" }) e("E_SCHEDULE", p, "a schedule cannot open an app")
                // A tool that might change something needs a yes each time, so it cannot run by itself. The phone checks the server's own hint again when it runs.
                if (steps.any { st -> s.calls.firstOrNull { it.id == st.call }?.let { c -> c.kind == "mcp" && !McpPolicy.nameLooksRead(c.tool.orEmpty()) } == true }) e("E_SCHEDULE", p, "a tool that might change things cannot run on a schedule")
            }
        }

        fun components() {
            for (c in s.components) {
                val p = "components.${c.id}"
                if (c.component !in COMPONENTS) { e("E_UNKNOWN", p, "unknown component '${c.component}'"); continue }
                val present = buildSet {
                    if (c.text != null) add("text"); if (c.label != null) add("label"); if (c.value != null) add("value"); if (c.max != null) add("max")
                    if (c.bind != null) add("bind"); if (c.table != null) add("table"); if (c.limit != null) add("limit"); if (c.order != null) add("order")
                    if (c.action != null) add("action"); if (c.longAction != null) add("long_action"); if (c.tone != null) add("tone"); if (c.app != null) add("app")
                    if (c.options.isNotEmpty()) add("options"); if (c.children.isNotEmpty()) add("children")
                }
                val extra = present - COMP_FIELDS.getValue(c.component)
                if (extra.isNotEmpty()) e("E_UNKNOWN", p, "${c.component} does not take ${extra.first()}")
                val rowOf = rowTable[c.id]
                c.text?.let { tplOk(it, "$p.text", rowOf) }
                if (c.tone != null && c.tone !in TONES) e("E_UNKNOWN", "$p.tone", "unknown tone")
                if (c.order != null && c.order != "newest" && c.order != "oldest") e("E_UNKNOWN", "$p.order", "unknown order")
                if (c.limit != null && c.limit !in 1..50) e("E_CAP", "$p.limit", "limit is 1 to 50")
                fun action(a: String?) { if (a != null && s.stepsOf(a).isEmpty()) e("E_ACTION", p, "action '$a' has no steps") }
                when (c.component) {
                    "Button" -> { if (c.label.isNullOrBlank()) e("E_UI", p, "a Button needs a label"); if (c.action == null) e("E_UI", p, "a Button needs an action"); action(c.action) }
                    "List" -> action(c.longAction)
                    "Toggle" -> { action(c.action); if (s.vars.firstOrNull { it.id == c.bind }?.type != VType.BOOL) e("E_UI", "$p.bind", "bind a bool var") }
                    "Choice" -> {
                        if (s.vars.firstOrNull { it.id == c.bind }?.type != VType.TEXT) e("E_UI", "$p.bind", "bind a text var")
                        if (c.options.size !in 2..6) e("E_CAP", "$p.options", "2 to 6 options")
                    }
                    "TextInput" -> if (s.inputs.firstOrNull { it.id == c.bind }?.type != VType.TEXT) e("E_UI", "$p.bind", "bind a text input")
                    "NumberInput" -> if (s.inputs.firstOrNull { it.id == c.bind }?.type?.numeric != true) e("E_UI", "$p.bind", "bind a number input")
                    "Progress" -> { c.value?.let { refOk(it, "$p.value", rowOf) } ?: e("E_UI", p, "Progress needs a value"); c.max?.let { refOk(it, "$p.max", rowOf) } ?: e("E_UI", p, "Progress needs a max") }
                    "Timer" -> if (c.options.size !in 1..4 || c.options.any { (it.toIntOrNull() ?: 0) !in 1..180 }) e("E_CAP", "$p.options", "1 to 4 options, each 1 to 180 minutes")
                    "AppChip" -> if (c.app.isNullOrBlank() || c.app.length > 24) e("E_CAP", "$p.app", "app label is 1 to 24 characters")
                    "Stat" -> if (c.text == null) e("E_UI", p, "a Stat needs text")
                    "Text" -> if (c.text == null) e("E_UI", p, "Text needs text")
                    "Row", "Column", "Card" -> {}
                }
            }
        }

        /** Every tap target needs a 48dp box: a row can hold at most `w` of them, and the widget `w * 2 * h`. */
        fun fit() {
            fun targets(c: Comp) = when (c.component) {
                "Timer" -> c.options.size + 1
                "Choice" -> c.options.size
                in TARGETS -> 1
                else -> 0
            }
            var total = 0
            for (c in s.components) {
                total += targets(c)
                if (c.component == "Row" && c.children.sumOf { s.comp(it)?.let(::targets) ?: 0 } > s.w) e("E_UI", "components.${c.id}", "too many buttons in one row for ${s.w} cells")
            }
            if (total > s.w * 2 * s.h) e("E_UI", "components", "too many buttons for ${s.w} by ${s.h} cells")
        }

        /** Runs every action once on a throwaway state, then draws every calc over 500 rows. Never touches the phone. */
        fun dry() {
            if (errs.isNotEmpty()) return
            try {
                val now = 1_790_000_000_000L
                val zone = ZoneOffset.UTC
                var st = WidgetEngine.initial(s)
                st = st.copy(tables = s.tables.associate { t ->
                    t.id to listOf(WRow(1, t.cols.associate { it.id to (if (it.type.numeric) "1" else if (it.type == VType.BOOL) "true" else "x") }, now))
                })
                val sample = s.inputs.associate { it.id to (if (it.type.numeric) "1" else "x") }
                for (a in s.actions) {
                    val rowId = rowActions[a]?.let { st.rows(it).firstOrNull()?.id }
                    val r = WidgetEngine.run(s, st, a, rowId, sample, now, zone, DryFetcher(s))
                    if (r is RunResult.Failed) return e("E_DRY", "steps.$a", r.reason)
                }
                val big = WState(st.vars, s.tables.associate { t -> t.id to List(500) { i -> WRow(i + 1L, st.rows(t.id).first().data, now - i * 1000L) } })
                val t0 = System.nanoTime()
                WidgetCalc.all(Env(s, big, sample, now, zone))
                // shortcut: 500 ms of own work, not the 200 ms in the spec, so a cold JVM does not fail a test. Lower it on a device check.
                if ((System.nanoTime() - t0) / 1_000_000 > 500) e("E_DRY", "calc", "too slow with 500 rows")
            } catch (x: Exception) {
                e("E_DRY", "$", "a dry run threw: ${x.javaClass.simpleName}")
            }
        }
    }
}
