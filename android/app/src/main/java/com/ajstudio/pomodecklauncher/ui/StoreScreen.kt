package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.widget.CallDef
import com.ajstudio.pomodecklauncher.widget.connector.CallRequest
import com.ajstudio.pomodecklauncher.widget.connector.ConnFail
import com.ajstudio.pomodecklauncher.widget.connector.Connection
import com.ajstudio.pomodecklauncher.widget.connector.ConnectorHttp
import com.ajstudio.pomodecklauncher.widget.connector.Fetch
import com.ajstudio.pomodecklauncher.widget.connector.HttpUrlTransport
import com.ajstudio.pomodecklauncher.widget.connector.SystemResolver
import com.ajstudio.pomodecklauncher.widget.store.StoreCatalogue
import com.ajstudio.pomodecklauncher.widget.store.StoreEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Card = RoundedCornerShape(Tokens.Radius.L)
private val PillS = RoundedCornerShape(50)

/** What Try it shows: the plain line when it failed, otherwise the mapped fields (label and value). */
internal class TryResult(val line: String?, val fields: List<Pair<String, String>>)

/**
 * One real request for an entry, built and sent by the same code every widget call uses: https only, the entry's one host,
 * public addresses only, no redirects, a size cap. Only literals from the catalogue are sent. Nothing is saved.
 */
internal fun tryEntry(e: StoreEntry): TryResult {
    if (e.keyNeeded) return TryResult("This one needs a key. Add it first, then use Test on the Connections screen.", emptyList())
    val conn = Connection(Connection.newId(), Connection.HTTP, e.name, e.baseUrl, e.host, "none", "", "", System.currentTimeMillis())
    val p = e.paths.first()
    val req = CallRequest.build(conn, CallDef("try", "x", "http", "GET", p.path, query = literalQuery(p.query)), emptyEnv(), null)
        ?: return TryResult(setupLine(ConnFail.ADDRESS), emptyList())
    return when (val f = ConnectorHttp.fetch(req, conn.host, SystemResolver, HttpUrlTransport())) {
        is Fetch.Fail -> TryResult(setupLine(f.why), emptyList())
        is Fetch.Json -> TryResult(null, StoreCatalogue.mapped(f.root, e))
    }
}

/** S15: the store of ready-made connections. A card list, and one Docs page per entry with Try it and Add. */
@Composable
fun StoreDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val sql = remember { SqliteUsageStore.get(ctx) }
    val scope = rememberCoroutineScope()
    val parsed = remember { StoreCatalogue.bundled { ctx.assets.open(StoreCatalogue.ASSET) } }
    val conns = remember { mutableStateListOf<Connection>() }
    var open by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf<StoreEntry?>(null) }
    fun reload() { scope.launch { val l = withContext(Dispatchers.IO) { sql.connections() }; conns.clear(); conns.addAll(l) } }
    remember { reload(); 0 }
    adding?.let { ConnectionsDialog(StoreCatalogue.prefill(it)) { adding = null; reload() } }

    Dialog(onDismissRequest = { if (open != null) open = null else onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().padding(Tokens.Space.S4), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S3)) {
            val entry = parsed.entries.firstOrNull { it.id == open }
            if (entry == null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    SheetTitle("Store"); TextAction("Done", onClick = onClose)
                }
                SheetBody("Ready-made connections. Pick one, read what it gives, try it, then add it. Keys stay on this phone.")
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S3)) {
                    if (parsed.entries.isEmpty()) SheetBody("The store could not be read. Everything else still works.")
                    for (e in parsed.entries) StoreCard(e, StoreCatalogue.installed(e, conns), { open = e.id }, { adding = e })
                }
            } else {
                StoreDocs(entry, StoreCatalogue.installed(entry, conns), onBack = { open = null }, onAdd = { adding = entry })
            }
        }
    }
}

@Composable
private fun StoreCard(e: StoreEntry, installed: Boolean, onDocs: () -> Unit, onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(Card).background(Surface2).clickable(onClick = onDocs)
            .semantics { contentDescription = "${e.name}. ${e.summary} ${e.keyLine}. Tap for details." }.padding(Tokens.Space.S4),
        verticalArrangement = Arrangement.spacedBy(Tokens.Space.S3),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S4)) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface1), Alignment.Center) { Text(e.glyph, fontSize = 36.sp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S1)) {
                Text(e.name, color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                Text(e.summary, color = TextMuted, fontSize = 16.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap)) {
            Tag(e.keyLine)
            if (installed) Tag("Added", true)
            Box(Modifier.weight(1f))
            TextAction("Docs", onClick = onDocs)
            PrimaryButton(if (installed) "Add again" else "Add", onClick = onAdd)
        }
    }
}

@Composable
private fun Tag(text: String, on: Boolean = false) =
    Text(text, color = if (on) Green else TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp, modifier = Modifier.clip(PillS).background(Surface1).padding(horizontal = 10.dp, vertical = 4.dp))

@Composable
private fun Head(text: String) = Text(text, color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = Tokens.Space.S2))

@Composable
private fun Body(text: String) = Text(text, color = TextMuted, fontSize = 16.sp)

@Composable
private fun Code(text: String) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.M)).background(Surface2).horizontalScroll(rememberScrollState()).padding(Tokens.Space.S3)) {
        Text(text, color = TextMain, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
    }
}

/** The Docs page of one entry. Every line comes from the bundled catalogue. */
@Composable
private fun ColumnScope.StoreDocs(e: StoreEntry, installed: Boolean, onBack: () -> Unit, onAdd: () -> Unit) {
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    var result by remember(e.id) { mutableStateOf<TryResult?>(null) }
    var busy by remember(e.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        TextAction("Back", onClick = onBack)
        if (installed) Tag("Added", true)
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S4)) {
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2), Alignment.Center) { Text(e.glyph, fontSize = 44.sp) }
            Column {
                Text(e.name, color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                Text(e.summary, color = TextMuted, fontSize = 16.sp)
            }
        }
        Head("What it returns"); Body(e.returns)
        Head("Good for"); Body(e.suits)
        Head("Source")
        Body(e.host)
        for (p in e.paths) {
            Code(StoreCatalogue.pathText(p))
            if (p.note.isNotBlank()) Body(p.note)
        }
        Row(Modifier.clickable { runCatching { uri.openUri(e.docsUrl) } }.heightIn(min = Tokens.MinTouch), verticalAlignment = Alignment.CenterVertically) {
            Text("Open the provider docs", color = Green, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        Head("Key")
        Body(if (!e.keyNeeded) "No key needed." else "A free key is needed. ${e.keyWhere}")
        Head("Limits"); Body(e.limits)
        Head("Terms"); Body(e.terms)
        Head("Example request"); Code(e.exampleRequest)
        Head("Example answer"); Code(e.exampleResponse)
        Text("Checked on ${e.checked}", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp, modifier = Modifier.padding(top = Tokens.Space.S2))
        result?.let { r ->
            Head("Try it")
            if (r.line != null) Body(r.line)
            else {
                for ((label, v) in r.fields) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.M)).background(Surface2).padding(Tokens.Space.S3), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = TextMuted, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(v, color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                }
                Text("A real request, with sample settings. Nothing was saved.", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.heightIn(min = Tokens.MinTouch).clip(PillS).background(Surface2).clickable(enabled = !busy) {
                busy = true; result = TryResult("Checking...", emptyList())
                scope.launch { result = withContext(Dispatchers.IO) { tryEntry(e) }; busy = false }
            }.padding(horizontal = Tokens.Space.S5),
            Alignment.Center,
        ) { Text(if (busy) "Trying..." else "Try it", color = TextMain, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium) }
        PrimaryButton(if (installed) "Add again" else "Add", modifier = Modifier.weight(1f), onClick = onAdd)
    }
}
