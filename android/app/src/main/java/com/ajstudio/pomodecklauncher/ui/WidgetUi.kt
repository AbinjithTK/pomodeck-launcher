package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.widget.Comp
import com.ajstudio.pomodecklauncher.widget.Env
import com.ajstudio.pomodecklauncher.widget.Ref
import com.ajstudio.pomodecklauncher.widget.VType
import com.ajstudio.pomodecklauncher.widget.WRow
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetCalc
import com.ajstudio.pomodecklauncher.widget.WidgetSpec

/** What a widget can ask the page to do. The page runs the action through the engine; the renderer never changes data itself. */
class WidgetCallbacks(
    val onInput: (inputId: String, value: String) -> Unit,
    val onAction: (action: String, rowId: Long?) -> Unit,
    val onSetVar: (varId: String, value: String, action: String?) -> Unit,
    val onTimer: (minutes: Int, label: String) -> Unit,
    val onOpenApp: (label: String) -> Unit,
)

private val PillShape = RoundedCornerShape(50)
private val Field = RoundedCornerShape(Tokens.Radius.M)
private val OnGreen = Color(0xFF02140B)

/**
 * Draws a widget from its spec with the A2UI-format subset: the same `component` and `children` shape as chat cards,
 * but a closed list of 16 components and no model written styling. Unknown pieces are dropped, never guessed.
 * If the content is taller than the box it scrolls inside the box (a plain vertical scroll, so a swipe that cannot scroll passes on).
 */
@Composable
fun WidgetView(spec: WidgetSpec, state: WState, inputs: Map<String, String>, cb: WidgetCallbacks, now: Long, modifier: Modifier = Modifier) {
    val env = remember(spec, state, inputs, now / 60_000) { Env(spec, state, inputs, now, java.time.ZoneId.systemDefault()) }
    val scroll = rememberScrollState()
    Box(modifier.verticalScroll(scroll)) {
        spec.comp(spec.uiRoot)?.let { Node(it, spec, env, null, cb, 1) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Node(c: Comp, spec: WidgetSpec, base: Env, row: WRow?, cb: WidgetCallbacks, depth: Int, modifier: Modifier = Modifier) {
    if (depth > 6) return
    val env = if (row == null) base else base.withRow(row)
    fun t(s: String?) = WidgetCalc.fmt(s.orEmpty(), env)
    fun kids(m: (Comp) -> Modifier = { Modifier }) = c.children.mapNotNull { spec.comp(it) }.map { it to m(it) }
    when (c.component) {
        "Column", "Card" -> Column(
            modifier.then(if (c.component == "Card") Modifier.clip(Field).background(Surface2).padding(Tokens.Space.S2) else Modifier),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2),
        ) { for ((k, m) in kids()) Node(k, spec, base, row, cb, depth + 1, m) }
        "Row" -> Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2), verticalAlignment = Alignment.CenterVertically) {
            for ((k, _) in kids()) Node(k, spec, base, row, cb, depth + 1, Modifier.weight(1f))
        }
        "Text" -> Text(t(c.text), color = TextMain, fontSize = Tokens.Type.BODY.sp.sp, modifier = modifier)
        "Stat" -> Column(modifier) {
            c.label?.let { Text(it, color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp) }
            Text(t(c.text), color = TextMain, fontSize = Tokens.Type.TITLE.sp.sp, fontWeight = FontWeight.Medium)
        }
        "Progress" -> {
            val v = WidgetCalc.num(c.value?.let { WidgetCalc.read(it, env) })
            val m = WidgetCalc.num(c.max?.let { WidgetCalc.read(it, env) })
            val target = if (m <= 0.0) 0f else (v / m).toFloat().coerceIn(0f, 1f)
            val f by animateFloatAsState(target, tween(if (reducedMotion()) 0 else Tokens.Motion.CARD_IN), label = "bar")
            val tone = when (c.tone) { "good" -> Green; "warn" -> TextMain; else -> TextMuted }
            Box(modifier.fillMaxWidth().height(6.dp).clip(PillShape).background(Separator)) {
                Box(Modifier.fillMaxWidth(f).height(6.dp).clip(PillShape).background(tone))
            }
        }
        "Button" -> Pill(c.label.orEmpty(), modifier, filled = true) { cb.onAction(c.action.orEmpty(), row?.id) }
        "TextInput", "NumberInput" -> {
            val number = c.component == "NumberInput"
            val id = c.bind.orEmpty()
            val cur = base.inputs[id].orEmpty()
            BasicTextField(
                value = cur, onValueChange = { cb.onInput(id, it.take(if (number) 12 else 60)) }, singleLine = true,
                textStyle = TextStyle(color = TextMain, fontSize = Tokens.Type.BODY.sp.sp),
                cursorBrush = SolidColor(Green),
                keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text, imeAction = ImeAction.Done),
                modifier = modifier.semantics { contentDescription = c.label.orEmpty() },
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth().heightIn(min = Tokens.MinTouch).clip(Field).background(Surface2).padding(horizontal = Tokens.Space.S3), Alignment.CenterStart) {
                        if (cur.isEmpty()) Text(c.label.orEmpty(), color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp, maxLines = 1)
                        inner()
                    }
                },
            )
        }
        "Toggle" -> Row(modifier.fillMaxWidth().heightIn(min = Tokens.MinTouch), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            val id = c.bind.orEmpty()
            val on = (base.state.vars[id] ?: "false") == "true"
            Text(c.label.orEmpty(), color = TextMain, fontSize = Tokens.Type.BODY.sp.sp)
            Switch(on, { cb.onSetVar(id, it.toString(), c.action) },
                colors = SwitchDefaults.colors(checkedTrackColor = Green, checkedThumbColor = OnGreen, uncheckedTrackColor = Surface2, uncheckedThumbColor = TextMuted, uncheckedBorderColor = Separator))
        }
        "Choice" -> Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            val id = c.bind.orEmpty()
            val cur = base.state.vars[id].orEmpty()
            for (o in c.options) Pill(o, Modifier.weight(1f), filled = o == cur) { cb.onSetVar(id, o, null) }
        }
        "Timer" -> Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2), verticalAlignment = Alignment.CenterVertically) {
            for (o in c.options) Pill("$o min", Modifier.weight(1f), filled = true) { cb.onTimer(o.toIntOrNull() ?: 1, c.label.orEmpty()) }
        }
        "Divider" -> Box(modifier.fillMaxWidth().height(1.dp).background(Separator))
        "Spacer" -> Box(modifier.height(Tokens.Space.S2))
        "AppChip" -> Pill(c.app.orEmpty(), modifier, filled = false) { cb.onOpenApp(c.app.orEmpty()) }
        "List" -> ListNode(c, spec, base, cb, depth, modifier)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListNode(c: Comp, spec: WidgetSpec, base: Env, cb: WidgetCallbacks, depth: Int, modifier: Modifier) {
    val tpl = c.children.firstOrNull()?.let { spec.comp(it) } ?: return
    val rows = base.state.rows(c.table.orEmpty()).let { if (c.order == "oldest") it.sortedBy { r -> r.at } else it.sortedByDescending { r -> r.at } }.take(c.limit ?: 5)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S1)) {
        if (rows.isEmpty()) Text("Nothing here yet.", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
        for (r in rows) {
            val press = if (c.longAction != null) Modifier.combinedClickable(onClick = {}, onLongClick = { cb.onAction(c.longAction, r.id) }) else Modifier
            Box(Modifier.fillMaxWidth().heightIn(min = 32.dp).then(press), Alignment.CenterStart) { Node(tpl, spec, base, r, cb, depth + 1) }
        }
    }
}

@Composable
private fun Pill(label: String, modifier: Modifier, filled: Boolean, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = Tokens.MinTouch).clip(PillShape)
            .then(if (filled) Modifier.background(Green) else Modifier.background(Surface2).border(1.dp, Separator, PillShape))
            .clickable(onClick = onClick).padding(horizontal = Tokens.Space.S3),
        Alignment.Center,
    ) { Text(label, color = if (filled) OnGreen else TextMain, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
}
