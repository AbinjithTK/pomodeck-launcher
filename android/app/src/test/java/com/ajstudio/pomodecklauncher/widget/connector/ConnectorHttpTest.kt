package com.ajstudio.pomodecklauncher.widget.connector

import com.ajstudio.pomodecklauncher.widget.CallDef
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.VType
import com.ajstudio.pomodecklauncher.widget.WRow
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import com.ajstudio.pomodecklauncher.widget.WidgetSpecJson
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.ZoneOffset

class FakeResolver(val answers: Map<String, List<String>>) : Resolver {
    override fun resolve(host: String): List<ByteArray> = (answers[host] ?: throw UnknownHostException(host)).map { InetAddress.getByName(it).address }
}

class FakeTransport(val reply: () -> RawResponse) : HttpTransport {
    val sent = ArrayList<Req>()
    override fun get(req: Req): RawResponse { sent += req; return reply() }
}

fun json(body: String, status: Int = 200, type: String? = "application/json; charset=utf-8") = RawResponse(status, type, ByteArrayInputStream(body.toByteArray()))

class ConnectorHttpTest {
    private val res = FakeResolver(mapOf("api.example.com" to listOf("93.184.216.34"), "evil.example.com" to listOf("10.0.0.7"), "mixed.example.com" to listOf("8.8.8.8", "192.168.1.9")))
    private fun req(host: String = "api.example.com") = Req("https://$host/v1/x", mapOf("Accept" to "application/json"))
    private fun fetch(host: String = "api.example.com", t: FakeTransport) = ConnectorHttp.fetch(req(host), host, res, t)
    private fun fail(f: Fetch) = (f as Fetch.Fail).why

    @Test fun `a good answer is parsed`() {
        val f = fetch(t = FakeTransport { json("""{"a":1}""") })
        assertEquals(1, ((f as Fetch.Json).root as JSONObject).getInt("a"))
        assertTrue(fetch(t = FakeTransport { json("[1,2]") }).let { (it as Fetch.Json).root is JSONArray })
    }

    @Test fun `a private address stops the call before anything is sent`() {
        val t = FakeTransport { json("{}") }
        assertEquals(ConnFail.PRIVATE, fail(fetch("evil.example.com", t)))
        assertEquals(ConnFail.PRIVATE, fail(fetch("mixed.example.com", t)))
        assertTrue(t.sent.isEmpty())
    }

    @Test fun `no dns answer is no network and the url must carry the connection host`() {
        assertEquals(ConnFail.NO_NET, fail(fetch("gone.example.com", FakeTransport { json("{}") })))
        val t = FakeTransport { json("{}") }
        assertEquals(ConnFail.ADDRESS, fail(ConnectorHttp.fetch(Req("https://other.example.com/x", emptyMap()), "api.example.com", res, t)))
        assertEquals(ConnFail.ADDRESS, fail(ConnectorHttp.fetch(Req("http://api.example.com/x", emptyMap()), "api.example.com", res, t)))
        assertEquals(ConnFail.ADDRESS, fail(ConnectorHttp.fetch(Req("https://api.example.com:8080/x", emptyMap()), "api.example.com", res, t)))
        assertEquals(ConnFail.ADDRESS, fail(ConnectorHttp.fetch(Req("https://api.example.com@evil.com/x", emptyMap()), "api.example.com", res, t)))
        assertTrue(t.sent.isEmpty())
    }

    @Test fun `status codes map to the plain failure classes`() {
        fun f(code: Int) = fail(fetch(t = FakeTransport { json("{}", code) }))
        assertEquals(ConnFail.AUTH, f(401)); assertEquals(ConnFail.AUTH, f(403)); assertEquals(ConnFail.RATE, f(429))
        assertEquals(ConnFail.SERVER, f(500)); assertEquals(ConnFail.SERVER, f(503))
        assertEquals(ConnFail.UNEXPECTED, f(404)); assertEquals(ConnFail.UNEXPECTED, f(301)); assertEquals(ConnFail.UNEXPECTED, f(302)); assertEquals(ConnFail.UNEXPECTED, f(307))
    }

    @Test fun `not json, wrong type or broken json is an unexpected answer`() {
        assertEquals(ConnFail.UNEXPECTED, fail(fetch(t = FakeTransport { json("<html>", type = "text/html") })))
        assertEquals(ConnFail.UNEXPECTED, fail(fetch(t = FakeTransport { json("{}", type = null) })))
        assertEquals(ConnFail.UNEXPECTED, fail(fetch(t = FakeTransport { json("{oops") })))
        assertEquals(ConnFail.UNEXPECTED, fail(fetch(t = FakeTransport { json("42") })))
        assertEquals(ConnFail.UNEXPECTED, fail(fetch(t = FakeTransport { json("") })))
        assertNotNull((fetch(t = FakeTransport { json("{}", type = "application/vnd.api+json") }) as? Fetch.Json))
    }

    @Test fun `the size cap is enforced while reading, not from a header`() {
        val big = """{"x":"${"a".repeat(ConnectorHttp.MAX_BYTES + 10)}"}"""
        assertEquals(ConnFail.UNEXPECTED, fail(fetch(t = FakeTransport { json(big) })))
        // an endless stream is stopped, not read to the end
        val endless = object : InputStream() { var n = 0L; override fun read(): Int { n++; return 'a'.code } }
        assertEquals(ConnFail.UNEXPECTED, fail(fetch(t = FakeTransport { RawResponse(200, "application/json", endless) })))
        assertTrue(endless.n < ConnectorHttp.MAX_BYTES + 100_000)
    }

    @Test fun `timeouts and network errors are told apart`() {
        assertEquals(ConnFail.SLOW, fail(fetch(t = FakeTransport { throw SocketTimeoutException("x") })))
        assertEquals(ConnFail.NO_NET, fail(fetch(t = FakeTransport { throw UnknownHostException("x") })))
        assertEquals(ConnFail.NO_NET, fail(fetch(t = FakeTransport { throw IOException("reset") })))
        assertEquals(ConnFail.PRIVATE, fail(fetch(t = FakeTransport { throw IOException("wrapped", PrivateAddressException()) })))
        assertEquals(ConnFail.SLOW, fail(fetch(t = FakeTransport { throw IOException("wrapped", SocketTimeoutException()) })))
    }

    @Test fun `a failure never carries the url, the body or a key`() {
        val f = fetch(t = FakeTransport { json("secret-body-sk-live-123", 500) })
        assertEquals("C_SERVER", (f as Fetch.Fail).why.code)
        assertFalse(f.why.code.contains("sk-live"))
    }

    // --- building the request ---

    private val spec: WidgetSpec = WidgetSpecJson.parse(JSONObject("""{"v":1,"name":"W","w":2,"h":2,
      "vars":[{"id":"lat","type":"text","init":"9.93"},{"id":"t","type":"num","init":"0"}],
      "tables":[{"id":"notes","cols":["line:text"],"max":5,"keep_days":5}],
      "inputs":[{"id":"in_q","type":"text"}],
      "calc":[{"id":"total","op":"count","table":"notes","where":"all"}],
      "ui_root":"n0","components":[{"id":"n0","component":"Text","text":"x"}]}"""))
    private val state = WState(mapOf("lat" to "9.93", "t" to "0"), mapOf("notes" to listOf(WRow(1, mapOf("line" to "my private note"), 0))))
    private fun env() = Env(spec, state, mapOf("in_q" to "typed secret"), 1_790_000_000_000L, ZoneOffset.UTC)
    private fun conn(auth: String = "none", name: String = "", base: String = "https://api.example.com/v1") =
        Connection("conn_ab12cd", "http", "Weather", base, "api.example.com", auth, name, "", 0)
    private fun call(path: String = "/forecast", vararg q: String) = CallDef("c", "x", "http", "GET", path, query = q.toList())

    @Test fun `the request goes to the connection host with vars and literals only`() {
        val r = CallRequest.build(conn(), call("/forecast", "latitude=var.lat", "current='temperature_2m", "day=today"), env(), null)!!
        assertEquals("https://api.example.com/v1/forecast?latitude=9.93&current=temperature_2m&day=2026-09-21", r.url.replace(Regex("day=\\d{4}-\\d{2}-\\d{2}"), "day=2026-09-21"))
        assertEquals("application/json", r.headers["Accept"]); assertNotNull(r.headers["User-Agent"])
        assertEquals(setOf("Accept", "User-Agent"), r.headers.keys)
    }

    @Test fun `widget data never reaches the request, in the address, the host or the headers`() {
        for (q in listOf("q=input.in_q", "n=row.line", "n=calc.total")) assertNull(q, CallRequest.build(conn(), call("/f", q), env(), null))
        val r = CallRequest.build(conn(), call("/f", "q='fixed"), env(), null)!!
        val all = r.url + r.headers.toString()
        assertFalse(all.contains("typed secret")); assertFalse(all.contains("my private note")); assertEquals("api.example.com", java.net.URI(r.url).host)
        assertNull(CallRequest.build(conn(), call("/../x"), env(), null)); assertNull(CallRequest.build(conn(), call("//evil.com/x"), env(), null))
        assertNull(CallRequest.build(conn(), call("/f", "a b=1"), env(), null))
    }

    @Test fun `values are encoded so they cannot add parameters or break out`() {
        val r = CallRequest.build(conn(), call("/f", "q='a&b=c d#e"), env(), null)!!
        assertEquals("https://api.example.com/v1/f?q=a%26b%3Dc%20d%23e", r.url)
    }

    @Test fun `the key is placed by the phone in exactly one place`() {
        val b = CallRequest.build(conn("bearer"), call(), env(), "K1")!!
        assertEquals("Bearer K1", b.headers["Authorization"]); assertFalse(b.url.contains("K1"))
        val h = CallRequest.build(conn("header", "X-Api-Key"), call(), env(), "K2")!!
        assertEquals("K2", h.headers["X-Api-Key"]); assertFalse(h.url.contains("K2"))
        val q = CallRequest.build(conn("query", "api_key"), call("/f", "a='1"), env(), "K 3")!!
        assertEquals("https://api.example.com/v1/f?a=1&api_key=K%203", q.url); assertFalse(q.headers.values.any { it.contains("K 3") })
        val none = CallRequest.build(conn("none"), call(), env(), "K4")!!
        assertFalse(none.url.contains("K4")); assertFalse(none.headers.values.any { it.contains("K4") })
    }

    @Test fun `a key with a line break is refused, not sent`() {
        assertNull(CallRequest.build(conn("bearer"), call(), env(), "K\r\nX-Evil: 1"))
        assertNull(CallRequest.build(conn("header", "X-Api-Key"), call(), env(), "a\nb"))
    }

    @Test fun `the plain copy has no dash, arrow, brand or blame`() {
        for (f in ConnFail.entries) for (s in listOf(ConnCopy.line(f, "2 h ago"), ConnCopy.button(f).orEmpty())) {
            assertFalse(s, s.contains('\u2014') || s.contains('\u2013') || s.contains("->") || s.contains('\u2192'))
            assertFalse(s, s.contains("401") || s.contains("403") || s.contains("HTTP"))
            assertTrue(f.name, ConnCopy.line(f, null).isNotBlank())
        }
        assertEquals("That service did not accept your key. It may have changed.", ConnCopy.line(ConnFail.AUTH, null))
        assertEquals("Fix key", ConnCopy.button(ConnFail.AUTH))
        assertTrue(ConnCopy.line(ConnFail.SERVER, "2 h ago").contains("2 h ago"))
        assertEquals(VType.NUM, VType.of("num"))
    }
}
