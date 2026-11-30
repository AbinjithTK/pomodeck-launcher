package com.ajstudio.pomodecklauncher.widget.store

import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorGuard
import com.ajstudio.pomodecklauncher.widget.connector.JsonMap
import org.json.JSONArray
import org.json.JSONObject

data class StorePath(val path: String, val query: List<String>, val note: String)
data class StoreField(val ptr: String, val type: String)
data class StoreTry(val label: String, val ptr: String)

/** One ready-made connection. All of it is data from the bundled catalogue, so a new entry needs no code. */
data class StoreEntry(
    val id: String, val name: String, val glyph: String, val summary: String, val returns: String, val suits: String,
    val host: String, val baseUrl: String, val auth: String, val authName: String, val keyNeeded: Boolean, val keyWhere: String,
    val limits: String, val terms: String, val paths: List<StorePath>, val exampleRequest: String, val exampleResponse: String,
    val fields: List<StoreField>, val hint: String, val tryMap: List<StoreTry>, val docsUrl: String, val termsUrl: String, val checked: String,
) {
    /** The key line on a card. */
    val keyLine get() = if (!keyNeeded) "No key needed" else "Free key"
}

/** What the connection form starts with when an entry is added. Nothing here is a key. */
data class StorePrefill(val entryId: String, val name: String, val address: String, val auth: String, val authName: String, val testPath: String, val testQuery: List<String>, val keyWhere: String)

/** Reads, checks and maps the catalogue. Pure: the asset text comes in as a string. */
object StoreCatalogue {
    const val ASSET = "store/catalogue.json"
    private val ID_RE = Regex("^[a-z][a-z0-9_]{1,23}$")
    private val DATE_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val PTR_RE = Regex("^(/[A-Za-z0-9_.\\[\\]-]{1,40}){1,8}$")
    private val TYPES = setOf("text", "num", "bool", "list")
    private val BANNED = listOf("\u2014", "\u2013", "\u2192", "\u2190", "->", "<-", "--")

    class Parsed(val entries: List<StoreEntry>, val errors: List<String>)

    /** Parses the whole file. A broken entry is reported in [Parsed.errors] and left out, so one bad entry cannot hide the rest. */
    fun parse(text: String): Parsed {
        val root = try { JSONObject(text) } catch (_: Exception) { return Parsed(emptyList(), listOf("not valid JSON")) }
        if (root.optInt("version", 0) != 1) return Parsed(emptyList(), listOf("unknown version"))
        val arr = root.optJSONArray("entries") ?: return Parsed(emptyList(), listOf("no entries list"))
        val out = ArrayList<StoreEntry>(); val errs = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            if (o == null) { errs += "entry $i is not an object"; continue }
            val e = try { read(o) } catch (x: Exception) { errs += "entry $i: missing or wrong field (${x.message?.take(40)})"; continue }
            val bad = check(e)
            if (bad.isEmpty()) out += e else errs += bad.map { "${e.id}: $it" }
        }
        val dup = out.groupBy { it.id }.filter { it.value.size > 1 }.keys
        for (d in dup) errs += "$d: duplicate id"
        return Parsed(out.filter { it.id !in dup }, errs)
    }

    private fun strs(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }

    private fun read(o: JSONObject): StoreEntry {
        val ex = o.getJSONObject("example")
        return StoreEntry(
            o.getString("id"), o.getString("name"), o.getString("glyph"), o.getString("summary"), o.getString("returns"), o.getString("suits"),
            o.getString("host"), o.getString("baseUrl"), o.getString("auth"), o.optString("authName", ""), o.getBoolean("keyNeeded"), o.optString("keyWhere", ""),
            o.getString("limits"), o.getString("terms"),
            o.getJSONArray("paths").let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { p -> StorePath(p.getString("path"), strs(p.optJSONArray("query")), p.optString("note", "")) } } },
            ex.getString("request"), ex.getString("response"),
            o.getJSONArray("fields").let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { f -> StoreField(f.getString("ptr"), f.getString("type")) } } },
            o.optString("hint", ""),
            o.getJSONArray("tryMap").let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { t -> StoreTry(t.getString("label"), t.getString("ptr")) } } },
            o.getString("docsUrl"), o.getString("termsUrl"), o.getString("checked"),
        )
    }

    /** The reasons an entry is refused. Empty means it is good. The same rules the connection form and the call guard apply. */
    fun check(e: StoreEntry): List<String> {
        val r = ArrayList<String>()
        if (!ID_RE.matches(e.id)) r += "bad id"
        if (e.name.isBlank() || e.name.length > 24) r += "name must be 1 to 24 characters"
        if (e.glyph.isEmpty() || e.glyph.length > 8) r += "glyph must be 1 to 8 characters"
        if (e.summary.isBlank() || e.summary.length > 80) r += "summary must be 1 to 80 characters"
        for ((label, v) in listOf("returns" to e.returns, "suits" to e.suits, "limits" to e.limits, "terms" to e.terms, "hint" to e.hint, "keyWhere" to e.keyWhere)) {
            if (v.length > 300) r += "$label is too long"
        }
        if (e.returns.isBlank() || e.limits.isBlank() || e.terms.isBlank() || e.suits.isBlank()) r += "returns, suits, limits and terms are required"
        val base = ConnectorGuard.parseBase(e.baseUrl)
        if (base == null) r += "baseUrl is refused by the host guard"
        else if (base.host != e.host || !ConnectorGuard.hostOk(e.host)) r += "host does not match baseUrl"
        if (e.auth !in Connection.AUTHS) r += "unknown auth"
        if (!ConnectorGuard.authNameOk(e.auth, if (e.auth == "header" || e.auth == "query") e.authName else "")) r += "bad auth name"
        if (e.keyNeeded && e.auth == "none") r += "a key is needed but auth is none"
        if (!e.keyNeeded && e.auth != "none") r += "no key is needed but auth is not none"
        if (e.keyNeeded && e.keyWhere.isBlank()) r += "say where to get the key"
        if (e.paths.isEmpty() || e.paths.size > 4) r += "1 to 4 paths"
        for (p in e.paths) {
            if (!ConnectorGuard.pathOk(p.path)) r += "path refused: ${p.path}"
            if (p.query.size > 6) r += "too many query items"
            for (q in p.query) {
                val i = q.indexOf('=')
                if (i <= 0 || !ConnectorGuard.queryNameOk(q.substring(0, i)) || q.length > 120 || q.any { it.isISOControl() || it == '\'' }) r += "query item refused: $q"
            }
        }
        if (e.exampleRequest.length > 300 || e.exampleResponse.length > 400 || e.exampleRequest.isBlank() || e.exampleResponse.isBlank()) r += "example must be short"
        if (e.fields.isEmpty() || e.fields.size > 12) r += "1 to 12 fields"
        for (f in e.fields) if (!PTR_RE.matches(f.ptr) || f.type !in TYPES) r += "field refused: ${f.ptr}"
        if (e.tryMap.isEmpty() || e.tryMap.size > 4) r += "1 to 4 try fields"
        for (t in e.tryMap) if (!PTR_RE.matches(t.ptr) || t.label.isBlank() || t.label.length > 24) r += "try field refused: ${t.label}"
        if (!e.docsUrl.startsWith("https://") || !e.termsUrl.startsWith("https://")) r += "docs and terms urls must be https"
        if (!DATE_RE.matches(e.checked)) r += "checked must be a date like 2026-11-30"
        // UI copy never carries a provider name: no word from the host's own name may appear in the text a person reads.
        val brand = brandWords(e.host)
        for ((label, v) in listOf("name" to e.name, "summary" to e.summary, "returns" to e.returns, "suits" to e.suits, "limits" to e.limits, "terms" to e.terms, "keyWhere" to e.keyWhere, "note" to e.paths.joinToString(" ") { it.note })) {
            val low = v.lowercase()
            brand.firstOrNull { it in low }?.let { r += "$label names the provider ($it)" }
            BANNED.firstOrNull { it in v }?.let { r += "$label has a dash or arrow" }
        }
        return r
    }

    /** The host's own domain name in its written forms, like "frankfurter" or "open-meteo". */
    internal fun brandWords(host: String): List<String> {
        val labels = host.lowercase().split('.')
        if (labels.size < 2) return emptyList()
        val domain = labels[labels.size - 2]
        return listOf(domain, domain.replace("-", ""), domain.replace("-", " ")).filter { it.length >= 4 }.distinct()
    }

    /** `name=value` settings as call literals (`name='value`): the only thing a call may send besides vars. */
    fun literals(q: List<String>) = q.mapNotNull { l -> val i = l.indexOf('='); if (i > 0) l.substring(0, i).trim() + "='" + l.substring(i + 1).trim() else null }

    /** The connection form's starting values for an entry. The key is never part of it. */
    fun prefill(e: StoreEntry): StorePrefill {
        val p = e.paths.first()
        return StorePrefill(e.id, e.name, e.baseUrl, e.auth, e.authName, p.path, p.query, e.keyWhere)
    }

    /** True when a saved connection points at this entry's host. */
    fun installed(e: StoreEntry, conns: List<Connection>) = conns.any { it.host == e.host }

    /** The text a person sees for a path with its settings, like `/v1/forecast?latitude=9.93`. */
    fun pathText(p: StorePath) = p.path + if (p.query.isEmpty()) "" else "?" + p.query.joinToString("&")

    /** Reads the fields the Try it button shows from a parsed answer. Values are cut to 40 characters; a missing spot says so. */
    fun mapped(root: Any, e: StoreEntry): List<Pair<String, String>> = e.tryMap.map { t ->
        val v = JsonMap.pointer(root, t.ptr)
        t.label to (if (v == null || v is JSONObject || v is JSONArray) "not in the answer" else v.toString().filter { !it.isISOControl() }.take(40))
    }

    /** Loaded once from the app's assets. An unreadable file gives an empty store, never a crash. */
    @Volatile private var cached: Parsed? = null
    fun bundled(open: () -> java.io.InputStream): Parsed = cached ?: synchronized(this) {
        cached ?: (try { parse(open().use { String(it.readBytes(), Charsets.UTF_8) }) } catch (_: Exception) { Parsed(emptyList(), listOf("unreadable")) }).also { cached = it }
    }
}
