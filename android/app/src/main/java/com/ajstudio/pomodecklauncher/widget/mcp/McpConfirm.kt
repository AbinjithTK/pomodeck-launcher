package com.ajstudio.pomodecklauncher.widget.mcp

import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorStore
import com.ajstudio.pomodecklauncher.widget.connector.Meta
import org.json.JSONObject

/** What the confirm card says: one title and one line per argument, in plain words. Nothing is hidden and nothing is added. */
class ConfirmAsk(val title: String, val lines: List<String>)

object McpConfirm {
    /** The words for one tool call: which tool, on which server, and the exact arguments that will be sent. Values over 80 characters are shown cut. */
    fun describe(host: String, tool: String, args: JSONObject): ConfirmAsk {
        val lines = args.keys().asSequence().toList().sorted().map { k -> "$k: ${show(args.opt(k))}" }
        return ConfirmAsk(
            "Ask $host to run \"$tool\"?",
            if (lines.isEmpty()) listOf("It sends nothing else.") else listOf("It will send:") + lines,
        )
    }

    private fun show(v: Any?): String {
        val s = v.toString()
        return if (s.length > 80) s.take(80) + "..." else s.ifEmpty { "(empty)" }
    }

    /**
     * The calls that action would make which need a yes first: every `kind: mcp` call step whose tool is not read only.
     * A call whose arguments cannot be built is left out here; the runner will refuse it with its own plain line.
     */
    fun pending(spec: WidgetSpec, action: String, env: Env, conns: ConnectorStore, meta: Meta): List<ConfirmAsk> {
        val out = ArrayList<ConfirmAsk>()
        val seen = HashSet<String>()
        for (st in spec.stepsOf(action)) {
            if (st.op != "call" || !seen.add(st.call.orEmpty())) continue
            val call = spec.calls.firstOrNull { it.id == st.call } ?: continue
            if (call.kind != "mcp") continue
            val conn = spec.connectors.firstOrNull { it.id == call.conn }?.ref?.let { conns.connection(it) }?.takeIf { it.kind == Connection.MCP } ?: continue
            val tool = McpTools.decode(meta.get(McpTools.toolsKey(conn.id))).firstOrNull { it.name == call.tool }
            if (!McpPolicy.needsConfirm(tool)) continue
            val args = McpArgs.build(call.args, env, tool) ?: continue
            out += describe(conn.host, call.tool.orEmpty(), args)
        }
        return out
    }
}
