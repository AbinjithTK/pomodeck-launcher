package com.ajstudio.pomodecklauncher.widget.connector

import com.ajstudio.pomodecklauncher.widget.CallDef
import com.ajstudio.pomodecklauncher.widget.VType
import com.ajstudio.pomodecklauncher.widget.WidgetCalc
import com.ajstudio.pomodecklauncher.widget.isId
import org.json.JSONArray
import org.json.JSONObject

/** What a call brought back, after the `map` rules: values for vars, and whole lists of rows for feed tables. */
class Mapped(val vars: Map<String, String>, val rows: Map<String, List<Map<String, String>>>)

/** One `map` entry: where to read (a JSON pointer) and where to put it. [table] is null for a var target. */
data class MapEntry(val ptr: String, val table: String?, val target: String, val type: VType)

/** Reads only what the `map` rules name and drops the rest. Pointers follow RFC 6901. Nothing here runs or shows the body. */
object JsonMap {
    /** The value at [ptr], or null when it is missing or JSON null. A missing list index or a text where an object should be is missing, never an error. */
    fun pointer(root: Any?, ptr: String): Any? {
        if (ptr.isEmpty()) return root
        if (!ptr.startsWith("/")) return null
        var cur: Any? = root
        for (raw in ptr.substring(1).split("/")) {
            val key = raw.replace("~1", "/").replace("~0", "~")
            cur = when (cur) {
                is JSONObject -> if (cur.has(key)) cur.get(key) else return null
                is JSONArray -> { val i = key.toIntOrNull()?.takeIf { it >= 0 && key == it.toString() } ?: return null; if (i < cur.length()) cur.get(i) else return null }
                else -> return null
            }
        }
        return if (cur === JSONObject.NULL) null else cur
    }

    /** `/pointer>var.id:type` or `/pointer>table.col:type`. Null when it is not that shape. */
    fun parseEntry(e: String): MapEntry? {
        val gt = e.indexOf('>')
        if (gt < 0) return null
        val ptr = e.substring(0, gt)
        if (ptr.isNotEmpty() && !ptr.startsWith("/")) return null
        val rest = e.substring(gt + 1)
        val colon = rest.lastIndexOf(':')
        if (colon < 0) return null
        val type = VType.of(rest.substring(colon + 1)) ?: return null
        val parts = rest.substring(0, colon).split(".")
        return when {
            parts.size == 2 && parts[0] == "var" && isId(parts[1]) -> MapEntry(ptr, null, parts[1], type)
            parts.size == 2 && isId(parts[0]) && isId(parts[1]) && parts[0] != "var" -> MapEntry(ptr, parts[0], parts[1], type)
            else -> null
        }
    }

    /**
     * Applies a call's `map` to a parsed answer. Without `list`, every target is a var and every value must be there with the right type.
     * With `list`, every target is a column of one table and item fields that are missing become the zero of their type.
     * Returns null for an answer that is not what the spec expects, so the caller keeps what it had.
     */
    fun apply(root: Any, call: CallDef, maxRows: Map<String, Int>): Mapped? {
        val entries = call.map.map { parseEntry(it) ?: return null }
        if (call.list == null) {
            val vars = LinkedHashMap<String, String>()
            for (e in entries) {
                if (e.table != null) return null
                vars[e.target] = scalar(pointer(root, e.ptr), e.type) ?: return null
            }
            return Mapped(vars, emptyMap())
        }
        val items = pointer(root, call.list) as? JSONArray ?: return null
        val table = entries.firstOrNull()?.table ?: return null
        if (entries.any { it.table != table }) return null
        val cap = (maxRows[table] ?: 500).coerceIn(1, 500)
        val rows = ArrayList<Map<String, String>>()
        for (i in 0 until minOf(items.length(), cap)) {
            val item = items.opt(i)
            rows += entries.associate { e -> e.target to (scalar(pointer(item, e.ptr), e.type) ?: zero(e.type)) }
        }
        return Mapped(emptyMap(), mapOf(table to rows))
    }

    private fun zero(t: VType) = when (t) { VType.TEXT -> ""; VType.BOOL -> "false"; else -> "0" }

    /** A JSON scalar as text of the wanted type, or null when it does not fit. Text is cut to 200 and cleaned of control and direction marks. */
    private fun scalar(v: Any?, t: VType): String? = when (t) {
        VType.TEXT -> when (v) { is String, is Number, is Boolean -> clean(v.toString()); else -> null }
        VType.NUM, VType.INT -> when (v) {
            is Number -> WidgetCalc.numText(v.toDouble())
            is String -> v.trim().toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() }?.let { WidgetCalc.numText(it) }
            else -> null
        }
        VType.BOOL -> when (v) { is Boolean -> v.toString(); is String -> v.trim().lowercase().takeIf { it == "true" || it == "false" }; else -> null }
    }

    private fun clean(s: String) = s.filter { !it.isISOControl() && it !in BIDI }.trim().take(200)
    private val BIDI = setOf('\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '\u2066', '\u2067', '\u2068', '\u2069')
}
