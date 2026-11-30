package com.ajstudio.pomodecklauncher.widget.mcp

import com.ajstudio.pomodecklauncher.data.KeyVault
import com.ajstudio.pomodecklauncher.data.KeyVaultException
import com.ajstudio.pomodecklauncher.widget.CallDef
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import com.ajstudio.pomodecklauncher.widget.connector.CallCaps
import com.ajstudio.pomodecklauncher.widget.connector.CallFetcher
import com.ajstudio.pomodecklauncher.widget.connector.CallOutcome
import com.ajstudio.pomodecklauncher.widget.connector.ConnFail
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorStore
import com.ajstudio.pomodecklauncher.widget.connector.JsonMap
import com.ajstudio.pomodecklauncher.widget.connector.Meta
import com.ajstudio.pomodecklauncher.widget.connector.Resolver
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneId

/**
 * Runs the `kind: mcp` calls of one widget. A tool that is not read only runs only when [confirmed] is true, which the app sets
 * after the person pressed Run on the confirm card for this very run. A scheduled or lazy refresh is never confirmed, so a tool that
 * might change something cannot run by itself. The result goes through the same `map` rules as an http answer and never to a model.
 */
class McpRunner(
    private val widgetId: String,
    private val spec: WidgetSpec,
    private val conns: ConnectorStore,
    private val vault: KeyVault,
    private val meta: Meta,
    private val resolver: Resolver,
    private val transport: McpTransport,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val confirmed: Boolean = false,
) : CallFetcher {
    override fun fetch(call: CallDef, env: Env): CallOutcome {
        val conn = connection(call) ?: return fail(ConnFail.NEEDS_CONN)
        val tool = McpTools.decode(meta.get(McpTools.toolsKey(conn.id))).firstOrNull { it.name == call.tool }
        if (McpPolicy.needsConfirm(tool) && !confirmed) return fail(ConnFail.NEEDS_OK)
        val args = McpArgs.build(call.args, env, tool) ?: return fail(ConnFail.ADDRESS)
        val secret = when {
            conn.auth == "none" -> null
            !conn.hasKey -> return fail(ConnFail.KEY)
            else -> try { vault.read(conn.id, conn.secretEnc) } catch (_: KeyVaultException) { return fail(ConnFail.KEY) }
        }
        val now = env.now
        val day = CallCaps.day(now, zone)
        val mine = "w.mcp.day.$widgetId"; val all = "w.calls.all"; val at = "w.callat.$widgetId.${call.id}"
        if (CallCaps.count(meta.get(mine), day) >= PER_WIDGET_DAY) return fail(ConnFail.CAP_DAY)
        CallCaps.check(0, CallCaps.count(meta.get(all), day), meta.get(at)?.toLongOrNull(), now)?.let { return fail(it) }
        // The attempt counts even if it fails, so a broken server cannot be hammered.
        meta.put(mine, CallCaps.bump(meta.get(mine), day)); meta.put(all, CallCaps.bump(meta.get(all), day)); meta.put(at, now.toString())
        val result = when (val r = McpClient(conn, secret, resolver, transport).callTool(call.tool.orEmpty(), args)) {
            is McpResult.Fail -> return fail(r.why)
            is McpResult.Ok -> r.value
        }
        if (result.optBoolean("isError")) return fail(ConnFail.TOOL_ERR)
        val root = resultRoot(result) ?: return fail(ConnFail.UNEXPECTED)
        return JsonMap.apply(root, call, spec.tables.associate { it.id to it.max })?.let { CallOutcome.Ok(it) } ?: fail(ConnFail.UNEXPECTED)
    }

    private fun connection(call: CallDef): Connection? {
        val ref = spec.connectors.firstOrNull { it.id == call.conn }?.ref ?: return null
        return conns.connection(ref)?.takeIf { it.kind == Connection.MCP }
    }

    private fun fail(f: ConnFail) = CallOutcome.Fail(f.code)

    companion object {
        const val PER_WIDGET_DAY = 20

        /**
         * What `map` reads from: `structuredContent`, or else the first text block that is itself a JSON object or list.
         * Plain text, pictures, audio and links are skipped: shortcut: a tool that only answers in prose cannot feed a widget yet.
         */
        fun resultRoot(result: JSONObject): Any? {
            result.optJSONObject("structuredContent")?.let { return it }
            val content = result.optJSONArray("content") ?: return null
            for (i in 0 until content.length()) {
                val b = content.optJSONObject(i) ?: continue
                if (b.optString("type") != "text") continue
                val t = b.optString("text").trim()
                if (t.length > 256 * 1024) return null
                return try { if (t.startsWith("{")) JSONObject(t) else if (t.startsWith("[")) JSONArray(t) else null } catch (_: Exception) { null }
            }
            return null
        }
    }
}

/** Sends each call to the runner for its kind: `mcp` to the server runner, everything else to the http runner. */
class CallRouter(private val http: CallFetcher, private val mcp: CallFetcher) : CallFetcher {
    override fun fetch(call: CallDef, env: Env): CallOutcome = if (call.kind == "mcp") mcp.fetch(call, env) else http.fetch(call, env)
}
