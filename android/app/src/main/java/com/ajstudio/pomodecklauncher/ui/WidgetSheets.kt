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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.foundation.verticalScroll
import com.ajstudio.pomodecklauncher.data.BuildState
import com.ajstudio.pomodecklauncher.widget.BuildCopy
import com.ajstudio.pomodecklauncher.widget.BuildFail
import com.ajstudio.pomodecklauncher.widget.WidgetRec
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
fun AskSheet(text: String, cells: Cells, busy: Boolean, onText: (String) -> Unit, onBuild: () -> Unit, onTemplate: (TemplateId) -> Unit, onStore: () -> Unit, onUse: () -> Unit, onClose: () -> Unit) {
    val match = remember(text) { TemplateMatch.match(text) }
    WidgetSheet(onClose) {
        SheetTitle("What should it do?")
        BasicTextField(
            value = text, onValueChange = onText, textStyle = TextStyle(color = TextMain, fontSize = Tokens.Type.BODY.sp.sp), cursorBrush = SolidColor(Green),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), maxLines = 3,
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).padding(Tokens.Space.S3), Alignment.CenterStart) {
                    if (text.isEmpty()) Text("Describe it: a calorie tracker, a water counter...", color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp)
                    inner()
                }
            },
        )
        if (match != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Looks like a ${match.id.title}. Start from it?", color = TextMain, fontSize = Tokens.Type.BODY.sp.sp, modifier = Modifier.weight(1f))
            PrimaryButton("Use it", enabled = cells.w >= match.id.w && cells.h >= match.id.h, onClick = onUse)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap)) {
            for (t in TemplateId.entries) {
                val fits = cells.w >= t.w && cells.h >= t.h
                Box(
                    Modifier.heightIn(min = Tokens.MinTouch).clip(PillShape).background(Surface2).border(1.dp, Separator, PillShape)
                        .clickable(enabled = fits) { onTemplate(t) }.padding(horizontal = Tokens.Space.S4),
                    Alignment.Center,
                ) { Text(t.title, color = if (fits) TextMain else TextMuted.copy(alpha = 0.5f), fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium) }
            }
        }
        TextAction("Store of ready-made connections", onClick = onStore)
        if (TemplateId.entries.any { cells.w < it.w || cells.h < it.h }) Text(
            "Greyed ones need a bigger box. Go back and draw a larger one.", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp,
        )
        if (match == null && text.isNotBlank()) Text(
            if (busy) "Checking on your phone first." else "No template fits that. I can build it from your words. I will ask before anything is sent.",
            color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp,
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$cells", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
            PrimaryButton(if (match == null) "Build it" else "Use my words", enabled = text.isNotBlank() && !busy, onClick = onBuild)
        }
    }
}

/** S6: the real renderer, empty, in the box that was drawn, with the frame row. */
@Composable
fun PreviewSheet(p: Pending, pitch: Dp, onFrame: (FrameStyle) -> Unit, onPlace: () -> Unit, onClose: () -> Unit) {
    val noop = remember { WidgetCallbacks({ _, _ -> }, { _, _ -> }, { _, _, _ -> }, { _, _ -> }, {}) }
    WidgetSheet(onClose) {
        SheetTitle("Here is your widget")
        Text(
            when (p.source) { "cloud" -> "cloud"; "on_device" -> "on phone"; else -> "template" }, color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp,
            modifier = Modifier.clip(PillShape).background(Surface2).padding(horizontal = 10.dp, vertical = 3.dp),
        )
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
internal fun FramePick(f: FrameStyle, selected: Boolean, onClick: () -> Unit) {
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

/** Name, frame and Remove for a placed widget. A frame change shows at once; the name is kept on Done. */
@Composable
fun EditWidgetSheet(name: String, current: FrameStyle, onName: (String) -> Unit, onFrame: (FrameStyle) -> Unit, onRemove: () -> Unit, onClose: () -> Unit) {
    var text by remember { mutableStateOf(name) }
    WidgetSheet({ onName(text); onClose() }) {
        SheetTitle("Your widget")
        BasicTextField(
            value = text, onValueChange = { text = it.take(30) }, singleLine = true,
            textStyle = TextStyle(color = TextMain, fontSize = Tokens.Type.BODY.sp.sp), cursorBrush = SolidColor(Green),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onName(text); onClose() }),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).padding(Tokens.Space.S3), Alignment.CenterStart) { inner() }
            },
        )
        Text("Frame", color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            for (f in FrameStyle.entries) FramePick(f, f == current) { onFrame(f) }
        }
        SheetBody("Hold the widget and drag to move it. Drag its corner to resize.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Done", modifier = Modifier.weight(1f)) { onName(text); onClose() }
            TextAction("Remove", onClick = onRemove)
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

/** Placeholder inside the drawn frame while a cloud build works, and after it. A tap opens the sheet with the buttons. */
@Composable
fun BuildCard(rec: WidgetRec, rows: Int, onTap: () -> Unit, onCancel: () -> Unit) {
    val failed = rec.state == BuildState.FAILED || rec.state == BuildState.INVALID
    val line = when {
        rec.state == BuildState.READY -> "Ready. Tap to see it"
        failed -> "Tap to see what happened"
        else -> "Pomo is making it"
    }
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).border(1.dp, Separator, RoundedCornerShape(Tokens.Radius.L))
            .clickable(onClick = onTap).padding(Tokens.Space.S3),
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(line, color = TextMain, fontSize = Tokens.Type.BODY.sp.sp, maxLines = 2)
            if (rec.state == BuildState.BUILDING) {
                Box(Modifier.fillMaxWidth(0.7f).height(4.dp).clip(PillShape).background(Separator)) {
                    Box(Modifier.fillMaxWidth(BuildProgress.of(rec.step)).height(4.dp).background(Green))
                }
                if (rows > 1) Text(rec.step, color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
            }
        }
        if (rec.state == BuildState.BUILDING && rows > 1) TextAction("Cancel", Modifier.align(Alignment.BottomEnd), onCancel)
    }
}

/** How far along the bar is for a step line. A guess shown as a bar, not a promise. */
object BuildProgress {
    fun of(step: String): Float = when (step) {
        BuildCopy.WAITING -> 0.05f
        BuildCopy.READING -> 0.12f
        BuildCopy.SKETCHING -> 0.4f
        BuildCopy.CHECKING -> 0.7f
        BuildCopy.FIXING -> 0.8f
        BuildCopy.READY -> 1f
        else -> 0.1f
    }
}

/** S4: shows the exact text that will be sent. Nothing leaves the phone until Send. */
@Composable
fun ConsentSheet(sent: String, onSend: () -> Unit, onKeep: () -> Unit, onClose: () -> Unit) {
    WidgetSheet(onClose) {
        SheetTitle("Send this to build your widget?")
        Box(
            Modifier.fillMaxWidth().heightIn(max = 240.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2)
                .verticalScroll(rememberScrollState()).padding(Tokens.Space.S3),
        ) { Text(sent, color = TextMain, fontSize = 12.sp) }
        SheetBody("Your entries and keys stay on this phone.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Send", modifier = Modifier.weight(1f), onClick = onSend)
            TextAction("Keep it here", onClick = onKeep)
        }
    }
}

/** What a build is doing, and the way back for each state. */
@Composable
fun BuildSheet(rec: WidgetRec, onSee: () -> Unit, onCancel: () -> Unit, onRetry: () -> Unit, onEdit: () -> Unit, onClose: () -> Unit) {
    val why = runCatching { BuildFail.valueOf(rec.err) }.getOrNull()
    WidgetSheet(onClose) {
        when (rec.state) {
            BuildState.READY -> {
                SheetTitle("Your widget is ready")
                SheetBody("See it before it goes in the frame you drew.")
                PrimaryButton("See it", modifier = Modifier.fillMaxWidth(), onClick = onSee)
                TextAction("Remove it", onClick = onCancel)
            }
            BuildState.BUILDING -> {
                SheetTitle("Pomo is making it")
                SheetBody(rec.step.ifBlank { BuildCopy.READING })
                if (rec.step == BuildCopy.WAITING) SheetBody(BuildCopy.line(BuildFail.OFFLINE))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton("Keep going", modifier = Modifier.weight(1f), onClick = onClose)
                    TextAction("Cancel", onClick = onCancel)
                }
            }
            else -> {
                SheetTitle(if (rec.state == BuildState.INVALID) "I could not finish that one" else "That did not work")
                SheetBody(BuildCopy.line(why ?: BuildFail.BUSY))
                val again = why == BuildFail.TIMEOUT || why == BuildFail.BUSY
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
                    if (again) PrimaryButton("Try again", modifier = Modifier.weight(1f), onClick = onRetry)
                    else PrimaryButton("Edit the idea", modifier = Modifier.weight(1f), onClick = onEdit)
                    TextAction("Templates", onClick = onEdit)
                }
                TextAction("Remove it", onClick = onCancel)
            }
        }
    }
}