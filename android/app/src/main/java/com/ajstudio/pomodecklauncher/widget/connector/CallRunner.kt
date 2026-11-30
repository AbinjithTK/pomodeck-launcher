package com.ajstudio.pomodecklauncher.widget.connector

import com.ajstudio.pomodecklauncher.data.KeyVault
import com.ajstudio.pomodecklauncher.data.KeyVaultException
import com.ajstudio.pomodecklauncher.widget.CallDef
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import java.time.ZoneId

/** A few small values kept on the phone (counters, last times). "Delete everything" clears every key that starts with `w.`. */
interface Meta {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

/**
 * Makes the real calls for one widget: finds its connection by the spec's ref, opens the key only to build this one request,
 * checks the caps, sends, and maps the answer. Every failure comes back as a [ConnFail] code and nothing else. The key is never
 * logged, never put in an error, and never leaves [CallRequest.build].
 */
class CallRunner(
    private val widgetId: String,
    private val spec: WidgetSpec,
    private val conns: ConnectorStore,
    private val vault: KeyVault,
    private val meta: Meta,
    private val resolver: Resolver = SystemResolver,
    private val transport: HttpTransport = HttpUrlTransport(),
    private val zone: ZoneId = ZoneId.systemDefault(),
) : CallFetcher {
    override fun fetch(call: CallDef, env: Env): CallOutcome {
        val ref = spec.connectors.firstOrNull { it.id == call.conn }?.ref ?: return fail(ConnFail.NEEDS_CONN)
        val conn = conns.connection(ref) ?: return fail(ConnFail.NEEDS_CONN)
        val secret = when {
            conn.auth == "none" -> null
            !conn.hasKey -> return fail(ConnFail.KEY)
            else -> try { vault.read(conn.id, conn.secretEnc) } catch (_: KeyVaultException) { return fail(ConnFail.KEY) }
        }
        val now = env.now
        val day = CallCaps.day(now, zone)
        val own = "w.calls.$widgetId"; val all = "w.calls.all"; val at = "w.callat.$widgetId.${call.id}"
        CallCaps.check(CallCaps.count(meta.get(own), day), CallCaps.count(meta.get(all), day), meta.get(at)?.toLongOrNull(), now)?.let { return fail(it) }
        val req = CallRequest.build(conn, call, env, secret) ?: return fail(ConnFail.ADDRESS)
        // The attempt counts even if it fails, so a broken service cannot be hammered.
        meta.put(own, CallCaps.bump(meta.get(own), day)); meta.put(all, CallCaps.bump(meta.get(all), day)); meta.put(at, now.toString())
        return when (val f = ConnectorHttp.fetch(req, conn.host, resolver, transport)) {
            is Fetch.Fail -> fail(f.why)
            is Fetch.Json -> JsonMap.apply(f.root, call, spec.tables.associate { it.id to it.max })?.let { CallOutcome.Ok(it) } ?: fail(ConnFail.UNEXPECTED)
        }
    }

    private fun fail(f: ConnFail) = CallOutcome.Fail(f.code)
}

/** Fake answers for the validator's dry run, built from each call's own `map`. Never touches the network. */
class DryFetcher(private val spec: WidgetSpec) : CallFetcher {
    override fun fetch(call: CallDef, env: Env): CallOutcome {
        val entries = call.map.mapNotNull { JsonMap.parseEntry(it) }
        fun sample(t: com.ajstudio.pomodecklauncher.widget.VType) = when (t) {
            com.ajstudio.pomodecklauncher.widget.VType.TEXT -> "x"; com.ajstudio.pomodecklauncher.widget.VType.BOOL -> "true"; else -> "1"
        }
        val vars = entries.filter { it.table == null }.associate { it.target to sample(it.type) }
        val rows = entries.filter { it.table != null }.groupBy { it.table!! }.mapValues { (_, es) -> List(3) { es.associate { e -> e.target to sample(e.type) } } }
        return CallOutcome.Ok(Mapped(vars, rows))
    }
}

/** The Test button on a connection: one GET of a path, with the key as typed (not saved yet). Never shows the body. */
object ConnectionTester {
    /** Null means "Worked". */
    fun test(conn: Connection, secret: String?, path: String, resolver: Resolver = SystemResolver, transport: HttpTransport = HttpUrlTransport()): ConnFail? {
        val req = CallRequest.build(conn, CallDef("test", "x", "http", "GET", path), null, secret) ?: return ConnFail.ADDRESS
        return (ConnectorHttp.fetch(req, conn.host, resolver, transport) as? Fetch.Fail)?.why
    }
}
