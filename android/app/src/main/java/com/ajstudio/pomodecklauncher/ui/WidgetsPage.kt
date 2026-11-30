package com.ajstudio.pomodecklauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.TemplateMatch
import com.ajstudio.pomodecklauncher.widget.WidgetGrid
import kotlinx.coroutines.delay

/**
 * The Widgets page: the widgets a person made, laid out on a 4 column grid of whole cells, with draw mode,
 * the ask sheet, preview, frame picker and remove with Undo. It does not touch the app pages or their grid.
 * [onExit] runs when Back is pressed with nothing left to close.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WidgetsPage(vm: WidgetsViewModel, onExit: () -> Unit) {
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(vm.notice) { if (vm.notice != null) { delay(2800); vm.say(null) } }
    LaunchedEffect(vm.undo) { if (vm.undo != null) { delay(8000); vm.undo = null } }
    var selected by remember { mutableStateOf<String?>(null) }
    val mode = vm.mode
    BackHandler { when { mode != WMode.Idle -> vm.cancel(); selected != null -> selected = null; else -> onExit() } }

    BoxWithConstraints(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        val pitch = WidgetGrid.pitchDp(maxWidth.value).dp
        val areaH = maxHeight - 56.dp - if (mode is WMode.Draw) 72.dp else 8.dp
        val rows = WidgetGrid.rowsThatFit(areaH.value, pitch.value)
        val pager = rememberPagerState { vm.pages }

        Column(Modifier.fillMaxSize()) {
            // Top bar
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Tokens.Space.S4), verticalAlignment = Alignment.CenterVertically) {
                if (mode is WMode.Draw) TextAction("Cancel", onClick = vm::cancel)
                else Text("Widgets", color = TextMain, fontSize = Tokens.Type.CARD_TITLE.sp.sp, fontWeight = FontWeight.Medium)
                Box(Modifier.weight(1f))
                if (mode == WMode.Idle && vm.items.size < WidgetsViewModel.MAX_WIDGETS) Box(
                    Modifier.size(Tokens.MinTouch).clip(RoundedCornerShape(50)).clickable { vm.startDraw(pager.currentPage) }
                        .semantics { contentDescription = "Make a widget" },
                    Alignment.Center,
                ) { Text("+", color = Green, fontSize = 26.sp) }
            }

            Box(Modifier.fillMaxWidth().weight(1f)) {
                HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = mode == WMode.Idle) { page ->
                    PageGrid(vm, page, pitch, rows, mode, selected, { selected = it })
                }
                if (vm.loaded && vm.items.isEmpty() && mode == WMode.Idle) EmptyCard(
                    onMake = { vm.startDraw(0) },
                    onTemplates = {
                        val spot = vm.firstFree(2, 3, rows)
                        if (spot == null) vm.say("No room for that size here. Try a smaller one or another page.") else vm.drawn(spot.first, spot.second)
                    },
                    modifier = Modifier.align(Alignment.Center),
                )
                if (vm.pages > 1) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = Tokens.Space.S2), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(vm.pages) { Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(if (it == pager.currentPage) Green else Separator)) }
                }
            }

            if (mode is WMode.Draw) PresetRow { p ->
                val taken = vm.items.filter { it.rec.page == mode.page }.map { it.rec.cells }
                val spot = WidgetGrid.firstFree(p.w, p.h, taken, rows)
                if (spot == null) vm.say("No room for that size here. Try a smaller one or another page.") else vm.drawn(mode.page, spot)
            }
        }

        // Sheets, then the toast on top of everything
        when (mode) {
            is WMode.Ask -> AskSheet(
                mode.text, mode.cells, vm::askText, vm::build, { vm.chooseTemplate(it) },
                { TemplateMatch.match(mode.text)?.let { m -> vm.chooseTemplate(m.id, m.params) } }, vm::cancel,
            )
            is WMode.Preview -> PreviewSheet(mode.pending, pitch, vm::setPendingFrame, vm::place, vm::cancel)
            is WMode.Frame -> vm.items.firstOrNull { it.rec.id == mode.id }?.let { item ->
                FrameSheet(FrameStyle.of(item.rec.frame), { vm.setFrame(item.rec.id, it) }, vm::cancel)
            }
            is WMode.Remove -> vm.items.firstOrNull { it.rec.id == mode.id }?.let { item ->
                RemoveSheet(item.rec.name, { selected = null; vm.remove(item.rec.id) }, vm::cancel)
            }
            else -> {}
        }
        val undo = vm.undo
        val note = vm.notice
        if (note != null) WidgetToast(note, modifier = Modifier.align(Alignment.BottomCenter))
        else if (undo != null) WidgetToast("Removed ${undo.second}.", "Undo", vm::undoRemove, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun PageGrid(vm: WidgetsViewModel, page: Int, pitch: androidx.compose.ui.unit.Dp, rows: Int, mode: WMode, selected: String?, onSelect: (String?) -> Unit) {
    val density = LocalDensity.current
    val pitchPx = with(density) { pitch.toPx() }
    val sidePx = with(density) { WidgetGrid.SIDE_DP.dp.toPx() }
    val taken = vm.items.filter { it.rec.page == page }.map { it.rec.cells }
    var start by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var end by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val drawing = mode is WMode.Draw && mode.page == page
    val live = start?.let { s -> end?.let { e -> WidgetGrid.rectFromCells(s.first, s.second, e.first, e.second, rows) } }

    Box(
        Modifier.fillMaxSize()
            .pointerInput(drawing, rows, taken) {
                if (drawing) detectDragGestures(
                    onDragStart = { o -> val c = WidgetGrid.cellAt(o.x - sidePx, o.y, pitchPx, rows); start = c; end = c },
                    onDrag = { change, _ -> end = WidgetGrid.cellAt(change.position.x - sidePx, change.position.y, pitchPx, rows) },
                    onDragEnd = {
                        // Read the state now: `live` was captured when this gesture block was made.
                        val s = start; val e = end
                        val r = if (s != null && e != null) WidgetGrid.rectFromCells(s.first, s.second, e.first, e.second, rows) else null
                        start = null; end = null
                        if (r != null) { if (WidgetGrid.overlapsAny(r, taken)) { vm.say("That spot is taken."); vm.cancel() } else vm.drawn(page, r) }
                    },
                    onDragCancel = { start = null; end = null },
                ) else detectTapGestures(
                    onTap = { onSelect(null) },
                    onLongPress = { o ->
                        if (vm.items.size >= WidgetsViewModel.MAX_WIDGETS) vm.say("That is the most for now. Remove one to make room.")
                        else {
                            val c = WidgetGrid.cellAt(o.x - sidePx, o.y, pitchPx, rows)
                            if (taken.any { WidgetGrid.overlaps(Cells(c.first, c.second, 1, 1), it) }) onSelect(null) else vm.startDraw(page)
                        }
                    },
                )
            },
    ) {
        if (drawing) {
            Canvas(Modifier.fillMaxSize()) {
                val guide = androidx.compose.ui.graphics.Color(0xFF1C212A)
                for (c in 0..WidgetGrid.COLS) drawLine(guide, Offset(sidePx + c * pitchPx, 0f), Offset(sidePx + c * pitchPx, rows * pitchPx), 1.dp.toPx())
                for (r in 0..rows) drawLine(guide, Offset(sidePx, r * pitchPx), Offset(sidePx + WidgetGrid.COLS * pitchPx, r * pitchPx), 1.dp.toPx())
                live?.let {
                    val bad = WidgetGrid.overlapsAny(it, taken)
                    val tl = Offset(sidePx + it.x * pitchPx + 4.dp.toPx(), it.y * pitchPx + 4.dp.toPx())
                    val sz = Size(it.w * pitchPx - 8.dp.toPx(), it.h * pitchPx - 8.dp.toPx())
                    val col = if (bad) TextMuted else Green
                    drawRoundRect(if (bad) Surface2 else col.copy(alpha = 0.12f), tl, sz, androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
                    drawRoundRect(col, tl, sz, androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                        style = Stroke(2.dp.toPx(), pathEffect = if (bad) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null))
                }
            }
            val shown = live
            if (shown != null) Text(
                if (WidgetGrid.overlapsAny(shown, taken)) "That spot is taken" else "$shown", color = TextMain, fontSize = Tokens.Type.CAPTION.sp.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.offset(x = with(density) { (sidePx + shown.x * pitchPx + 12.dp.toPx()).toDp() }, y = with(density) { (shown.y * pitchPx + 10.dp.toPx()).toDp() })
                    .clip(RoundedCornerShape(50)).background(Surface2).padding(horizontal = 8.dp, vertical = 3.dp),
            )
            else Text("Drag to draw a box. Pick a size below if you like.", color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = Tokens.Space.S5))
        }

        for (item in vm.items.filter { it.rec.page == page }) {
            val c = item.rec.cells
            val id = item.rec.id
            val cb = remember(id) {
                WidgetCallbacks({ i, v -> vm.input(id, i, v) }, { a, r -> vm.act(id, a, r) }, { v, x, a -> vm.setVar(id, v, x, a) }, vm::timer, vm::openApp)
            }
            val isSel = selected == id
            Box(
                Modifier.offset(x = (WidgetGrid.SIDE_DP + WidgetGrid.GAP_DP).dp + pitch * c.x, y = WidgetGrid.GAP_DP.dp + pitch * c.y)
                    .size(pitch * c.w - 8.dp, pitch * c.h - 8.dp)
                    .pointerInput(id) { detectTapGestures(onLongPress = { onSelect(id) }) }
                    .then(if (isSel) Modifier.border(1.dp, TextMuted, RoundedCornerShape(Tokens.Radius.L)) else Modifier),
            ) {
                WidgetFrame(FrameStyle.of(item.rec.frame), Modifier.fillMaxSize()) {
                    if (item.spec == null) Text(item.problem.orEmpty(), color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
                    else WidgetView(item.spec, item.state, vm.inputs[id].orEmpty(), cb, remember(item.state) { System.currentTimeMillis() }, Modifier.fillMaxSize())
                }
                if (isSel) Row(Modifier.align(Alignment.TopEnd).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChipButton("Frame") { vm.pickFrame(id) }
                    ChipButton("Remove") { vm.askRemove(id) }
                }
            }
        }
    }
}

@Composable
private fun ChipButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = Tokens.MinTouch).clip(RoundedCornerShape(50)).background(Surface2).border(1.dp, Separator, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = Tokens.Space.S3),
        Alignment.Center,
    ) { Text(label, color = TextMain, fontSize = Tokens.Type.CAPTION.sp.sp, fontWeight = FontWeight.Medium) }
}

/** S2 preset sizes above the bottom edge. */
@Composable
private fun PresetRow(onPick: (WidgetGrid.Preset) -> Unit) {
    Row(Modifier.fillMaxWidth().height(72.dp).horizontalScroll(rememberScrollState()).padding(horizontal = Tokens.Space.S4), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
        for (p in WidgetGrid.PRESETS) Box(
            Modifier.heightIn(min = Tokens.MinTouch).clip(RoundedCornerShape(50)).background(Surface2).border(1.dp, Separator, RoundedCornerShape(50))
                .clickable { onPick(p) }.padding(horizontal = Tokens.Space.S4),
            Alignment.Center,
        ) { Text("${p.label} ${p.w}x${p.h}", color = TextMain, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium) }
    }
}

/** S1: an empty Widgets page. */
@Composable
private fun EmptyCard(onMake: () -> Unit, onTemplates: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(Tokens.Space.S4).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface1).padding(Tokens.Space.S5),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).border(2.dp, TextMuted, RoundedCornerShape(10.dp)), Alignment.Center) { Text("+", color = TextMuted, fontSize = 22.sp) }
        Text("Make something that fits your day", color = TextMain, fontSize = Tokens.Type.CARD_TITLE.sp.sp, fontWeight = FontWeight.Medium)
        Text("Draw a box, then say what you want in your own words.", color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp)
        PrimaryButton("Make a widget", onClick = onMake)
        TextAction("Templates", onClick = onTemplates)
    }
}
