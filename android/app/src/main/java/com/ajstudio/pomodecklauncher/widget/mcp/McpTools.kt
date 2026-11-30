package com.ajstudio.pomodecklauncher.widget.mcp

import org.json.JSONArray
import org.json.JSONObject

/** One tool a server offers. [schema] is the input schema as JSON text. [on] is the person's tick: only ticked tools go to a widget build. */
class McpTool(val name: String, val description: String, val schema: String, val readOnlyHint: Boolean, val on: Boolean = false, val output: String = "") {
    fun withOn(on: Boolean) = McpTool(name, description, schema, readOnlyHint, on, output)
}

object McpTools {
    const val MAX_TOOLS = 50
    const val MAX_DESC = 200
    const val MAX_SCHEMA = 2000
    const val MAX_OUTPUT = 1000
    /** The most tools a person may tick for widgets. */
    const val MAX_ON = 3
    val NAME_RE = Regex("^[A-Za-z0-9_.-]{1,64}$")
    private val BIDI = setOf('\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '\u2066', '\u2067', '\u2068', '\u2069')

    /** What a server's `tools/list` result holds. Null when there is no list. Server text is cleaned: control and direction marks out, cut short. */
    fun parse(result: JSONObject): List<McpTool>? {
        val arr = result.optJSONArray("tools") ?: return null
        val out = ArrayList<McpTool>()
        for (i in 0 until arr.length()) {
            if (out.size >= MAX_TOOLS) break
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name")
            if (!NAME_RE.matches(name)) continue
            val schema = o.optJSONObject("inputSchema")?.toString()?.takeIf { it.length <= MAX_SCHEMA } ?: """{"type":"object"}"""
            val hint = o.optJSONObject("annotations")?.opt("readOnlyHint") == true
            val outSchema = o.optJSONObject("outputSchema")?.toString()?.takeIf { it.length <= MAX_OUTPUT }.orEmpty()
            out += McpTool(name, clean(o.optString("description")), schema, hint, output = outSchema)
        }
        return out
    }

    private fun clean(s: String) = s.map { if (it.isISOControl() || it in BIDI) ' ' else it }.joinToString("").replace(Regex(" +"), " ").trim().take(MAX_DESC)

    fun encode(tools: List<McpTool>): String = JSONArray().also { a ->
        for (t in tools) a.put(JSONObject().put("n", t.name).put("d", t.description).put("s", t.schema).put("r", t.readOnlyHint).put("on", t.on).put("o", t.output))
    }.toString()

    /** Reads what [encode] wrote. Anything else is an empty list. */
    fun decode(text: String?): List<McpTool> {
        val a = try { JSONArray(text ?: return emptyList()) } catch (_: Exception) { return emptyList() }
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val n = o.optString("n").takeIf { NAME_RE.matches(it) } ?: return@mapNotNull null
            McpTool(n, o.optString("d").take(MAX_DESC), o.optString("s").takeIf { it.length <= MAX_SCHEMA && it.isNotEmpty() } ?: "{}", o.optBoolean("r"), o.optBoolean("on"), o.optString("o").takeIf { it.length <= MAX_OUTPUT }.orEmpty())
        }
    }

    fun toolsKey(connId: String) = "w.mcp.$connId"
}

/** Which tools may run without asking. Annotations are only hints, so the name has to read like a read too. */
object McpPolicy {
    private val READ = setOf("get", "list", "read", "search", "find", "fetch")
    private val WRITE = setOf(
        "create", "update", "delete", "send", "post", "write", "remove", "set", "run", "exec", "execute", "trigger", "sync", "drop", "put", "patch",
        "add", "insert", "edit", "move", "rename", "reset", "clear", "kill", "stop", "start", "restart", "deploy", "publish", "approve", "cancel", "pay", "buy",
    )

    private fun words(name: String): List<String> =
        name.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }.map { it.lowercase() }

    /** Starts with a reading word and holds no writing word anywhere. */
    fun nameLooksRead(name: String): Boolean {
        val w = words(name)
        return w.isNotEmpty() && w[0] in READ && w.none { it in WRITE }
    }

    /** Read only means the server says so (a real `true`) and the name reads like a read. A tool we do not know is not read only. */
    fun readOnly(t: McpTool?): Boolean = t != null && t.readOnlyHint && nameLooksRead(t.name)

    fun needsConfirm(t: McpTool?): Boolean = !readOnly(t)
}
