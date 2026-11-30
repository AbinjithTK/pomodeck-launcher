package com.ajstudio.pomodecklauncher.widget

import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.Schema

/**
 * The response shape for the cloud builder. Flat on purpose: one all-optional object per list, no maps, no oneOf.
 * It only steers the model. The phone's own validator is the real guard, so a reply that does not fit is still checked,
 * repaired or refused the same way. If the server rejects this shape, [com.ajstudio.pomodecklauncher.ai.HybridAi.buildWidget]
 * sends the same request with the JSON type alone.
 */
@OptIn(PublicPreviewAPI::class)
object WidgetSchema {
    private val STEP_OPS = listOf("insert", "update_row", "delete_row", "set_var", "add_var", "clear_input", "open_app", "call")

    private fun obj(props: Map<String, Schema>, optional: List<String>) = Schema.obj(props, optional)
    private val str get() = Schema.string()
    private val strs get() = Schema.array(Schema.string())

    val firebase: Schema by lazy {
        val comp = obj(
            mapOf(
                "id" to str, "component" to Schema.enumeration(WidgetValidator.COMPONENTS), "text" to str, "label" to str, "value" to str, "max" to str,
                "bind" to str, "table" to str, "limit" to Schema.integer(), "order" to Schema.enumeration(listOf("newest", "oldest")), "action" to str,
                "long_action" to str, "tone" to Schema.enumeration(listOf("normal", "good", "warn")), "app" to str, "options" to strs, "children" to strs,
            ),
            listOf("text", "label", "value", "max", "bind", "table", "limit", "order", "action", "long_action", "tone", "app", "options", "children"),
        )
        val v = obj(mapOf("id" to str, "type" to Schema.enumeration(listOf("text", "int", "num", "bool")), "init" to str), listOf("init"))
        val t = obj(mapOf("id" to str, "cols" to strs, "max" to Schema.integer(), "keep_days" to Schema.integer()), listOf("max", "keep_days"))
        val i = obj(mapOf("id" to str, "type" to Schema.enumeration(listOf("text", "int", "num"))), emptyList())
        val c = obj(
            mapOf(
                "id" to str, "op" to Schema.enumeration(WidgetValidator.CALC_OPS.sorted()), "table" to str, "col" to str, "where" to Schema.enumeration(listOf("all", "today", "week", "last7")),
                "a" to str, "b" to str, "tpl" to str, "then" to str, "else" to str,
            ),
            listOf("table", "col", "where", "a", "b", "tpl", "then", "else"),
        )
        val s = obj(
            mapOf("action" to str, "op" to Schema.enumeration(STEP_OPS), "table" to str, "set" to strs, "target" to str, "n" to str, "app" to str, "call" to str),
            listOf("table", "set", "target", "n", "app", "call"),
        )
        val cn = obj(mapOf("id" to str, "ref" to str), emptyList())
        val cl = obj(
            mapOf(
                "id" to str, "conn" to str, "kind" to Schema.enumeration(listOf("http", "mcp")), "path" to str, "tool" to str,
                "query" to strs, "args" to strs, "list" to str, "map" to strs,
            ),
            listOf("path", "tool", "query", "args", "list"),
        )
        val sc = obj(mapOf("every_min" to Schema.integer(), "daily_at" to str, "action" to str), listOf("every_min", "daily_at"))
        obj(
            mapOf(
                "v" to Schema.integer(), "name" to str, "w" to Schema.integer(), "h" to Schema.integer(), "notes" to str,
                "vars" to Schema.array(v), "tables" to Schema.array(t), "inputs" to Schema.array(i), "calc" to Schema.array(c),
                "steps" to Schema.array(s), "schedules" to Schema.array(sc), "connectors" to Schema.array(cn), "calls" to Schema.array(cl),
                "ui_root" to str, "components" to Schema.array(comp),
            ),
            listOf("notes", "vars", "tables", "inputs", "calc", "steps", "schedules", "connectors", "calls"),
        )
    }
}
