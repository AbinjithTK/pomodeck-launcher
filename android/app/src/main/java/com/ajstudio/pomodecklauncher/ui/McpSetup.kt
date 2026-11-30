package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.data.KeyVaultException
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.widget.connector.ConnCopy
import com.ajstudio.pomodecklauncher.widget.connector.ConnFail
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorGuard
import com.ajstudio.pomodecklauncher.widget.connector.SystemResolver
import com.ajstudio.pomodecklauncher.widget.connector.WidgetRefresh
import com.ajstudio.pomodecklauncher.widget.mcp.ConfirmAsk
import com.ajstudio.pomodecklauncher.widget.mcp.HttpUrlMcpTransport
import com.ajstudio.pomodecklauncher.widget.mcp.McpClient
import com.ajstudio.pomodecklauncher.widget.mcp.McpPolicy
import com.ajstudio.pomodecklauncher.widget.mcp.McpResult
import com.ajstudio.pomodecklauncher.widget.mcp.McpTool
import com.ajstudio.pomodecklauncher.widget.mcp.McpTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The plain line for a server Test: how many tools it shows, or why not. */
internal fun toolsLine(n: Int) = if (n == 0) "Worked. The server shows no tools." else if (n == 1) "Worked. The server shows 1 tool." else "Worked. The server shows $n tools."

/** The key (token) of a saved connection, or null when it has none. A lost key is a [ConnFail.KEY]. */
private fun tokenOf(c: Connection): Pair<String?, ConnFail?> =
    if (c.auth == "none") null to null
    else if (!c.hasKey) null to ConnFail.KEY
    else try { WidgetRefresh.vault().read(c.id, c.secretEnc) to null } catch (_: KeyVaultException) { null to ConnFail.KEY }

/** `tools/list` for a saved connection, on the calling thread. */
private fun fetchTools(c: Connection, token: String?): McpResult<List<McpTool>> =
    McpClient(c, token, SystemResolver, HttpUrlMcpTransport()).listTools()

/** Keeps the person's ticks by name when the list is read again. At most [McpTools.MAX_ON] stay on. */
private fun withTicks(fresh: List<McpTool>, old: List<McpTool>): List<McpTool> {
    val on = old.filter { it.on }.map { it.name }.toSet()
    var n = 0
    return fresh.map { t -> t.withOn((t.name in on && n < McpTools.MAX_ON).also { if (it) n++ }) }
}

/**
 * S14: add or change a server connection, then pick what widgets may use. Same shape as the web connection form: a name, an address and an
 * access token. The token is kept in this phone's secure store and never shown again. Only the ticked tools may ever go to a widget build.
 */
@Composable
internal fun ColumnScope.McpSetup(existing: Connection?, store: SqliteUsageStore, startAtTools: Boolean, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(if (startAtTools) existing else null) }
    var name by remember { mutableStateOf(existing?.label.orEmpty()) }
    var address by remember { mutableStateOf(existing?.baseUrl.orEmpty()) }
    var token by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val tools = remember { mutableStateListOf<McpTool>() }
    var toolsNote by remember { mutableStateOf<String?>(null) }

    fun loadTools(c: Connection) {
        toolsNote = "Asking the server..."
        scope.launch {
            val old = withContext(Dispatchers.IO) { McpTools.decode(store.meta(McpTools.toolsKey(c.id))) }
            val r = withContext(Dispatchers.IO) { val (tk, bad) = tokenOf(c); if (bad != null) McpResult.Fail(bad) else fetchTools(c, tk) }
            when (r) {
                is McpResult.Fail -> { toolsNote = setupLine(r.why); tools.clear(); tools.addAll(old) }
                is McpResult.Ok -> { tools.clear(); tools.addAll(withTicks(r.value, old)); toolsNote = if (r.value.isEmpty()) toolsLine(0) else null }
            }
        }
    }
    remember { saved?.let { loadTools(it) }; 0 }

    fun draft(secretEnc: String): Pair<Connection?, String?> {
        val base = ConnectorGuard.parseBase(address) ?: return null to ConnCopy.line(ConnFail.ADDRESS)
        if (name.isBlank() || name.trim().length > 24) return null to "Give it a name of 1 to 24 characters."
        val hasKey = token.isNotBlank() || secretEnc.isNotEmpty()
        return Connection(existing?.id ?: Connection.newId(), Connection.MCP, name.trim(), "https://" + base.host + base.path, base.host,
            if (hasKey) "bearer" else "none", "", secretEnc, existing?.created ?: System.currentTimeMillis()) to null
    }

    val current = saved
    if (current != null) {
        SheetTitle("Pick what widgets may use")
        SheetBody("Choose up to ${McpTools.MAX_ON}. Only these are ever shown to the cloud when you ask for a widget, and only after you press Send.")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            toolsNote?.let { SheetBody(it) }
            for ((i, t) in tools.withIndex()) Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2)
                    .clickable {
                        val onCount = tools.count { it.on }
                        if (t.on) tools[i] = t.withOn(false)
                        else if (onCount < McpTools.MAX_ON) tools[i] = t.withOn(true)
                        else toolsNote = "That is ${McpTools.MAX_ON} already. Turn one off first."
                    }.padding(Tokens.Space.S3),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(t.name, color = TextMain, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (t.description.isNotEmpty()) Text(t.description, color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (McpPolicy.needsConfirm(t)) Text("Asks first", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Surface1).padding(horizontal = 10.dp, vertical = 3.dp))
                Text(if (t.on) "On" else "Off", color = if (t.on) Green else TextMuted, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(RoundedCornerShape(50)).border(if (t.on) 2.dp else 1.dp, if (t.on) Green else Separator, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp))
            }
            SheetBody("A tool that might change things always asks you first, each time, and never runs by itself.")
        }
        PrimaryButton("Done", modifier = Modifier.fillMaxWidth()) {
            val list = tools.toList()
            scope.launch { withContext(Dispatchers.IO) { store.setMeta(McpTools.toolsKey(current.id), McpTools.encode(list)) }; onDone() }
        }
        return
    }

    SheetTitle(if (existing == null) "Add a server" else "Change server")
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
        Field("Name", name, { name = it.take(24) }, "Notes")
        Field("Server address", address, { address = it.take(200) }, "https://...", keyboard = androidx.compose.ui.text.input.KeyboardType.Uri)
        SheetBody("Pomo will only talk to this one address.")
        Field("Access token (optional)", token, { token = it.take(2000) }, if (existing?.hasKey == true) "key saved. Paste a new one to replace it." else "Paste your token", secret = true)
        SheetBody("Your key stays on this phone.")
        result?.let { Text(it, color = TextMain, fontSize = Tokens.Type.BODY.sp.sp) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
        TextAction("Cancel", onClick = onDone)
        TextAction(if (busy) "Testing..." else "Test") {
            if (busy) return@TextAction
            val (c, err) = draft(existing?.secretEnc.orEmpty())
            if (c == null) { result = err; return@TextAction }
            busy = true; result = "Checking..."
            scope.launch {
                val r = withContext(Dispatchers.IO) {
                    val tk = when {
                        token.isNotBlank() -> token.trim()
                        existing?.hasKey == true -> try { WidgetRefresh.vault().read(existing.id, existing.secretEnc) } catch (_: KeyVaultException) { return@withContext McpResult.Fail(ConnFail.KEY) }
                        else -> null
                    }
                    fetchTools(c, tk)
                }
                result = when (r) { is McpResult.Fail -> setupLine(r.why); is McpResult.Ok -> toolsLine(r.value.size) }
                busy = false
            }
        }
        PrimaryButton("Save", modifier = Modifier.weight(1f)) {
            var enc = existing?.secretEnc.orEmpty()
            val (c0, err) = draft(enc)
            if (c0 == null) { result = err; return@PrimaryButton }
            scope.launch {
                val out = withContext(Dispatchers.IO) {
                    val vault = WidgetRefresh.vault()
                    if (token.isNotBlank()) try { enc = vault.save(c0.id, token.trim()) } catch (_: KeyVaultException) { return@withContext ConnFail.KEY_STORE }
                    val c = c0.copy(secretEnc = enc, auth = if (enc.isEmpty()) "none" else "bearer")
                    store.saveConnection(c)
                    saved = c
                    null
                }
                if (out != null) result = ConnCopy.line(out) else { token = ""; saved?.let { loadTools(it) } }
            }
        }
    }
}

/** "Ask {server} to run {tool}?" with every argument in plain words. Each run of a tool that might change things comes here first. */
@Composable
fun McpConfirmSheet(asks: List<ConfirmAsk>, onRun: () -> Unit, onCancel: () -> Unit) {
    WidgetSheet(onCancel) {
        SheetTitle("Before I run this")
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            for (a in asks) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).padding(Tokens.Space.S3)) {
                Text(a.title, color = TextMain, fontSize = Tokens.Type.BODY.sp.sp, fontWeight = FontWeight.Medium)
                for (l in a.lines) Text(l, color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp)
            }
            SheetBody("This server could change something on your side. I ask each time.")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
            TextAction("Not now", onClick = onCancel)
            PrimaryButton("Run it", modifier = Modifier.weight(1f), onClick = onRun)
        }
    }
}
