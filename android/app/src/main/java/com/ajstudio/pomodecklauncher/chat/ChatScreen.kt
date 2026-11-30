package com.ajstudio.pomodecklauncher.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ajstudio.pomodecklauncher.ui.Bg
import com.ajstudio.pomodecklauncher.ui.Green
import com.ajstudio.pomodecklauncher.ui.PomoText
import com.ajstudio.pomodecklauncher.ui.Surface1
import com.ajstudio.pomodecklauncher.ui.Surface2
import com.ajstudio.pomodecklauncher.ui.TextMain
import com.ajstudio.pomodecklauncher.ui.TextMuted

private val Body = PomoText.Body.copy(color = TextMain)
private val Small = PomoText.Small.copy(color = TextMuted)

@Composable
fun ChatScreen(vm: ChatViewModel, onClose: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.open() }
    BackHandler { if (ui.threadId != null) vm.backToList() else onClose() }
    Box(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        androidx.compose.runtime.CompositionLocalProvider(com.ajstudio.pomodecklauncher.ui.LocalWidgetHost provides vm) {
            if (ui.threadId == null) ThreadList(ui, vm, onClose) else Thread(ui, vm)
        }
    }
}

@Composable
private fun TextButton(label: String, tag: String, primary: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp)).background(if (primary) Green else Surface2).clickable(onClick = onClick)
            .testTag(tag).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = Body.copy(color = if (primary) Bg else TextMain, fontWeight = FontWeight.SemiBold)) }
}

@Composable
private fun ThreadList(ui: ChatUi, vm: ChatViewModel, onClose: () -> Unit) {
    var confirmAll by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Chats with Pomo", style = PomoText.Title.copy(color = TextMain), modifier = Modifier.weight(1f))
            TextButton("Close", "chat_close", onClick = onClose)
        }
        Spacer(Modifier.height(12.dp))
        TextButton("New chat", "chat_new", primary = true) { vm.newThread() }
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ui.threads, key = { it.id }) { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface1).clickable { vm.openThread(t.id) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(t.title, style = Body, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("Delete", style = Small.copy(color = TextMuted), modifier = Modifier.clickable { vm.deleteThread(t.id) }
                        .semantics { contentDescription = "Delete chat ${t.title}" }.padding(8.dp))
                }
            }
        }
        if (ui.threads.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            TextButton(if (confirmAll) "Tap again to delete all chats" else "Delete all chats", "chat_delete_all") {
                if (confirmAll) { confirmAll = false; vm.deleteAllThreads() } else confirmAll = true
            }
        }
    }
}

@Composable
private fun Thread(ui: ChatUi, vm: ChatViewModel) {
    var input by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(ui.messages.size) { if (ui.messages.isNotEmpty()) list.animateScrollToItem(ui.messages.lastIndex) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Chats", style = Body.copy(color = Green), modifier = Modifier.clickable { vm.backToList() }.testTag("chat_back").padding(8.dp))
            Spacer(Modifier.weight(1f))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(14.dp)).background(Surface1).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Use cloud for this chat", style = Body)
                Text("Sends your message and your goal text. Nothing else.", style = Small)
            }
            Switch(
                checked = ui.cloudOn, onCheckedChange = { vm.setCloud(it) }, modifier = Modifier.testTag("chat_cloud"),
                colors = SwitchDefaults.colors(checkedTrackColor = Green, checkedThumbColor = Bg, uncheckedTrackColor = Surface2, uncheckedThumbColor = TextMuted),
            )
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ui.messages, key = { it.id }) { m -> Bubble(m) { a -> vm.onCardAction(m.id, a) } }
            if (ui.busy) item { Text("Pomo is thinking...", style = Small) }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(Surface1).padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (input.isEmpty()) Text("Ask Pomo or give it a task", style = Small)
                BasicTextField(
                    value = input, onValueChange = { input = it }, textStyle = Body, cursorBrush = SolidColor(Green),
                    modifier = Modifier.fillMaxWidth().testTag("chat_input"),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { vm.send(input); input = "" }),
                )
            }
            Spacer(Modifier.padding(4.dp))
            TextButton("Send", "chat_send", primary = true) { vm.send(input); input = "" }
        }
    }
}

@Composable
private fun Bubble(m: UiMessage, onAction: (CardAction) -> Unit) {
    val mine = m.role == "user"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        val hasCard = m.surface?.isEmpty == false
        // A card carries its own words; the plain line is shown when there is no card.
        if (mine || !hasCard) {
            Box(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp)).background(if (mine) Surface2 else Surface1).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(m.text, style = Body)
            }
        }
        if (hasCard) Box(Modifier.widthIn(max = 320.dp)) { CardView(m.surface!!, onAction) }
        val chip = m.surface?.chip
        if (!mine && !chip.isNullOrBlank()) Text(chip, style = Small, modifier = Modifier.padding(start = 6.dp, top = 3.dp).testTag("chip"))
    }
}

/** Draws a card. Anything unknown was dropped by the parser, so it simply is not here. */
@Composable
fun CardView(s: Surface, onAction: (CardAction) -> Unit) {
    val root = s.root ?: return
    Node(s, root, 0, onAction)
}

@Composable
private fun Node(s: Surface, id: String, depth: Int, onAction: (CardAction) -> Unit) {
    if (depth > Surface.MAX_DEPTH) return
    val n = s.nodes[id] ?: return
    val p = n.props
    when (n.component) {
        CardJson.TEXT -> Text(p.optString("text"), style = if (p.optBoolean("muted")) Small else Body)
        CardJson.CARD -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            n.children.forEach { Node(s, it, depth + 1, onAction) }
        }
        CardJson.COLUMN, CardJson.LIST -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            n.children.forEach { Node(s, it, depth + 1, onAction) }
        }
        CardJson.ROW -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            n.children.forEach { Node(s, it, depth + 1, onAction) }
        }
        CardJson.BUTTON -> CardJson.action(p.optJSONObject("action"))?.let { a ->
            TextButton(p.optString("label"), "card_btn_" + a.name, primary = p.optBoolean("primary")) { onAction(a) }
        }
        CardJson.APP_CHIP -> CardJson.action(p.optJSONObject("action"))?.let { a ->
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Surface2).clickable { onAction(a) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(p.optString("label"), style = Body)
            }
        }
        CardJson.TOGGLE -> CardJson.action(p.optJSONObject("action"))?.let { a ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(p.optString("label"), style = Body, modifier = Modifier.weight(1f))
                Switch(
                    checked = p.optBoolean("on"), onCheckedChange = { onAction(a) }, modifier = Modifier.testTag("card_toggle"),
                    colors = SwitchDefaults.colors(checkedTrackColor = Green, checkedThumbColor = Bg, uncheckedTrackColor = Surface2, uncheckedThumbColor = TextMuted),
                )
            }
        }
        CardJson.WIDGET -> {
            val host = com.ajstudio.pomodecklauncher.ui.LocalWidgetHost.current
            if (host == null) Text("Open the full chat to see your widget.", style = Small)
            else com.ajstudio.pomodecklauncher.ui.ChatWidgetCard(p.optString("wid"), host)
        }
        CardJson.CONFIRM -> {
            val yes = CardJson.action(p.optJSONObject("confirm")); val no = CardJson.action(p.optJSONObject("cancel"))
            if (yes != null && no != null) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(p.optString("title"), style = Body.copy(fontWeight = FontWeight.SemiBold))
                p.optString("detail").takeIf { it.isNotEmpty() }?.let { Text(it, style = Small) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(p.optJSONObject("confirm")?.optString("label").orEmpty().ifEmpty { "Do it" }, "confirm_yes", primary = true) { onAction(yes) }
                    TextButton(p.optJSONObject("cancel")?.optString("label").orEmpty().ifEmpty { "Cancel" }, "confirm_no") { onAction(no) }
                }
            }
        }
    }
}
