package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ajstudio.pomodecklauncher.data.KeyVaultException
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.widget.ApiCardParams
import com.ajstudio.pomodecklauncher.widget.CallDef
import com.ajstudio.pomodecklauncher.widget.connector.CallRequest
import com.ajstudio.pomodecklauncher.widget.connector.ConnCopy
import com.ajstudio.pomodecklauncher.widget.connector.ConnFail
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnShapes
import com.ajstudio.pomodecklauncher.widget.mcp.HttpUrlMcpTransport
import com.ajstudio.pomodecklauncher.widget.mcp.McpClient
import com.ajstudio.pomodecklauncher.widget.mcp.McpResult
import com.ajstudio.pomodecklauncher.widget.mcp.McpTools
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorGuard
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorHttp
import com.ajstudio.pomodecklauncher.widget.connector.Fetch
import com.ajstudio.pomodecklauncher.widget.connector.HttpUrlTransport
import com.ajstudio.pomodecklauncher.widget.connector.JsonMap
import com.ajstudio.pomodecklauncher.widget.connector.SystemResolver
import com.ajstudio.pomodecklauncher.widget.connector.WidgetRefresh
import com.ajstudio.pomodecklauncher.widget.store.StoreCatalogue
import com.ajstudio.pomodecklauncher.widget.store.StorePrefill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Pill = RoundedCornerShape(50)

/** What the setup screens say about a failed Test: the plain line, without the "showing what I had" part that only fits a widget. */
internal fun setupLine(f: ConnFail) = ConnCopy.line(f).replace(" Showing what I had.", "")

private val KEY_PLACES = listOf("header" to "As a header", "query" to "In the address", "bearer" to "As a bearer token", "none" to "No key")

/** A text field in the sheet style. [secret] hides what is typed. */
@Composable
internal fun Field(label: String, value: String, onChange: (String) -> Unit, hint: String = "", secret: Boolean = false, lines: Int = 1, keyboard: KeyboardType = KeyboardType.Text) {
    Text(label, color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
    BasicTextField(
        value = value, onValueChange = onChange, maxLines = lines, singleLine = lines == 1,
        textStyle = TextStyle(color = TextMain, fontSize = Tokens.Type.BODY.sp.sp), cursorBrush = SolidColor(Green),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else keyboard, imeAction = if (lines == 1) ImeAction.Next else ImeAction.Default, autoCorrectEnabled = false),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).padding(Tokens.Space.S3), Alignment.CenterStart) {
                if (value.isEmpty() && hint.isNotEmpty()) Text(hint, color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp)
                inner()
            }
        },
    )
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = Tokens.MinTouch).clip(Pill).background(Surface2).border(if (selected) 2.dp else 1.dp, if (selected) Green else Separator, Pill)
            .clickable(onClick = onClick).padding(horizontal = Tokens.Space.S4),
        Alignment.Center,
    ) { Text(label, color = TextMain, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium) }
}

/**
 * S12 and S13: the list of connections and the form to add or change one. A connection is one public https address and,
 * if the service needs one, a key that is kept in this phone's secure store and never shown again.
 */
@Composable
fun ConnectionsDialog(prefill: StorePrefill? = null, onClose: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val store = remember { SqliteUsageStore.get(ctx) }
    val scope = rememberCoroutineScope()
    val list = remember { mutableStateListOf<Connection>() }
    var editing by remember { mutableStateOf<Connection?>(null) }
    var adding by remember { mutableStateOf(prefill != null) }
    var showStore by remember { mutableStateOf(false) }
    // A server (MCP) connection being added or changed, and whether to open straight on its tool list.
    var server by remember { mutableStateOf<Pair<Connection?, Boolean>?>(null) }
    var sure by remember { mutableStateOf<String?>(null) }
    var line by remember { mutableStateOf<String?>(null) }
    fun reload() { scope.launch { val l = withContext(Dispatchers.IO) { store.connections() }; list.clear(); list.addAll(l) } }
    remember { reload(); 0 }

    if (showStore) StoreDialog { showStore = false; reload() }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().padding(Tokens.Space.S4), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S3)) {
            val srv = server
            if (srv != null) {
                McpSetup(srv.first, store, srv.second, onDone = { server = null; reload() })
            } else if (adding || editing != null) {
                ConnectionForm(editing, store, prefill, onDone = { adding = false; editing = null; if (prefill != null) onClose() else reload() })
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    SheetTitle("Connections"); TextAction("Done", onClick = onClose)
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
                    if (list.isEmpty()) SheetBody("No connections yet. A connection lets a widget bring in numbers from a service you use.")
                    for (c in list) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).padding(Tokens.Space.S3)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
                            Column(Modifier.weight(1f)) {
                                Text(c.label, color = TextMain, fontSize = Tokens.Type.CARD_TITLE.sp.sp, fontWeight = FontWeight.Medium)
                                Text(c.host, color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp)
                            }
                            Text(if (c.hasKey) "key saved" else "no key", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp,
                                modifier = Modifier.clip(Pill).background(Surface1).padding(horizontal = 10.dp, vertical = 3.dp))
                            Text(if (c.kind == Connection.MCP) "Server" else "API", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
                            if (sure == c.id) {
                                Text("Delete it and its key?", color = TextMain, fontSize = Tokens.Type.BODY.sp.sp, modifier = Modifier.weight(1f))
                                TextAction("Delete") {
                                    sure = null
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            WidgetRefresh.vault().forget(c.id); store.deleteConnection(c.id)
                                            store.clearMeta(ConnShapes.key(c.id)); store.clearMeta(McpTools.toolsKey(c.id))
                                        }
                                        reload()
                                    }
                                }
                                TextAction("Keep it") { sure = null }
                            } else {
                                TextAction("Test") {
                                    line = "Checking ${c.label}..."
                                    scope.launch {
                                        val f = withContext(Dispatchers.IO) { testSaved(c, store, ctx) }
                                        line = if (f == null) "${c.label}: Worked" else "${c.label}: ${setupLine(f)}"
                                    }
                                }
                                if (c.kind == Connection.MCP) TextAction("Tools") { server = c to true }
                                TextAction("Edit") { if (c.kind == Connection.MCP) server = c to false else editing = c }
                                TextAction("Delete") { sure = c.id }
                            }
                        }
                    }
                }
                line?.let { SheetBody(it) }
                PrimaryButton("Add connection", modifier = Modifier.fillMaxWidth()) { line = null; adding = true }
                TextAction("Add a server") { line = null; server = null to false }
                TextAction("Store of ready-made connections") { showStore = true }
                SheetBody("Your key stays on this phone.")
            }
        }
    }
}

private fun testSaved(c: Connection, store: SqliteUsageStore, appCtx: android.content.Context): ConnFail? {
    val secret = if (c.auth != "none" && c.hasKey) try { WidgetRefresh.vault().read(c.id, c.secretEnc) } catch (_: KeyVaultException) { return ConnFail.KEY } else null
    if (c.kind == Connection.MCP) return (McpClient(c, secret, SystemResolver, HttpUrlMcpTransport()).listTools() as? McpResult.Fail)?.why
    val e = StoreCatalogue.bundled { appCtx.assets.open(StoreCatalogue.ASSET) }.entries.firstOrNull { it.host == c.host }?.paths?.firstOrNull()
    val path = e?.path ?: "/"
    val (f, root) = probe(c, secret, path, e?.query.orEmpty())
    if (f == null && root != null) ConnShapes.record(WidgetRefresh.meta(store), c.id, path, root)
    return f
}

/** One GET like the Test button. Gives the failure, or the parsed answer so its field names and types can be remembered. The answer is never shown or stored. */
internal fun probe(c: Connection, secret: String?, path: String, query: List<String> = emptyList()): Pair<ConnFail?, Any?> {
    val req = CallRequest.build(c, CallDef("test", "x", "http", "GET", path, query = literalQuery(query)), if (query.isEmpty()) null else emptyEnv(), secret) ?: return ConnFail.ADDRESS to null
    return when (val f = ConnectorHttp.fetch(req, c.host, SystemResolver, HttpUrlTransport())) {
        is Fetch.Fail -> f.why to null
        is Fetch.Json -> null to f.root
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun ColumnScope.ConnectionForm(existing: Connection?, store: SqliteUsageStore, prefill: StorePrefill?, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(existing?.label ?: prefill?.name.orEmpty()) }
    var address by remember { mutableStateOf(existing?.baseUrl ?: prefill?.address.orEmpty()) }
    var auth by remember { mutableStateOf(existing?.auth ?: prefill?.auth ?: "header") }
    var authName by remember { mutableStateOf(existing?.authName ?: prefill?.authName.orEmpty()) }
    var key by remember { mutableStateOf("") }
    var testPath by remember { mutableStateOf(prefill?.testPath ?: "/") }
    var result by remember { mutableStateOf<String?>(null) }
    var noStore by remember { mutableStateOf(false) }
    var explain by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    // The path and the parsed answer of the last Test that worked: only its field names and types are kept, and only when the connection is saved.
    var probed by remember { mutableStateOf<Pair<String, Any>?>(null) }

    fun draft(secretEnc: String): Pair<Connection?, String?> {
        val base = ConnectorGuard.parseBase(address) ?: return null to ConnCopy.line(ConnFail.ADDRESS)
        if (name.isBlank() || name.trim().length > 24) return null to "Give it a name of 1 to 24 characters."
        val aName = if (auth == "header" || auth == "query") authName.trim() else ""
        if (!ConnectorGuard.authNameOk(auth, aName)) return null to "Use a plain name for the header or parameter, like X-Api-Key or api_key."
        val id = existing?.id ?: Connection.newId()
        return Connection(id, Connection.HTTP, name.trim(), "https://" + base.host + base.path, base.host, auth, aName, secretEnc, existing?.created ?: System.currentTimeMillis()) to null
    }

    SheetTitle(if (existing == null) "Add a connection" else "Change connection")
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
        Field("Name", name, { name = it.take(24) }, "Weather")
        Field("Web address", address, { address = it.take(200) }, "https://...", keyboard = KeyboardType.Uri)
        SheetBody("Pomo will only talk to this one address.")
        Text("Where the key goes", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
        androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalArrangement = Arrangement.spacedBy(Tokens.TouchGap)) {
            for ((id, label) in KEY_PLACES) Chip(label, auth == id) { auth = id }
        }
        if (auth == "header" || auth == "query") Field(if (auth == "header") "Name of the header" else "Name of the parameter", authName, { authName = it.take(40) }, if (auth == "header") "X-Api-Key" else "api_key")
        if (auth != "none") {
            Field("Key", key, { key = it.take(2000) }, if (existing?.hasKey == true) "key saved. Paste a new one to replace it." else "Paste your key", secret = true)
            SheetBody("Your key stays on this phone.")
        }
        Field("Test address (optional)", testPath, { testPath = it.take(120) }, "/")
        result?.let { Text(it, color = TextMain, fontSize = Tokens.Type.BODY.sp.sp) }
        if (noStore) PrimaryButton("Save without key", modifier = Modifier.fillMaxWidth()) {
            val (c, err) = draft("")
            if (c == null) { result = err; return@PrimaryButton }
            scope.launch { withContext(Dispatchers.IO) { store.saveConnection(c.copy(auth = "none", authName = "")) }; onDone() }
        }
        Text("What is this?", color = TextMuted, fontSize = Tokens.Type.LABEL.sp.sp, modifier = Modifier.clickable { explain = !explain }.padding(vertical = Tokens.Space.S2))
        if (explain) SheetBody("A connection lets a widget read numbers from a service. You give the address and, if the service needs one, your key. Pomo keeps the key in this phone's secure store.")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
        TextAction("Cancel", onClick = onDone)
        TextAction(if (busy) "Testing..." else "Test") {
            if (busy) return@TextAction
            val (c, err) = draft(existing?.secretEnc.orEmpty())
            if (c == null) { result = err; return@TextAction }
            busy = true; result = "Checking..."
            scope.launch {
                val f = withContext(Dispatchers.IO) {
                    val secret = when {
                        auth == "none" -> null
                        key.isNotBlank() -> key.trim()
                        existing?.hasKey == true -> try { WidgetRefresh.vault().read(existing.id, existing.secretEnc) } catch (_: KeyVaultException) { return@withContext ConnFail.KEY }
                        else -> return@withContext ConnFail.KEY
                    }
                    val p = testPath.trim().ifEmpty { "/" }
                    val (fail, root) = probe(c, secret, p, if (prefill != null && p == prefill.testPath) prefill.testQuery else emptyList())
                    probed = if (fail == null && root != null) p to root else null
                    fail
                }
                result = if (f == null) "Worked" else setupLine(f)
                busy = false
            }
        }
        PrimaryButton("Save", modifier = Modifier.weight(1f)) {
            var enc = existing?.secretEnc.orEmpty()
            val (c0, err) = draft(enc)
            if (c0 == null) { result = err; return@PrimaryButton }
            if (auth != "none" && key.isBlank() && enc.isEmpty()) { result = "Paste your key, or pick No key."; return@PrimaryButton }
            scope.launch {
                val out = withContext(Dispatchers.IO) {
                    val vault = WidgetRefresh.vault()
                    if (auth == "none") { vault.forget(c0.id); enc = "" }
                    else if (key.isNotBlank()) try { enc = vault.save(c0.id, key.trim()) } catch (_: KeyVaultException) { return@withContext ConnFail.KEY_STORE }
                    store.saveConnection(c0.copy(secretEnc = enc))
                    probed?.let { ConnShapes.record(WidgetRefresh.meta(store), c0.id, it.first, it.second) }
                    null
                }
                if (out != null) { noStore = true; result = ConnCopy.line(out) } else { key = ""; onDone() }
            }
        }
    }
}

/** What the API card sheet's Test shows: the one value that was found, or the plain line for why not. The value stays on the screen. */
private fun tryApiCard(c: Connection, p: ApiCardParams, store: SqliteUsageStore): String {
    val secret = if (c.auth != "none") (if (c.hasKey) try { WidgetRefresh.vault().read(c.id, c.secretEnc) } catch (_: KeyVaultException) { return setupLine(ConnFail.KEY) } else return setupLine(ConnFail.KEY)) else null
    val query = p.query.mapNotNull { l -> val i = l.indexOf('='); if (i > 0) l.substring(0, i).trim() + "='" + l.substring(i + 1).trim() else null }
    val env = com.ajstudio.pomodecklauncher.widget.Env(emptySpec, com.ajstudio.pomodecklauncher.widget.WState(), emptyMap(), System.currentTimeMillis(), java.time.ZoneId.systemDefault())
    val req = CallRequest.build(c, CallDef("t", "x", "http", "GET", p.path.trim(), query = query), env, secret) ?: return setupLine(ConnFail.ADDRESS)
    return when (val f = ConnectorHttp.fetch(req, c.host, SystemResolver, HttpUrlTransport())) {
        is Fetch.Fail -> setupLine(f.why)
        is Fetch.Json -> { ConnShapes.record(WidgetRefresh.meta(store), c.id, p.path.trim().ifEmpty { "/" }, f.root); JsonMap.pointer(f.root, p.pointer.trim().let { if (it.isEmpty() || it.startsWith("/")) it else "/$it" })
            ?.takeIf { it !is org.json.JSONObject && it !is org.json.JSONArray }?.toString()?.take(40)?.let { "Found: $it" } ?: "I got an answer, but not a single value at that spot." }
    }
}

/** `name=value` settings as call literals (`name='value`), the only thing a call may send besides vars. */
internal fun literalQuery(q: List<String>) = StoreCatalogue.literals(q)

internal fun emptyEnv() = com.ajstudio.pomodecklauncher.widget.Env(emptySpec, com.ajstudio.pomodecklauncher.widget.WState(), emptyMap(), System.currentTimeMillis(), java.time.ZoneId.systemDefault())

private val emptySpec by lazy {
    com.ajstudio.pomodecklauncher.widget.WidgetValidator.validate(com.ajstudio.pomodecklauncher.widget.Templates.build(com.ajstudio.pomodecklauncher.widget.TemplateId.COUNTER)).spec!!
}

/** The API card: pick a connection, say where the number sits, see it, then preview the widget. Nothing here goes to the cloud. */
@Composable
fun ApiCardSheet(onPreview: (ApiCardParams) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val store = remember { SqliteUsageStore.get(ctx) }
    val scope = rememberCoroutineScope()
    val conns = remember { mutableStateListOf<Connection>() }
    var picked by remember { mutableStateOf<String?>(null) }
    var label by remember { mutableStateOf("") }
    var path by remember { mutableStateOf("/") }
    var query by remember { mutableStateOf("") }
    var pointer by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var manage by remember { mutableStateOf(false) }
    fun reload() { scope.launch { val l = withContext(Dispatchers.IO) { store.connections() }; conns.clear(); conns.addAll(l); if (picked == null || l.none { it.id == picked }) picked = l.firstOrNull()?.id } }
    remember { reload(); 0 }
    if (manage) ConnectionsDialog { manage = false; reload() }
    val chosen = conns.firstOrNull { it.id == picked }
    fun params() = ApiCardParams(chosen?.id ?: "conn_000000", label.ifBlank { "Reading" }, path.trim().ifEmpty { "/" }, query.lines().map { it.trim() }.filter { it.isNotEmpty() }, pointer.trim(), unit.trim())

    WidgetSheet(onClose) {
        SheetTitle("API card")
        SheetBody("Show one number from a service. Pick a connection, then say where the number sits.")
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            if (conns.isEmpty()) SheetBody("You have no connections yet.")
            else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap)) {
                for (c in conns) Chip(c.label, picked == c.id) { picked = c.id }
            }
            TextAction(if (conns.isEmpty()) "Add connection" else "Manage connections") { manage = true }
            Field("Name on the card", label, { label = it.take(24) }, "Temperature")
            Field("Path on the service", path, { path = it.take(120) }, "/v1/forecast")
            Field("Extra settings, one per line", query, { query = it.take(300) }, "city=Kochi", lines = 3)
            Field("Where the number sits", pointer, { pointer = it.take(100) }, "/current/temperature")
            Field("Unit (optional)", unit, { unit = it.take(8) }, "C")
            result?.let { Text(it, color = TextMain, fontSize = Tokens.Type.BODY.sp.sp) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
            TextAction("Test") {
                val c = chosen ?: run { result = ConnCopy.line(ConnFail.NEEDS_CONN); return@TextAction }
                result = "Checking..."
                val p = params()
                scope.launch { result = withContext(Dispatchers.IO) { tryApiCard(c, p, store) } }
            }
            PrimaryButton("Preview", enabled = chosen != null && pointer.isNotBlank(), modifier = Modifier.weight(1f)) { onPreview(params()) }
        }
    }
}
