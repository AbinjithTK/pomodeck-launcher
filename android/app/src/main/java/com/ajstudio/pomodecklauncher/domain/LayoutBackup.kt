package com.ajstudio.pomodecklauncher.domain

import com.ajstudio.pomodecklauncher.data.Essential
import org.json.JSONArray
import org.json.JSONObject

/** One drawn widget in a backup: where it sits and what it is. No values, no connection, no key. */
data class BackupWidget(val id: String, val name: String, val spec: String, val page: Int, val x: Int, val y: Int, val w: Int, val h: Int, val frame: String)

/**
 * The layout file: the arrangement, the hidden set, how home looks and the drawn widgets.
 * Usage, chat, memory, connections and keys are never part of it: this class has no field for them.
 */
data class LayoutBackup(
    val favs: Boolean, val grid: List<String>, val dock: List<String>, val essentials: List<Essential>,
    val hidden: List<String>, val look: Map<String, String>, val widgets: List<BackupWidget>,
) {
    fun toJson(): String = JSONObject().apply {
        put("kind", KIND); put("v", VERSION); put("favs", favs)
        put("grid", JSONArray(grid)); put("dock", JSONArray(dock)); put("hidden", JSONArray(hidden))
        put("essentials", JSONArray(essentials.map { JSONObject().put("id", it.id).put("shown", it.shown) }))
        put("look", JSONObject(look))
        put("widgets", JSONArray(widgets.map {
            JSONObject().put("id", it.id).put("name", it.name).put("spec", it.spec).put("page", it.page)
                .put("x", it.x).put("y", it.y).put("w", it.w).put("h", it.h).put("frame", it.frame)
        }))
    }.toString(2)

    sealed class Parsed {
        data class Ok(val backup: LayoutBackup) : Parsed()
        data class Bad(val why: String) : Parsed()
    }

    companion object {
        const val KIND = "pomodeck-layout"
        const val VERSION = 1
        const val MAX_BYTES = 1_000_000
        private const val MAX_KEYS = 2000
        private const val MAX_WIDGETS = 50
        private const val MAX_SPEC = 65_536

        /** A widget can go in a backup only when it needs no connection, so no host, key or tool name travels. */
        fun widgetSafe(spec: String): Boolean = runCatching {
            val o = JSONObject(spec)
            (o.optJSONArray("connectors")?.length() ?: 0) == 0 && (o.optJSONArray("calls")?.length() ?: 0) == 0
        }.getOrDefault(false)

        /** Reads the whole file first. Nothing is applied by this call, so a bad file changes nothing. */
        fun parse(text: String): Parsed {
            if (text.length > MAX_BYTES) return Parsed.Bad("That file is too big to be a layout.")
            val o = runCatching { JSONObject(text) }.getOrNull() ?: return Parsed.Bad("That file is not a PomoDeck layout.")
            if (o.optString("kind") != KIND) return Parsed.Bad("That file is not a PomoDeck layout.")
            if (o.optInt("v", -1) != VERSION) return Parsed.Bad("That layout comes from a different version.")
            return try {
                // Strict types: Android's org.json turns a number into text, a desktop one does not, so check ourselves.
                fun strings(k: String): List<String> {
                    val a = o.optJSONArray(k) ?: error("missing $k")
                    require(a.length() <= MAX_KEYS)
                    return List(a.length()) { (a.get(it) as String).also { s -> require(s.isNotBlank() && s.length <= 300) } }.distinct()
                }
                val ess = o.optJSONArray("essentials")?.let { a ->
                    List(a.length()) { a.getJSONObject(it).let { e -> Essential(e.get("id") as String, e.get("shown") as Boolean) } }
                }.orEmpty()
                val look = LookPrefs.from { k -> o.optJSONObject("look")?.optString(k)?.takeIf { it.isNotEmpty() } }.toMap()
                val ws = o.optJSONArray("widgets")?.let { a ->
                    require(a.length() <= MAX_WIDGETS)
                    List(a.length()) {
                        val w = a.getJSONObject(it)
                        val spec = w.get("spec") as String
                        require(spec.length <= MAX_SPEC && widgetSafe(spec))
                        BackupWidget((w.get("id") as String).also { id -> require(id.matches(Regex("[A-Za-z0-9_-]{1,64}"))) }, (w.get("name") as String).take(80), spec,
                            w.getInt("page").also { p -> require(p >= 0) }, w.getInt("x"), w.getInt("y"), w.getInt("w"), w.getInt("h"), w.optString("frame"))
                    }
                }.orEmpty()
                Parsed.Ok(LayoutBackup(o.optBoolean("favs"), strings("grid"), strings("dock"), Essential.normalize(ess), o.optJSONArray("hidden")?.let { strings("hidden") }.orEmpty(), look, ws))
            } catch (_: Exception) { Parsed.Bad("That layout file is damaged. Nothing was changed.") }
        }
    }
}
