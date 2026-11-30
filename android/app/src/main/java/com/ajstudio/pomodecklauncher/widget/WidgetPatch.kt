package com.ajstudio.pomodecklauncher.widget

import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneId

/**
 * A change to a widget as a closed list of small operations, never code. The ops run on a copy of the spec's JSON, in the
 * order written, and the WHOLE result goes through [WidgetValidator], so nothing the validator refuses can get in.
 * Any problem refuses the whole patch (all or nothing).
 *
 * shortcut: the small op list from plan review 7 (size, rename, var start value, component add/set/remove, calc add/set).
 * Tables, vars, steps, schedules, connectors and calls can only come from a full build. Add ops here when a slice needs them.
 */
object WidgetPatch {
    const val MAX_BYTES = 2048
    const val MAX_OPS = 12

    class Applied(val json: String, val spec: WidgetSpec, val note: String)
    sealed class Result {
        class Ok(val applied: Applied) : Result()
        class Refused(val errors: List<SpecError>) : Result()
    }

    private val COMP_FIELDS = setOf("text", "label", "value", "max", "bind", "table", "limit", "order", "action", "long_action", "tone", "app", "options")
    private val COMP_NEW_KEYS = COMP_FIELDS + setOf("id", "component", "children")
    private val CALC_FIELDS = setOf("table", "col", "where", "a", "b", "tpl", "then", "else")
    private val CALC_NEW_KEYS = CALC_FIELDS + setOf("id", "op")

    /** Applies [patch] to [specJson]. [specJson] must be a spec that already passed the validator. */
    fun apply(specJson: String, patch: String): Result {
        fun refuse(code: String, path: String, why: String) = Result.Refused(listOf(SpecError(code, path, why)))
        if (patch.toByteArray(Charsets.UTF_8).size > MAX_BYTES) return refuse("E_PATCH", "$", "patch is too big")
        val p = parseJsonObject(patch) ?: return refuse("E_PATCH", "$", "not a JSON object")
        if (p.keys().asSequence().any { it != "v" && it != "ops" }) return refuse("E_PATCH_OP", "$", "unknown key")
        if (p.optInt("v", -1) != 1) return refuse("E_PATCH", "v", "v must be 1")
        val ops = p.optJSONArray("ops") ?: return refuse("E_PATCH", "ops", "no ops")
        if (ops.length() == 0 || ops.length() > MAX_OPS) return refuse("E_PATCH", "ops", "1 to $MAX_OPS ops")
        val spec = parseJsonObject(specJson) ?: return refuse("E_JSON", "$", "spec is not JSON")
        val notes = ArrayList<String>()
        try {
            for (i in 0 until ops.length()) {
                val op = ops.optJSONObject(i) ?: throw SpecError("E_PATCH_OP", "ops[$i]", "expected an object")
                notes += one(spec, op, "ops[$i]")
            }
        } catch (e: SpecError) { return Result.Refused(listOf(e)) }
        val out = spec.toString()
        val v = WidgetValidator.validate(out)
        val s = v.spec
        if (!v.ok || s == null) return Result.Refused(v.errors)
        return Result.Ok(Applied(out, s, notes.distinct().joinToString(". ").take(120)))
    }

    private fun keys(o: JSONObject, allowed: Set<String>, path: String) {
        for (k in o.keys()) if (k !in allowed) throw SpecError("E_PATCH_OP", "$path.$k", "key not allowed")
    }

    private fun find(arr: JSONArray?, id: String): JSONObject? {
        arr ?: return null
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { if (it.optString("id") == id) return it }
        return null
    }

    private fun remove(arr: JSONArray, id: String) {
        for (i in 0 until arr.length()) if (arr.optJSONObject(i)?.optString("id") == id) { arr.remove(i); return }
    }

    private fun one(spec: JSONObject, op: JSONObject, p: String): String {
        val name = op.optString("op")
        fun need(vararg k: String) { for (x in k) if (!op.has(x)) throw SpecError("E_PATCH_OP", "$p.$x", "missing '$x'") }
        when (name) {
            "set_size" -> {
                keys(op, setOf("op", "w", "h"), p); need("w", "h")
                val w = op.optInt("w", 0); val h = op.optInt("h", 0)
                if (w !in 1..4 || h !in 1..4) throw SpecError("E_PATCH_OP", p, "size is 1 to 4 each way")
                spec.put("w", w).put("h", h)
                return "Made it $w by $h"
            }
            "rename" -> {
                keys(op, setOf("op", "name"), p); need("name")
                val n = op.optString("name").trim()
                if (n.isEmpty() || n.length > 24) throw SpecError("E_PATCH_OP", p, "name is 1 to 24 characters")
                spec.put("name", n)
                return "Renamed to $n"
            }
            "set_var_init" -> {
                keys(op, setOf("op", "id", "init"), p); need("id", "init")
                val v = find(spec.optJSONArray("vars"), op.optString("id")) ?: throw SpecError("E_PATCH_REF", "$p.id", "no such value")
                v.put("init", op.get("init").toString())
                return "Changed ${op.optString("id")}"
            }
            "add_component" -> {
                keys(op, setOf("op", "parent", "at", "comp"), p); need("parent", "comp")
                val comps = spec.optJSONArray("components") ?: throw SpecError("E_PATCH_REF", p, "no components")
                val parentId = op.optString("parent").let { if (it == "root") spec.optString("ui_root") else it }
                val parent = find(comps, parentId) ?: throw SpecError("E_PATCH_REF", "$p.parent", "no such component")
                val c = op.optJSONObject("comp") ?: throw SpecError("E_PATCH_OP", "$p.comp", "expected an object")
                keys(c, COMP_NEW_KEYS, "$p.comp")
                val id = c.optString("id")
                if (!isId(id) || c.optString("component").isEmpty()) throw SpecError("E_PATCH_OP", "$p.comp", "needs an id and a component")
                if (find(comps, id) != null) throw SpecError("E_PATCH_REF", "$p.comp.id", "'$id' already exists")
                comps.put(JSONObject(c.toString()))
                val kids = parent.optJSONArray("children") ?: JSONArray().also { parent.put("children", it) }
                val at = op.optInt("at", kids.length()).coerceIn(0, kids.length())
                val list = (0 until kids.length()).map { kids.get(it) }.toMutableList().also { it.add(at, id) }
                parent.put("children", JSONArray(list))
                return "Added ${c.optString("label").ifBlank { c.optString("component") }.lowercase().take(30)}"
            }
            "set_component" -> {
                keys(op, setOf("op", "id", "fields"), p); need("id", "fields")
                val c = find(spec.optJSONArray("components"), op.optString("id")) ?: throw SpecError("E_PATCH_REF", "$p.id", "no such component")
                val f = op.optJSONObject("fields") ?: throw SpecError("E_PATCH_OP", "$p.fields", "expected an object")
                keys(f, COMP_FIELDS, "$p.fields")
                for (k in f.keys()) c.put(k, f.get(k))
                return "Changed the ${c.optString("label").ifBlank { c.optString("component") }.lowercase().take(30)}"
            }
            "remove_component" -> {
                keys(op, setOf("op", "id"), p); need("id")
                val id = op.optString("id")
                val comps = spec.optJSONArray("components") ?: throw SpecError("E_PATCH_REF", p, "no components")
                if (id == spec.optString("ui_root")) throw SpecError("E_PATCH_OP", "$p.id", "the top piece stays")
                val c = find(comps, id) ?: throw SpecError("E_PATCH_REF", "$p.id", "no such component")
                val label = c.optString("label").ifBlank { c.optString("component") }.lowercase().take(30)
                fun drop(cid: String) {
                    val k = find(comps, cid) ?: return
                    k.optJSONArray("children")?.let { a -> for (i in 0 until a.length()) drop(a.optString(i)) }
                    remove(comps, cid)
                }
                drop(id)
                for (i in 0 until comps.length()) comps.optJSONObject(i)?.optJSONArray("children")?.let { a ->
                    comps.optJSONObject(i).put("children", JSONArray((0 until a.length()).map { a.get(it) }.filter { it != id }))
                }
                return "Removed $label"
            }
            "add_calc" -> {
                keys(op, setOf("op", "calc"), p); need("calc")
                val c = op.optJSONObject("calc") ?: throw SpecError("E_PATCH_OP", "$p.calc", "expected an object")
                keys(c, CALC_NEW_KEYS, "$p.calc")
                val calcs = spec.optJSONArray("calc") ?: JSONArray().also { spec.put("calc", it) }
                if (!isId(c.optString("id")) || c.optString("op").isEmpty()) throw SpecError("E_PATCH_OP", "$p.calc", "needs an id and an op")
                if (find(calcs, c.optString("id")) != null) throw SpecError("E_PATCH_REF", "$p.calc.id", "'${c.optString("id")}' already exists")
                calcs.put(JSONObject(c.toString()))
                return "Added a calculation"
            }
            "set_calc" -> {
                keys(op, setOf("op", "id", "fields"), p); need("id", "fields")
                val c = find(spec.optJSONArray("calc"), op.optString("id")) ?: throw SpecError("E_PATCH_REF", "$p.id", "no such calculation")
                val f = op.optJSONObject("fields") ?: throw SpecError("E_PATCH_OP", "$p.fields", "expected an object")
                keys(f, CALC_FIELDS, "$p.fields")
                for (k in f.keys()) c.put(k, f.get(k))
                return "Changed a calculation"
            }
            else -> throw SpecError("E_PATCH_OP", p, "unknown op")
        }
    }
}

/** What a change would hide: entries in a table or column the new spec no longer has. Plain words, with a count. */
class Drop(val label: String, val count: Int)

/**
 * The compatibility check before a spec change is saved (all-or-nothing): a value, input or column may not change type, and
 * anything that would stop showing entries is listed in [Check.drops] so the person is asked first. A shadow run of every
 * action on a COPY of the state catches a spec that would fail at the first tap. Nothing is written.
 */
object ChangeCheck {
    class Check(val errors: List<SpecError>, val drops: List<Drop>) { val ok get() = errors.isEmpty() }

    fun check(old: WidgetSpec, new: WidgetSpec, state: WState, now: Long = 0L): Check {
        val errs = ArrayList<SpecError>()
        for (ov in old.vars) new.vars.firstOrNull { it.id == ov.id }?.let { if (it.type != ov.type) errs += SpecError("E_PATCH_TYPE", "vars.${ov.id}", "type cannot change") }
        for (oi in old.inputs) new.inputs.firstOrNull { it.id == oi.id }?.let { if (it.type != oi.type) errs += SpecError("E_PATCH_TYPE", "inputs.${oi.id}", "type cannot change") }
        val drops = ArrayList<Drop>()
        for (ot in old.tables) {
            val rows = state.rows(ot.id)
            val nt = new.table(ot.id)
            if (nt == null) { if (rows.isNotEmpty()) drops += Drop(ot.id, rows.size); continue }
            for (oc in ot.cols) {
                val nc = nt.cols.firstOrNull { it.id == oc.id }
                if (nc != null && nc.type != oc.type) errs += SpecError("E_PATCH_TYPE", "tables.${ot.id}.${oc.id}", "type cannot change")
                if (nc == null) { val n = rows.count { it.data[oc.id].orEmpty().isNotBlank() }; if (n > 0) drops += Drop("${ot.id}.${oc.id}", n) }
            }
        }
        for (ov in old.vars) if (new.vars.none { it.id == ov.id } && state.vars[ov.id].orEmpty().let { it.isNotBlank() && it != ov.init }) drops += Drop(ov.id, 1)
        if (errs.isEmpty()) {
            // Shadow run on a copy: the engine returns a new state and writes nothing.
            val copy = WState(state.vars + new.vars.filter { it.id !in state.vars }.associate { it.id to it.init }, state.tables)
            for (a in new.actions) {
                if (WidgetSchedule.hasCall(new, a)) continue
                val r = WidgetEngine.run(new, copy, a, null, emptyMap(), now, ZoneId.of("UTC"))
                if (r is RunResult.Failed && r.code != "E_ROW") errs += SpecError("E_RUN", "steps.$a", r.reason)
            }
        }
        return Check(errs, drops)
    }
}
