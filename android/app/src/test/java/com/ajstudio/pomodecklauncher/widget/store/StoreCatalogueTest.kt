package com.ajstudio.pomodecklauncher.widget.store

import com.ajstudio.pomodecklauncher.widget.CallDef
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.TemplateId
import com.ajstudio.pomodecklauncher.widget.Templates
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetValidator
import com.ajstudio.pomodecklauncher.widget.connector.CallRequest
import com.ajstudio.pomodecklauncher.widget.connector.ConnShapes
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorGuard
import com.ajstudio.pomodecklauncher.widget.connector.Meta
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneOffset

class StoreCatalogueTest {
    private val text: String = listOf("src/main/assets/store/catalogue.json", "app/src/main/assets/store/catalogue.json").map { File(it) }.first { it.exists() }.readText(Charsets.UTF_8)
    private val parsed = StoreCatalogue.parse(text)
    private val env: Env by lazy { Env(WidgetValidator.validate(Templates.build(TemplateId.COUNTER)).spec!!, WState(), emptyMap(), 1_700_000_000_000L, ZoneOffset.UTC) }

    /** The first entry as JSON text with one change, to prove each rule refuses what it should. */
    private fun with(change: (JSONObject) -> Unit): StoreCatalogue.Parsed {
        val root = JSONObject(text)
        change(root.getJSONArray("entries").getJSONObject(0))
        return StoreCatalogue.parse(root.toString())
    }

    @Test fun `the bundled catalogue parses with no errors and holds 6 to 8 entries`() {
        assertEquals(emptyList<String>(), parsed.errors)
        assertTrue(parsed.entries.size in 6..8)
        assertEquals(parsed.entries.size, parsed.entries.map { it.id }.toSet().size)
    }

    @Test fun `every entry passes every rule and was checked on a real date`() {
        for (e in parsed.entries) {
            assertEquals(e.id, emptyList<String>(), StoreCatalogue.check(e))
            assertTrue(e.docsUrl.startsWith("https://") && e.termsUrl.startsWith("https://"))
            assertTrue(Regex("^2026-\\d{2}-\\d{2}$").matches(e.checked))
        }
    }

    @Test fun `the catalogue carries no dash, arrow or brand in what a person reads`() {
        for (bad in listOf("\u2014", "\u2192", "\u2190", "->")) assertFalse("raw file has $bad", text.contains(bad))
        for (e in parsed.entries) {
            val shown = listOf(e.name, e.summary, e.returns, e.suits, e.limits, e.terms, e.keyWhere).joinToString(" ").lowercase()
            for (w in StoreCatalogue.brandWords(e.host)) assertFalse("${e.id} shows $w", shown.contains(w))
        }
    }

    @Test fun `every entry builds a request the host guard accepts, to its own host only`() {
        for (e in parsed.entries) {
            val conn = Connection("conn_abcdef", Connection.HTTP, e.name, e.baseUrl, e.host, "none", "", "", 0L)
            for (p in e.paths) {
                val req = CallRequest.build(conn, CallDef("t", "x", "http", "GET", p.path, query = StoreCatalogue.literals(p.query)), env, null)
                assertNotNull("${e.id} ${p.path}", req)
                assertTrue(req!!.url.startsWith("https://${e.host}/"))
                assertFalse(req.headers.keys.any { it.equals("Authorization", true) })
            }
        }
    }

    @Test fun `adding an entry fills the connection form and carries no key`() {
        for (e in parsed.entries) {
            val f = StoreCatalogue.prefill(e)
            assertEquals(e.name, f.name)
            assertEquals(e.id, f.entryId)
            val base = ConnectorGuard.parseBase(f.address)!!
            assertEquals(e.host, base.host)
            assertEquals(e.auth, f.auth)
            assertEquals(e.paths.first().path, f.testPath)
            assertEquals(e.paths.first().query, f.testQuery)
            assertTrue(ConnectorGuard.authNameOk(f.auth, f.authName))
            assertTrue(f.auth == "none" || e.keyNeeded)
        }
    }

    @Test fun `an entry shows as installed only when a connection has its host`() {
        val e = parsed.entries.first()
        val other = Connection("conn_000001", Connection.HTTP, "x", "https://api.example.com", "api.example.com", "none", "", "", 0L)
        val mine = Connection("conn_000002", Connection.HTTP, "x", e.baseUrl, e.host, "none", "", "", 0L)
        assertFalse(StoreCatalogue.installed(e, listOf(other)))
        assertTrue(StoreCatalogue.installed(e, listOf(other, mine)))
    }

    @Test fun `the example answers are real JSON and the listed fields and try fields exist in them`() {
        for (e in parsed.entries) {
            val root = JSONObject("{\"r\":" + e.exampleResponse + "}").get("r")
            for (f in e.fields.filter { "[]" !in it.ptr }) {
                val v = com.ajstudio.pomodecklauncher.widget.connector.JsonMap.pointer(root, f.ptr)
                assertNotNull("${e.id} ${f.ptr}", v)
                when (f.type) {
                    "num" -> assertTrue("${e.id} ${f.ptr}", v is Number)
                    "text" -> assertTrue("${e.id} ${f.ptr}", v is String)
                    "list" -> assertTrue("${e.id} ${f.ptr}", v is JSONArray)
                    "bool" -> assertTrue(v is Boolean)
                }
            }
            val shown = StoreCatalogue.mapped(root, e)
            assertEquals(e.tryMap.map { it.label }, shown.map { it.first })
            assertTrue("${e.id} try fields", shown.none { it.second == "not in the answer" })
        }
    }

    @Test fun `a try field that is missing says so, and a long value is cut`() {
        val e = parsed.entries.first()
        assertEquals("not in the answer", StoreCatalogue.mapped(JSONObject("{}"), e).first().second)
        val long = JSONObject().put("current", JSONObject().put("temperature_2m", "x".repeat(200)).put("wind_speed_10m", 1).put("weather_code", 0))
        assertEquals(40, StoreCatalogue.mapped(long, e).first().second.length)
    }

    @Test fun `bad files and bad entries are refused one by one`() {
        assertTrue(StoreCatalogue.parse("not json").entries.isEmpty())
        assertTrue(StoreCatalogue.parse("{\"version\":2,\"entries\":[]}").entries.isEmpty())
        val bad = listOf<(JSONObject) -> Unit>(
            { it.put("id", "Bad Id") },
            { it.put("name", "A".repeat(30)) },
            { it.put("name", "Open-Meteo weather") },
            { it.put("summary", "Fast \u2014 and free") },
            { it.put("baseUrl", "http://api.open-meteo.com") },
            { it.put("baseUrl", "https://10.0.0.1") },
            { it.put("host", "other.example.com") },
            { it.put("auth", "bearer"); it.put("keyNeeded", false) },
            { it.put("keyNeeded", true) },
            { it.put("checked", "yesterday") },
            { it.put("docsUrl", "http://open-meteo.com/en/docs") },
            { it.getJSONArray("paths").getJSONObject(0).put("path", "/v1/../etc") },
            { it.getJSONArray("paths").getJSONObject(0).put("query", JSONArray().put("a b=c'd")) },
            { it.put("paths", JSONArray()) },
            { it.getJSONArray("fields").getJSONObject(0).put("type", "blob") },
            { it.remove("tryMap") },
        )
        for ((i, change) in bad.withIndex()) {
            val r = with(change)
            assertTrue("change $i should be refused", r.errors.isNotEmpty())
            assertTrue("change $i should drop the entry", r.entries.size < parsed.entries.size)
        }
        // One bad entry never hides the others.
        assertEquals(parsed.entries.size - 1, with { it.put("checked", "no") }.entries.size)
    }

    @Test fun `a duplicate id drops both and says so`() {
        val root = JSONObject(text)
        val arr = root.getJSONArray("entries")
        arr.getJSONObject(1).put("id", arr.getJSONObject(0).getString("id"))
        val r = StoreCatalogue.parse(root.toString())
        assertTrue(r.errors.any { "duplicate" in it })
        assertEquals(parsed.entries.size - 2, r.entries.size)
    }

    @Test fun `a keyed entry must say where the key comes from and use a key place`() {
        val keyed = with { it.put("keyNeeded", true); it.put("auth", "header"); it.put("authName", "X-Api-Key"); it.put("keyWhere", "Sign up on the service site for a free key.") }
        assertEquals(emptyList<String>(), keyed.errors)
        assertEquals("Free key", keyed.entries.first { it.id == "weather" }.keyLine)
        assertTrue(with { it.put("keyNeeded", true); it.put("auth", "header"); it.put("authName", "Host"); it.put("keyWhere", "x") }.errors.isNotEmpty())
        assertTrue(with { it.put("keyNeeded", true); it.put("auth", "header"); it.put("authName", "X-Api-Key"); it.put("keyWhere", "") }.errors.isNotEmpty())
    }

    @Test fun `the path text shows the settings after a question mark`() {
        val p = parsed.entries.first().paths.first()
        assertTrue(StoreCatalogue.pathText(p).startsWith(p.path + "?"))
        assertEquals("/x", StoreCatalogue.pathText(StorePath("/x", emptyList(), "")))
    }

    private class MemMeta : Meta {
        val m = HashMap<String, String>()
        override fun get(key: String) = m[key]
        override fun put(key: String, value: String) { m[key] = value }
    }

    @Test fun `a connection made from the store is offered to the cloud builder with its paths, fields and how to ask`() {
        val e = parsed.entries.first { it.id == "weather" }
        val mine = Connection("conn_a1b2c3", Connection.HTTP, "Weather", e.baseUrl, e.host, "none", "", "", 0L)
        val shapes = ConnShapes.forPrompt(listOf(mine), MemMeta(), parsed.entries)
        assertEquals(1, shapes.size)
        val s = shapes.first()
        assertEquals("conn_a1b2c3", s.ref)
        assertEquals(e.host, s.host)
        assertTrue(s.paths.contains("/v1/forecast"))
        assertTrue(s.fields.contains("/current/temperature_2m" to "num"))
        val block = ConnShapes.block(shapes)
        assertTrue(block.contains("ref conn_a1b2c3"))
        assertTrue(block.contains("how to ask"))
        assertTrue(block.contains("latitude='9.93"))
        assertFalse(block.contains("secret", true))
        // The offer holds only catalogue text: never a key, a label or a value.
        assertFalse(block.contains("Weather"))
    }

    @Test fun `without the store a connection nobody tested is still not offered, and an unrelated host is not matched`() {
        val e = parsed.entries.first()
        val mine = Connection("conn_a1b2c3", Connection.HTTP, "x", e.baseUrl, e.host, "none", "", "", 0L)
        assertTrue(ConnShapes.forPrompt(listOf(mine), MemMeta()).isEmpty())
        val other = Connection("conn_a1b2c4", Connection.HTTP, "x", "https://api.example.com", "api.example.com", "none", "", "", 0L)
        assertTrue(ConnShapes.forPrompt(listOf(other), MemMeta(), parsed.entries).isEmpty())
    }

    @Test fun `a tested shape wins over the catalogue fields but the catalogue adds its paths`() {
        val e = parsed.entries.first { it.id == "weather" }
        val mine = Connection("conn_a1b2c3", Connection.HTTP, "x", e.baseUrl, e.host, "none", "", "", 0L)
        val meta = MemMeta()
        ConnShapes.record(meta, mine.id, "/v1/other", JSONObject("{\"a\":1}"))
        val s = ConnShapes.forPrompt(listOf(mine), meta, parsed.entries).first()
        assertEquals(listOf("/v1/other", "/v1/forecast"), s.paths)
        assertEquals(listOf("/a" to "num"), s.fields)
    }

    @Test fun `only two shapes are offered and the unused store arg leaves other connections alone`() {
        val c = (1..3).map { Connection("conn_00000$it", Connection.HTTP, "x", parsed.entries[it].baseUrl, parsed.entries[it].host, "none", "", "", 0L) }
        assertEquals(2, ConnShapes.forPrompt(c, MemMeta(), parsed.entries).size)
        assertNull(ConnShapes.forPrompt(c.take(1), MemMeta()).firstOrNull())
    }
}
