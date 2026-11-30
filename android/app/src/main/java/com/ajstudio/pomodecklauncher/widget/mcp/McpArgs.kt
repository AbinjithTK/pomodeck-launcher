package com.ajstudio.pomodecklauncher.widget.mcp

import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.Ref
import com.ajstudio.pomodecklauncher.widget.WidgetCalc
import org.json.JSONObject

/**
 * The arguments of a tool call. Same rule as an http call: only vars, literals, `now` and `today` may leave the phone.
 * Entries, rows, inputs and totals never do. Names are plain; at most six.
 */
object McpArgs {
    const val MAX = 6
    const val MAX_VALUE = 200
    private val NAME_RE = Regex("^[A-Za-z][A-Za-z0-9_]{0,39}$")

    /** `name=ref` lines as pairs, or null when any line is not allowed. */
    fun parse(entries: List<String>): List<Pair<String, Ref>>? {
        if (entries.size > MAX) return null
        val out = ArrayList<Pair<String, Ref>>()
        for (e in entries) {
            val i = e.indexOf('=')
            if (i <= 0) return null
            val name = e.substring(0, i)
            if (!NAME_RE.matches(name) || out.any { it.first == name }) return null
            val ref = Ref.parse(e.substring(i + 1)) ?: return null
            if (ref !is Ref.Var && ref !is Ref.Lit && ref !is Ref.Now && ref !is Ref.Today) return null
            out += name to ref
        }
        return out
    }

    /**
     * The JSON object sent as `arguments`. Values follow the type the tool's schema gives each name (integer, number, boolean, else text).
     * Null when a line is not allowed, a value does not fit its type, or the tool lists its fields and a name is not one of them.
     */
    fun build(entries: List<String>, env: Env, tool: McpTool?): JSONObject? {
        val pairs = parse(entries) ?: return null
        val props = try { JSONObject(tool?.schema ?: "{}").optJSONObject("properties") } catch (_: Exception) { null }
        val o = JSONObject()
        for ((name, ref) in pairs) {
            val text = WidgetCalc.read(ref, env).take(MAX_VALUE)
            if (props != null && props.length() > 0 && !props.has(name)) return null
            when (props?.optJSONObject(name)?.optString("type")) {
                "integer" -> o.put(name, text.trim().toLongOrNull() ?: return null)
                "number" -> o.put(name, text.trim().toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() } ?: return null)
                "boolean" -> o.put(name, text.trim().lowercase().let { if (it == "true") true else if (it == "false") false else return null })
                else -> o.put(name, text)
            }
        }
        return o
    }
}
