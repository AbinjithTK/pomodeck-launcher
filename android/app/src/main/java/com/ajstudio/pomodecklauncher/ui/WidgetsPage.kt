package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.TemplateMatch
import com.ajstudio.pomodecklauncher.widget.WidgetGrid
import com.ajstudio.pomodecklauncher.widget.WidgetLayout
import com.ajstudio.pomodecklauncher.widget.WidgetPrompts
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** A live drag on a widget page: the box wanted, and where it would fit if it does not. */
private data class Ghost(val want: Cells, val fits: Boolean, val hint: Cells?)

/** How many rows of widget cells fit in a home pager box [boxHeight] tall. A little is kept for the dots and the edit bar. */
fun widgetRows(boxWidth: Dp, boxHeight: Dp): Int =
    WidgetGrid.rowsThatFit((boxHeight - 72.dp).value, WidgetGrid.pitchDp(boxWidth.value)).coerceAtLeast(1)

/**
 * One widget page of the home pager: the widgets on a 4 column grid of whole cells. Normal mode just shows
 * them and lets them be used. Edit mode adds draw, move (hold and drag), resize (corner), tap for name and frame,
 * and remove. Nothing here touches the app pages or their grid.
 */
@Composable
fun WidgetPage(vm: WidgetsViewModel, page: Int, editing: Boolean, still: Boolean, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageW = maxWidth
        val pitch = WidgetGrid.pitchDp(pageW.value).dp
        val pitchPx = with(density) { pitch.toPx() }
        val sidePx = with(density) { WidgetGrid.SIDE_DP.dp.toPx() }
        val rows = vm.rows
        val mode = vm.mode
        val here = vm.items.filter { it.rec.page == page }
        val taken = vm.cellsOn(page)
        val buildsHere = vm.builds.filter { it.page == page }
        val drawing = editing && mode is WMode.Draw && mode.page == page
        // Widgets that bring in numbers refresh when their page is shown and a refresh is due (the background job covers the rest).
        LaunchedEffect(page, vm.items.size) { while (true) { vm.lazyRefresh(page); delay(60_000) } }
        var start by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        var end by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        var drag by remember { mutableStateOf<Ghost?>(null) }
        val live = start?.let { s -> end?.let { e -> WidgetGrid.rectFromCells(s.first, s.second, e.first, e.second, rows) } }
        val dropping = mode is WMode.Drop && mode.page == page
        var dropT by remember { mutableStateOf<com.ajstudio.pomodecklauncher.overlay.DropTarget?>(null) }
        val dropShown = if (dropping) (dropT ?: vm.dropAt?.let { com.ajstudio.pomodecklauncher.overlay.DropTarget(it, true, null) }) else null
        val shown: Ghost? = dropShown?.let { Ghost(it.cells, it.fits, it.hint) } ?: drag ?: live?.let { Ghost(it, !WidgetGrid.overlapsAny(it, taken), WidgetLayout.nearestFit(it, taken, rows)) }

        Box(
            Modifier.fillMaxSize()
            .pointerInput(dropping, rows, taken) {
                // Drop: touch or drag anywhere on the page. The card is held by its middle; letting go on a free spot places it.
                val card = (vm.mode as? WMode.Drop)?.card
                if (dropping && card != null) detectTapGestures(onTap = { o ->
                    val t = com.ajstudio.pomodecklauncher.overlay.DropPlan.target(o.x, o.y, pitchPx, sidePx, card.w, card.h, taken, rows)
                    if (t.fits) vm.dropPlace(t.cells) else { dropT = t; vm.say(if (t.hint != null) "That spot is taken. It fits at the green outline." else "That spot is taken.") }
                })
            }
            .pointerInput(dropping, rows, taken) {
                val card = (vm.mode as? WMode.Drop)?.card
                if (dropping && card != null) detectDragGestures(
                    onDragStart = { o -> dropT = com.ajstudio.pomodecklauncher.overlay.DropPlan.target(o.x, o.y, pitchPx, sidePx, card.w, card.h, taken, rows) },
                    onDrag = { change, _ -> change.consume(); dropT = com.ajstudio.pomodecklauncher.overlay.DropPlan.target(change.position.x, change.position.y, pitchPx, sidePx, card.w, card.h, taken, rows) },
                    onDragEnd = { val t = dropT; if (t != null && t.fits) vm.dropPlace(t.cells) else if (t != null) vm.say(if (t.hint != null) "That spot is taken. It fits at the green outline." else "That spot is taken.") },
                    onDragCancel = { dropT = null },
                )
            }
            .pointerInput(drawing, rows, taken) {
                if (drawing) detectDragGestures(
                    onDragStart = { o -> val c = WidgetGrid.cellAt(o.x - sidePx, o.y, pitchPx, rows); start = c; end = c },
                    onDrag = { change, _ -> change.consume(); end = WidgetGrid.cellAt(change.position.x - sidePx, change.position.y, pitchPx, rows) },
                    onDragEnd = {
                        val s = start; val e = end
                        start = null; end = null
                        if (s != null && e != null) {
                            val r = WidgetGrid.rectFromCells(s.first, s.second, e.first, e.second, rows)
                            // A spot that is taken stays in draw mode, so the person can try again.
                            if (WidgetGrid.overlapsAny(r, taken)) vm.say("That spot is taken.") else vm.drawn(page, r)
                        }
                    },
                    onDragCancel = { start = null; end = null },
                )
            },
        ) {
            if (editing && here.isEmpty() && buildsHere.isEmpty() && !drawing && mode == WMode.Idle) Text(
                "Widgets live here. Tap Add a widget, then draw a box.", color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 48.dp),
            )

            for (item in here) {
                val c = item.rec.cells
                val id = item.rec.id
                val cb = remember(id) { WidgetCallbacks({ i, v -> vm.input(id, i, v) }, { a, r -> vm.act(id, a, r) }, { v, x, a -> vm.setVar(id, v, x, a) }, vm::timer, vm::openApp) }
                // A new widget settles in once: a little smaller, then a soft spring to full size.
                val settle = remember(id) { Animatable(if (!still && vm.settle == id) 0.86f else 1f) }
                LaunchedEffect(id) {
                    if (settle.value < 1f) { settle.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)); if (vm.settle == id) vm.settle = null }
                }
                val others = taken - c
                val small = c.h == 1
                val touch = if (small) 36.dp else Tokens.MinTouch
                Box(
                    Modifier.offset(x = (WidgetGrid.SIDE_DP + WidgetGrid.GAP_DP).dp + pitch * c.x, y = WidgetGrid.GAP_DP.dp + pitch * c.y)
                        .size(pitch * c.w - 8.dp, pitch * c.h - 8.dp)
                        .graphicsLayer { scaleX = settle.value; scaleY = settle.value },
                ) {
                    WidgetFrame(FrameStyle.of(item.rec.frame), Modifier.fillMaxSize()) {
                        if (item.spec == null) Text(item.problem.orEmpty(), color = TextMuted, fontSize = Tokens.Type.CAPTION.sp.sp)
                        else WidgetView(item.spec, item.state, vm.inputs[id].orEmpty(), cb, remember(item.state) { System.currentTimeMillis() }, Modifier.fillMaxSize())
                    }
                    vm.strips[id]?.let { s -> if (!editing) ErrorStrip(s, Modifier.align(Alignment.BottomCenter)) { vm.stripTap(id) } }
                    if (editing && !drawing) {
                        // A cover over the content: a tap names it or changes its frame, hold and drag moves it.
                        Box(
                            Modifier.fillMaxSize().border(1.dp, TextMuted.copy(alpha = 0.7f), RoundedCornerShape(Tokens.Radius.L))
                                .semantics { contentDescription = "${item.rec.name}, tap to rename or change its frame, hold and drag to move" }
                                .pointerInput(id) { detectTapGestures(onTap = { vm.askEdit(id) }) }
                                .pointerInput(id, c, others, rows, pitchPx) {
                                    var grab = Offset.Zero
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { o -> grab = o },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val d = change.position - grab
                                            val want = WidgetGrid.move(c, c.x + (d.x / pitchPx).roundToInt(), c.y + (d.y / pitchPx).roundToInt(), rows)
                                            val ok = WidgetGrid.fits(want, others, rows)
                                            drag = Ghost(want, ok, if (ok) null else WidgetLayout.nearestFit(want, others, rows))
                                        },
                                        onDragEnd = { drag?.let { if (it.fits) vm.move(id, it.want) else vm.say("That spot is taken.") }; drag = null },
                                        onDragCancel = { drag = null },
                                    )
                                },
                        )
                        CornerButton(Modifier.align(Alignment.TopEnd), touch, "Remove ${item.rec.name}") { vm.remove(id) }
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(touch)
                                .semantics { contentDescription = "Resize ${item.rec.name}, drag" }
                                .pointerInput(id, c, others, rows, pitchPx) {
                                    var dx = 0f; var dy = 0f
                                    detectDragGestures(
                                        onDragStart = { dx = 0f; dy = 0f },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dx += amount.x; dy += amount.y
                                            val want = WidgetLayout.sized(c, c.x + c.w - 1 + (dx / pitchPx).roundToInt(), c.y + c.h - 1 + (dy / pitchPx).roundToInt(), rows)
                                            val ok = WidgetGrid.fits(want, others, rows)
                                            drag = Ghost(want, ok, if (ok) null else WidgetLayout.fitDown(want, others, rows))
                                        },
                                        onDragEnd = { drag?.let { if (it.fits) vm.resize(id, it.want) else vm.say("That spot is taken.") }; drag = null },
                                        onDragCancel = { drag = null },
                                    )
                                },
                            Alignment.Center,
                        ) {
                            Canvas(Modifier.size(28.dp).clip(RoundedCornerShape(50)).background(Surface2).border(1.dp, Separator, RoundedCornerShape(50))) {
                                val s = Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                drawLine(TextMain, Offset(size.width * 0.38f, size.height * 0.72f), Offset(size.width * 0.72f, size.height * 0.38f), s.width, s.cap)
                                drawLine(TextMain, Offset(size.width * 0.55f, size.height * 0.72f), Offset(size.width * 0.72f, size.height * 0.55f), s.width, s.cap)
                            }
                        }
                    }
                }
            }

            // A cloud build keeps its drawn frame: a placeholder while it works, then "ready" until it is placed.
            for (b in buildsHere) {
                val c = b.cells
                Box(
                    Modifier.offset(x = (WidgetGrid.SIDE_DP + WidgetGrid.GAP_DP).dp + pitch * c.x, y = WidgetGrid.GAP_DP.dp + pitch * c.y)
                        .size(pitch * c.w - 8.dp, pitch * c.h - 8.dp),
                ) { BuildCard(b, c.h, onTap = { if (b.state == com.ajstudio.pomodecklauncher.data.BuildState.READY) vm.showReady(b.id) else vm.openBuild(b.id) }, onCancel = { vm.cancelBuild(b.id) }) }
            }

            // Guides, the live box with its size, and where it fits when it does not.
            if (drawing || drag != null || dropShown != null) Canvas(Modifier.fillMaxSize()) {
                val guide = androidx.compose.ui.graphics.Color(0xFF1C212A)
                for (cc in 0..WidgetGrid.COLS) drawLine(guide, Offset(sidePx + cc * pitchPx, 0f), Offset(sidePx + cc * pitchPx, rows * pitchPx), 1.dp.toPx())
                for (r in 0..rows) drawLine(guide, Offset(sidePx, r * pitchPx), Offset(sidePx + WidgetGrid.COLS * pitchPx, r * pitchPx), 1.dp.toPx())
                shown?.let { g ->
                    fun box(b: Cells, fill: androidx.compose.ui.graphics.Color, line: androidx.compose.ui.graphics.Color, dashed: Boolean) {
                        val tl = Offset(sidePx + b.x * pitchPx + 4.dp.toPx(), b.y * pitchPx + 4.dp.toPx())
                        val sz = Size(b.w * pitchPx - 8.dp.toPx(), b.h * pitchPx - 8.dp.toPx())
                        drawRoundRect(fill, tl, sz, CornerRadius(8.dp.toPx()))
                        drawRoundRect(line, tl, sz, CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx(), pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null))
                    }
                    g.hint?.let { box(it, Green.copy(alpha = 0.06f), Green.copy(alpha = 0.55f), true) }
                    if (g.fits) box(g.want, Green.copy(alpha = 0.12f), Green, false) else box(g.want, Surface2.copy(alpha = 0.7f), TextMuted, true)
                }
            }
            shown?.let { g ->
                val label = if (g.fits) "${g.want}" else if (g.hint != null) "That spot is taken. It fits at the green outline" else "That spot is taken"
                Text(
                    label, color = TextMain, fontSize = Tokens.Type.CAPTION.sp.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.offset(x = with(density) { (sidePx + g.want.x * pitchPx + 12.dp.toPx()).toDp() }.coerceAtMost(pageW - 220.dp), y = with(density) { (g.want.y * pitchPx + 10.dp.toPx()).toDp() })
                        .clip(RoundedCornerShape(50)).background(Surface2).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            if (drawing && shown == null) Text(
                "Drag to draw a box. Pick a size below if you like.", color = TextMuted, fontSize = Tokens.Type.BODY.sp.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = Tokens.Space.S5),
            )
        }
    }
}

/** S16: one quiet line at the bottom of a widget when its last refresh failed. The old numbers stay drawn above it. Never red, never a blank frame. */
@Composable
private fun ErrorStrip(s: WidgetsViewModel.Strip, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(4.dp).clip(RoundedCornerShape(Tokens.Radius.M)).background(Surface2).border(1.dp, Separator, RoundedCornerShape(Tokens.Radius.M))
            .clickable(onClick = onClick).heightIn(min = 32.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(s.line, color = TextMain, fontSize = Tokens.Type.CAPTION.sp.sp, maxLines = 2, modifier = Modifier.weight(1f))
        s.button?.let { Text(it, color = Green, fontSize = Tokens.Type.CAPTION.sp.sp, fontWeight = FontWeight.Medium) }
    }
}

/** A small round button in a widget's top end corner: the trash can. */
@Composable
private fun CornerButton(modifier: Modifier, touch: Dp, description: String, onClick: () -> Unit) {
    Box(modifier.size(touch).clickable(onClick = onClick).semantics { contentDescription = description }, Alignment.Center) {
        Canvas(Modifier.size(28.dp).clip(RoundedCornerShape(50)).background(Surface2).border(1.dp, Separator, RoundedCornerShape(50))) {
            val w = 1.8.dp.toPx()
            val l = size.width * 0.3f; val r = size.width * 0.7f
            drawLine(TextMain, Offset(l, size.height * 0.34f), Offset(r, size.height * 0.34f), w)
            drawLine(TextMain, Offset(size.width * 0.44f, size.height * 0.27f), Offset(size.width * 0.56f, size.height * 0.27f), w)
            drawRoundRect(TextMain, Offset(size.width * 0.34f, size.height * 0.4f), Size(size.width * 0.32f, size.height * 0.33f), CornerRadius(2.dp.toPx()), style = Stroke(w))
        }
    }
}

/** The bar that replaces Undo and Done while a box is being drawn: preset sizes and Cancel. */
@Composable
fun WidgetDrawBar(vm: WidgetsViewModel, page: Int) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Tokens.Space.S4), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap),
    ) {
        TextAction("Cancel", onClick = vm::cancel)
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
            for (p in WidgetGrid.PRESETS) Box(
                Modifier.heightIn(min = Tokens.MinTouch).clip(RoundedCornerShape(50)).background(Surface2).border(1.dp, Separator, RoundedCornerShape(50))
                    .clickable {
                        val taken = vm.cellsOn(page)
                        val spot = WidgetGrid.firstFree(p.w, p.h, taken, vm.rows)
                        if (spot == null) vm.say("No room for that size here. Try a smaller one or another page.") else vm.drawn(page, spot)
                    }.padding(horizontal = Tokens.Space.S4),
                Alignment.Center,
            ) { Text("${p.label} ${p.w}x${p.h}", color = TextMain, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

/** The sheets that belong to widgets: ask, preview, and the edit sheet (name, frame, remove). */
@Composable
fun WidgetSheets(vm: WidgetsViewModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pitch = WidgetGrid.pitchDp(maxWidth.value).dp
        when (val mode = vm.mode) {
            is WMode.Consent -> ConsentSheet(remember(mode) { WidgetPrompts.build(mode.text, mode.cells.w, mode.cells.h, vm.connShapes()) }, vm::sendBuild, vm::keepIt, vm::keepIt)
            is WMode.Build -> vm.builds.firstOrNull { it.id == mode.id }?.let { b ->
                BuildSheet(b, { vm.showReady(b.id) }, { vm.cancelBuild(b.id) }, { vm.retryBuild(b.id) }, { vm.editBuild(b.id) }, vm::cancel)
            }
            is WMode.Ask -> AskSheet(
                mode.text, mode.cells, mode.busy, vm::askText, vm::build, { vm.chooseTemplate(it) },
                { TemplateMatch.match(mode.text)?.let { m -> vm.chooseTemplate(m.id, m.params) } }, vm::cancel,
            )
            is WMode.Drop -> DropBar(mode.card.name, vm::cancel, Modifier.align(Alignment.BottomCenter).padding(bottom = 176.dp))
            is WMode.Api -> ApiCardSheet(vm::apiPreview, vm::cancel)
            is WMode.Preview -> PreviewSheet(mode.pending, pitch, vm::setPendingFrame, vm::place, vm::cancel)
            is WMode.Edit -> vm.items.firstOrNull { it.rec.id == mode.id }?.let { item ->
                EditWidgetSheet(item.rec.name, FrameStyle.of(item.rec.frame), { vm.rename(item.rec.id, it) }, { vm.setFrame(item.rec.id, it) }, { vm.remove(item.rec.id) }, vm::cancel)
            }
            else -> {}
        }
        vm.confirm?.let { McpConfirmSheet(it.asks, vm::confirmRun, vm::confirmCancel) }
        if (vm.connectionsOpen) ConnectionsDialog { vm.connectionsOpen = false; vm.refresh() }
    }
}

/** One quiet line at the top of the home screen: a notice with an optional button. */
@Composable
fun WidgetNotice(vm: WidgetsViewModel, modifier: Modifier = Modifier) {
    LaunchedEffect(vm.notice) { if (vm.notice != null) { delay(if (vm.noticeAction != null) 7000 else 3600); vm.say(null) } }
    vm.notice?.let { WidgetToast(it, vm.noticeAction?.first, { vm.noticeAction?.second?.invoke(); vm.say(null) }, modifier) }
}


/** While a card from the chat is being dropped: one line that says what to do, and a way out. */
@Composable
fun DropBar(name: String, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(horizontal = Tokens.Space.S4).clip(RoundedCornerShape(50)).background(Surface1)
            .border(1.dp, Green.copy(alpha = 0.6f), RoundedCornerShape(50)).padding(start = Tokens.Space.S4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Touch where ${name.take(20)} goes", color = TextMain, style = PomoText.Body)
        Box(
            Modifier.heightIn(min = Tokens.MinTouch).clickable(onClick = onCancel).padding(horizontal = Tokens.Space.S4)
                .semantics { contentDescription = "Cancel" },
            Alignment.Center,
        ) { Text("Cancel", color = Green, style = PomoText.BodyStrong) }
    }
}
