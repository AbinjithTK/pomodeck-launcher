package com.ajstudio.pomodecklauncher.widget.connector

import com.ajstudio.pomodecklauncher.data.FakeBackend
import com.ajstudio.pomodecklauncher.data.KeyVault
import com.ajstudio.pomodecklauncher.widget.ApiCardParams
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.TemplateId
import com.ajstudio.pomodecklauncher.widget.TemplateParams
import com.ajstudio.pomodecklauncher.widget.Templates
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetEngine
import com.ajstudio.pomodecklauncher.widget.WidgetValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class CallRunnerTest {
    private val z = ZoneOffset.UTC
    private val now = 1_790_000_000_000L
    private val res = FakeResolver(mapOf("api.example.com" to listOf("93.184.216.34")))
    private val backend = FakeBackend()
    private val vault = KeyVault(backend)

    private class Conns(var list: List<Connection>) : ConnectorStore {
        override fun connections() = list
        override fun connection(id: String) = list.firstOrNull { it.id == id }
        override fun saveConnection(c: Connection) { list = list.filter { it.id != c.id } + c }
        override fun deleteConnection(id: String) { list = list.filter { it.id != id } }
    }
    private class MemMeta : Meta {
        val m = HashMap<String, String>()
        override fun get(key: String) = m[key]
        override fun put(key: String, value: String) { m[key] = value }
    }

    private fun conn(auth: String = "bearer", authName: String = "", key: String? = "sk-live-123"): Connection {
        val id = "conn_ab12cd"
        val enc = if (key != null && auth != "none") vault.save(id, key) else ""
        return Connection(id, "http", "Weather", "https://api.example.com/v1", "api.example.com", auth, authName, enc, 0)
    }

    private val json = Templates.build(TemplateId.API, TemplateParams(api = ApiCardParams("conn_ab12cd", "Temp", "/now", listOf("city=Kochi", "bad line", "=x"), "/cur/t", "C")))
    private val spec = WidgetValidator.validate(json).also { assertTrue(it.errors.toString(), it.ok) }.spec!!
    private val call = spec.calls[0]
    private fun env(t: Long = now) = Env(spec, WidgetEngine.initial(spec), emptyMap(), t, z)
    private fun runner(c: List<Connection>, meta: Meta = MemMeta(), t: FakeTransport) = CallRunner("w1", spec, Conns(c), vault, meta, res, t, z)

    @Test fun `the api card is a valid spec, with only good query lines kept as literals`() {
        assertEquals(listOf("city='Kochi"), call.query)
        assertEquals(listOf("/cur/t>var.val:text"), call.map)
        assertEquals("Temp", spec.name)
        assertTrue(WidgetValidator.validate(Templates.build(TemplateId.API)).ok)
    }

    @Test fun `a good call maps the value and sends the key in the header only`() {
        val t = FakeTransport { json("""{"cur":{"t":29.5}}""") }
        val o = runner(listOf(conn()), t = t).fetch(call, env())
        assertEquals("29.5", (o as CallOutcome.Ok).mapped.vars["val"])
        assertEquals("Bearer sk-live-123", t.sent[0].headers["Authorization"])
        assertFalse(t.sent[0].url.contains("sk-live"))
        assertEquals("https://api.example.com/v1/now?city=Kochi", t.sent[0].url)
    }

    @Test fun `no connection, a lost key and a missing key are plain failures`() {
        val t = FakeTransport { json("{}") }
        assertEquals(ConnFail.NEEDS_CONN.code, (runner(emptyList(), t = t).fetch(call, env()) as CallOutcome.Fail).code)
        val c = conn()
        backend.keys.clear()
        assertEquals(ConnFail.KEY.code, (runner(listOf(c), t = t).fetch(call, env()) as CallOutcome.Fail).code)
        assertEquals(ConnFail.KEY.code, (runner(listOf(conn(key = null)), t = t).fetch(call, env()) as CallOutcome.Fail).code)
        assertTrue("nothing was sent", t.sent.isEmpty())
    }

    @Test fun `a service that refuses the key says so and the key is not in the failure`() {
        val o = runner(listOf(conn()), t = FakeTransport { json("""{"error":"bad key sk-live-123"}""", 401) }).fetch(call, env())
        assertEquals(ConnFail.AUTH.code, (o as CallOutcome.Fail).code)
        assertFalse(o.code.contains("sk-live"))
    }

    @Test fun `a wrong shape is an unexpected answer`() {
        val o = runner(listOf(conn()), t = FakeTransport { json("""{"other":1}""") }).fetch(call, env())
        assertEquals(ConnFail.UNEXPECTED.code, (o as CallOutcome.Fail).code)
    }

    @Test fun `calls are counted, one a minute per call, and 200 a day per widget`() {
        val meta = MemMeta()
        val r = runner(listOf(conn()), meta, FakeTransport { json("""{"cur":{"t":1}}""") })
        assertTrue(r.fetch(call, env()) is CallOutcome.Ok)
        assertEquals(ConnFail.CAP_MIN.code, (r.fetch(call, env(now + 30_000)) as CallOutcome.Fail).code)
        assertTrue(r.fetch(call, env(now + 61_000)) is CallOutcome.Ok)
        assertEquals("20260921:2".length, meta.get("w.calls.w1")!!.length)
        meta.put("w.calls.w1", CallCaps.day(now + 200_000, z) + ":200")
        assertEquals(ConnFail.CAP_DAY.code, (r.fetch(call, env(now + 200_000)) as CallOutcome.Fail).code)
        meta.put("w.calls.w1", "0:0"); meta.put("w.calls.all", CallCaps.day(now + 300_000, z) + ":1000")
        assertEquals(ConnFail.CAP_DAY.code, (r.fetch(call, env(now + 300_000)) as CallOutcome.Fail).code)
    }

    @Test fun `every key lives under w dot so delete everything clears the counters`() {
        val meta = MemMeta()
        runner(listOf(conn()), meta, FakeTransport { json("""{"cur":{"t":1}}""") }).fetch(call, env())
        assertTrue(meta.m.keys.isNotEmpty() && meta.m.keys.all { it.startsWith("w.") })
        assertFalse(meta.m.values.any { it.contains("sk-live") })
    }

    @Test fun `delete everything forgets every saved key`() {
        conn(); conn("header", "X-Key")
        vault.save("conn_other", "k2")
        backend.keys += "not_ours"
        vault.forgetAll()
        assertEquals(setOf("not_ours"), backend.keys)
    }

    @Test fun `the connection test builds its own request and shows only worked or a class`() {
        val ok = ConnectionTester.test(conn(), "k", "/ping", res, FakeTransport { json("{}") })
        assertEquals(null, ok)
        assertEquals(ConnFail.AUTH, ConnectionTester.test(conn(), "k", "/ping", res, FakeTransport { json("{}", 403) }))
        assertEquals(ConnFail.ADDRESS, ConnectionTester.test(conn(), "k", "/../x", res, FakeTransport { json("{}") }))
        assertEquals(WState(), WState())
    }
}
