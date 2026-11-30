package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.TemplateId
import com.ajstudio.pomodecklauncher.widget.TemplateMatch
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetEngine

private val OnGreen = Color(0xFF02140B)
private val SheetShape = RoundedCornerShape(topStart = Tokens.Radius.XL, topEnd = Tokens.Radius.XL)
private val PillShape = RoundedCornerShape(50)

/** A bottom sheet on a 52% scrim. A tap outside closes it. */
@Composable
fun WidgetSheet(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val none = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.52f)).clickable(none, null) { onClose() }) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(SheetShape).background(Surface1)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding().imePadding().padding(Tokens.Space.S4),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.S3),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(32.dp, 4.dp).clip(PillShape).background(TextMuted.copy(alpha = 0.4f)))
            content()
        }
    }
}

@Composable
fun SheetTitle(text: String) = Text(text, color = TextMain, fontSize = Tokens.Type.TITLE.sp.sp, fontWeight = FontWeight.Medium)

@Composable
fun SheetBody(text: String) = Text(text, color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp)

@Composable
fun PrimaryButton(label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = Tokens.MinTouch).clip(PillShape).background(if (enabled) Green else Surface2)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = Tokens.Space.S5),
        Alignment.Center,
    ) { Text(label, color = if (enabled) OnGreen else TextMuted, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium) }
}

@Composable
fun TextAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = Tokens.MinTouch).clip(PillShape).clickable(onClick = onClick).padding(horizontal = Tokens.Space.S4), Alignment.Center) {
        Text(label, color = TextMuted, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium)
    }
}

/** S3: what should it do. Plain words pick a template; the chips start one directly. */
@Composable
fun AskSheet(text: String, cells: Cells, onText: (String) -> Unit, onBuild: () -> Unit, onTemplate: (TemplateId) -> Unit, onUse: () -> Unit, onClose: () -> Unit) {
    val match = remember(text) { TemplateMatch.match(text) }
    WidgetSheet(onClose) {
        SheetTitle("What should it do?")
        BasicTextField(
            value = text, onValueChange = onText, textStyle = TextStyle(color = TextMain, fontSize = Tokens.Type.BODY.sp.sp), cursorBrush = SolidColor(Green),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), maxLines = 3,
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).padding(Tokens.Space.S3), Alignment.CenterStart) {
                    if (text.isEmpty()) Text("A calorie tracker, a water counter, a to do list...", color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp)
                    inner()
                }
            },
        )
        if (match != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Looks like a ${match.id.title}. Start from it?", color = TextMain, fontSize = Tokens.Type.BODY.sp.sp, modifier = Modifier.weight(1f))
            PrimaryButton("Use it", onClick = onUse)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap)) {
            for (t in TemplateId.entries) Box(
                Modifier.heightIn(min = Tokens.MinTouch).clip(PillShape).background(Surface2).border(1.dp, Separator, PillShape)
                    .clickable { onTemplate(t) }.padding(horizontal = Tokens.Space.S4),
                Alignment.Center,
            ) { Text(t.title, color = TextMain, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$cells", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
            PrimaryButton("Build", enabled = text.trim().length >= 4, onClick = onBuild)
        }
    }
}

/** S6: the real renderer, empty, in the box that was drawn, with the frame row. */
@Composable
fun PreviewSheet(p: Pending, pitch: Dp, onFrame: (FrameStyle) -> Unit, onPlace: () -> Unit, onClose: () -> Unit) {
    val noop = remember { WidgetCallbacks({ _, _ -> }, { _, _ -> }, { _, _, _ -> }, { _, _ -> }, {}) }
    WidgetSheet(onClose) {
        SheetTitle("Here is your widget")
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.M)).background(Bg).padding(Tokens.Space.S3), Alignment.Center) {
            WidgetFrame(p.frame, Modifier.size(pitch * p.cells.w - 8.dp, pitch * p.cells.h - 8.dp)) {
                WidgetView(p.spec, WidgetEngine.initial(p.spec), emptyMap(), noop, System.currentTimeMillis(), Modifier.fillMaxSize())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            for (f in FrameStyle.entries) FramePick(f, f == p.frame) { onFrame(f) }
        }
        p.spec.notes?.let { SheetBody(it) }
        SheetBody("Your entries start empty.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Place it", modifier = Modifier.weight(1f), onClick = onPlace)
            TextAction("Not now", onClick = onClose)
        }
    }
}

@Composable
private fun FramePick(f: FrameStyle, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(Tokens.Radius.M)).clickable(onClick = onClick).padding(Tokens.Space.S1),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tokens.Space.S1),
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(Tokens.Radius.L)).then(if (selected) Modifier.border(2.dp, Green, RoundedCornerShape(Tokens.Radius.L)) else Modifier).padding(3.dp)) {
            FrameSwatch(f, Modifier.fillMaxSize())
        }
        Text(f.label, color = if (selected) TextMain else TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
    }
}

/** S10: pick a frame for a placed widget. */
@Composable
fun FrameSheet(current: FrameStyle, onPick: (FrameStyle) -> Unit, onClose: () -> Unit) {
    WidgetSheet(onClose) {
        SheetTitle("Pick a frame")
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            for (f in FrameStyle.entries) FramePick(f, f == current) { onPick(f) }
        }
        TextAction("Done", Modifier.align(Alignment.End), onClose)
    }
}

/** A Confirm card for Remove: names the widget and says its entries go too. */
@Composable
fun RemoveSheet(name: String, onRemove: () -> Unit, onClose: () -> Unit) {
    WidgetSheet(onClose) {
        SheetTitle("Remove $name?")
        SheetBody("Its entries go with it. You can undo for 24 hours.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Remove", modifier = Modifier.weight(1f), onClick = onRemove)
            TextAction("Keep it", onClick = onClose)
        }
    }
}

/** One quiet line at the bottom: a notice, or an Undo after Remove. */
@Composable
fun WidgetToast(text: String, action: String? = null, onAction: () -> Unit = {}, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(Tokens.Space.S4).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).border(1.dp, Separator, RoundedCornerShape(Tokens.Radius.L))
            .padding(start = Tokens.Space.S4, end = if (action == null) Tokens.Space.S4 else Tokens.Space.S2).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2),
    ) {
        Text(text, color = TextMain, fontSize = Tokens.Type.BODY.sp.sp, modifier = Modifier.weight(1f, fill = false))
        if (action != null) TextAction(action, onClick = onAction)
    }
}
