package com.ajstudio.pomodecklauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ajstudio.pomodecklauncher.chat.CardAction
import com.ajstudio.pomodecklauncher.chat.CardView
import com.ajstudio.pomodecklauncher.chat.PeekCard
import com.ajstudio.pomodecklauncher.chat.PeekUi
import com.ajstudio.pomodecklauncher.overlay.DropPlan
import com.ajstudio.pomodecklauncher.overlay.GlassBlur
import com.ajstudio.pomodecklauncher.overlay.GlassSize
import com.ajstudio.pomodecklauncher.overlay.GlassStage
import com.ajstudio.pomodecklauncher.overlay.GlassViewModel
import com.ajstudio.pomodecklauncher.overlay.LiveCard
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Durations and curves for the panel, from Tokens. Every duration is 0 when animations are off. */
object PeekMotion {
    data class Durations(val panelIn: Int, val panelOut: Int, val scrim: Int, val cardIn: Int, val cardStagger: Int, val cardOut: Int)

    fun durations(animationsOn: Boolean) = if (!animationsOn) Durations(0, 0, 0, 0, 0, 0) else Tokens.Motion.run {
        Durations(PANEL_IN, PANEL_OUT, SCRIM, CARD_IN, CARD_STAGGER, CARD_OUT)
    }

    fun ease(c: FloatArray) = CubicBezierEasing(c[0], c[1], c[2], c[3])
}

private val Hair = Color.White.copy(alpha = 0.12f)
private val Cloud = Color.White.copy(alpha = 0.07f)
private val CloudShape = RoundedCornerShape(24.dp)
private val Blue = Color(0xFF3C82E6)
private val BodyText = PomoText.GlassBody.copy(color = TextMain)
private val MutedText = PomoText.GlassBody.copy(color = TextMuted)
private val StrongText = PomoText.GlassStrong.copy(color = TextMain)
private val ChipText = PomoText.Small.copy(color = TextMuted)

/**
 * The floating Pomo's chat: a glass panel over the app in front. It is the one place to ask, to make a widget by chatting,
 * to try it live, and to send it home. Tap outside, swipe down on the top, or Back closes it. [blurLive] says whether the window
 * has real blur behind it: without it the tint is nearly solid so the words always read.
 */
@Composable
fun PeekPanel(
    ui: PeekUi, line: String, glass: GlassViewModel, blurLive: Boolean, animations: Boolean, focusAsk: Boolean,
    onCard: (PeekCard, Boolean) -> Unit,
    onAsk: (String) -> Unit,
    onAnswerAction: (CardAction) -> Unit,
    onOpenChat: () -> Unit,
    onAddHome: () -> Unit,
    onClose: () -> Unit,
) {
    val d = remember(animations) { PeekMotion.durations(animations) }
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    LaunchedEffect(closing) { if (closing) { shown = false; delay(d.panelOut.toLong()); onClose() } }
    var dragY by remember { mutableStateOf(0f) }
    val close = { closing = true }
    BackHandler { close() }

    val scrim by animateFloatAsState(if (shown) (if (blurLive) 0.22f else 0.5f) else 0f, tween(d.scrim), label = "scrim")
    val noRipple = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim))
            .clickable(interactionSource = noRipple, indication = null) { close() }
            // A swipe down anywhere outside the panel closes too.
            .draggable(rememberDraggableState { }, Orientation.Vertical, onDragStopped = { v -> if (v > 900f) close() })
            .windowInsetsPadding(WindowInsets.systemBars).imePadding()
            .semantics { contentDescription = "Pomo chat" },
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            val screenDpW = maxWidth.value
            val screenH = maxHeight
            val panelW = GlassSize.panelWidthDp(screenDpW).dp
            val px = with(LocalDensity.current) { (maxHeight * 0.4f).toPx() }
            AnimatedVisibility(
                visible = shown,
                enter = slideInVertically(tween(d.panelIn, easing = PeekMotion.ease(Tokens.Ease.EMPHASIZED_DECELERATE))) { it / 3 } + fadeIn(tween(d.panelIn)),
                exit = slideOutVertically(tween(d.panelOut, easing = PeekMotion.ease(Tokens.Ease.EMPHASIZED_ACCELERATE))) { it / 3 } + fadeOut(tween(d.panelOut)),
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                val shape = RoundedCornerShape(GlassBlur.RADIUS_DP.dp + 2.dp)
                val tint = Color(0xFF0C1017).copy(alpha = GlassBlur.tintAlpha(blurLive))
                Column(
                    Modifier.width(panelW).offset { androidx.compose.ui.unit.IntOffset(0, dragY.roundToInt()) }
                        .heightIn(max = screenH * 0.8f)
                        .clip(shape).background(tint).border(1.dp, Hair, shape)
                        // A soft light along the top edge.
                        .drawBehind { drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), 0f, 56.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 56.dp.toPx())) }
                        .clickable(interactionSource = noRipple, indication = null) {}
                        .padding(horizontal = 18.dp).padding(top = 6.dp, bottom = 14.dp),
                ) {
                    // The top part is the grip: drag it down to close.
                    Column(
                        Modifier.draggable(
                            rememberDraggableState { dy -> dragY = (dragY + dy).coerceAtLeast(0f) },
                            Orientation.Vertical,
                            onDragStopped = { v -> if (dragY > px * 0.4f || v > 1100f) close() else dragY = 0f },
                        ),
                    ) {
                        Box(Modifier.fillMaxWidth().height(20.dp), Alignment.Center) {
                            Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f)))
                        }
                        Header(line.ifBlank { "What can I do?" }, close)
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Body(ui, glass, d, animations, panelW.value, screenDpW, onCard, onAnswerAction, onAddHome)
                    }
                    Spacer(Modifier.height(12.dp))
                    AskLine(focusAsk, ui.asking || glass.stage is GlassStage.Building, glass.reviseNext, onAsk)
                    Box(
                        Modifier.fillMaxWidth().height(Tokens.MinTouch).clickable { onOpenChat() },
                        contentAlignment = Alignment.CenterStart,
                    ) { Text("Open full chat", style = StrongText.copy(color = TextMuted)) }
                }
            }
        }
    }
}

@Composable
private fun Header(line: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(PomoRed))
        Spacer(Modifier.size(12.dp))
        Text(line, style = StrongText, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(Tokens.MinTouch).clickable { onClose() }.semantics { contentDescription = "Close" },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
                val w = 2.dp.toPx()
                drawLine(TextMuted, Offset(2f, 2f), Offset(size.width - 2f, size.height - 2f), w, StrokeCap.Round)
                drawLine(TextMuted, Offset(size.width - 2f, 2f), Offset(2f, size.height - 2f), w, StrokeCap.Round)
            }
        }
    }
}

/** A glass cloud: a see-through plate with a hairline. */
@Composable
private fun CloudBox(modifier: Modifier = Modifier, fill: Color = Cloud, line: Color = Hair, content: @Composable () -> Unit) {
    Column(modifier.clip(CloudShape).background(fill).border(1.dp, line, CloudShape).padding(horizontal = 16.dp, vertical = 14.dp)) { content() }
}

@Composable
private fun Body(
    ui: PeekUi, glass: GlassViewModel, d: PeekMotion.Durations, animations: Boolean, panelDp: Float, screenDp: Float,
    onCard: (PeekCard, Boolean) -> Unit, onAnswerAction: (CardAction) -> Unit, onAddHome: () -> Unit,
) {
    val a = ui.answer
    val said = glass.said
    val stage = glass.stage
    val card = glass.card
    if (said != null) Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) {
        CloudBox(Modifier.widthIn(max = (panelDp * 0.82f).dp), fill = Green.copy(alpha = 0.14f), line = Green.copy(alpha = 0.35f)) { Text(said, style = BodyText) }
    }
    when {
        ui.asking && a == null -> CloudBox(Modifier.fillMaxWidth()) { Text("Thinking...", style = MutedText) }
        a != null -> CloudBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
                if (a.showText) Text(a.text, style = BodyText)
                val s = a.surface
                if (s != null && !s.isEmpty) CardView(s, onAnswerAction)
                val chip = s?.chip
                if (!chip.isNullOrBlank()) Text(chip, style = ChipText.copy(color = if (chip == "cloud") Blue else Green))
            }
        }
        stage is GlassStage.Idle && card == null && said == null ->
            ui.cards.orEmpty().take(1).forEachIndexed { i, c -> StaggerIn(i, d) { CardRow(c, i == 0 && c.primary != null, onCard) } }
    }
    when (stage) {
        is GlassStage.Consent -> ConsentCloud(stage, glass)
        is GlassStage.Building -> CloudBox(Modifier.fillMaxWidth()) {
            Text("Pomo is making it", style = StrongText)
            Text(stage.step, style = MutedText)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
                val t = remember { Animatable(0f) }
                LaunchedEffect(animations) { if (animations) while (true) { t.snapTo(0f); t.animateTo(1f, tween(1400)) } else t.snapTo(0.4f) }
                Box(Modifier.offset(x = (panelDp * 0.6f * t.value).dp).width(60.dp).height(4.dp).clip(CircleShape).background(Green))
            }
            Box(Modifier.heightIn(min = Tokens.MinTouch).clickable { glass.cancelBuild() }, Alignment.CenterStart) { Text("Cancel", style = StrongText.copy(color = Green)) }
        }
        is GlassStage.Note -> CloudBox(Modifier.fillMaxWidth()) { Text(stage.line, style = BodyText) }
        GlassStage.Idle -> {}
    }
    if (card != null && stage !is GlassStage.Building) LiveCardBlock(card, glass, animations, panelDp, screenDp, onAddHome)
}

@Composable
private fun ConsentCloud(c: GlassStage.Consent, glass: GlassViewModel) {
    var open by remember(c.text) { mutableStateOf(false) }
    CloudBox(Modifier.fillMaxWidth()) {
        Text(if (c.change) "Send this change to build it?" else "Send this to build your widget?", style = StrongText)
        Spacer(Modifier.height(6.dp))
        Text("Your words, the box size and fixed building instructions go to the cloud. Nothing else leaves your phone.", style = MutedText)
        Box(Modifier.heightIn(min = Tokens.MinTouch).clickable { open = !open }, Alignment.CenterStart) {
            Text(if (open) "Hide the exact text" else "See the exact text", style = StrongText.copy(color = Blue))
        }
        if (open) Box(Modifier.fillMaxWidth().heightIn(max = 150.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.3f)).verticalScroll(rememberScrollState()).padding(10.dp)) {
            Text(c.text, style = ChipText)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
            Pill("Send", filled = true) { glass.send() }
            Pill("Keep it here", filled = false) { glass.keepHere() }
        }
    }
}

@Composable
private fun Pill(label: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(Tokens.MinTouch).clip(CircleShape)
            .then(if (filled) Modifier.background(Green) else Modifier.background(Color.White.copy(alpha = 0.08f)).border(1.dp, Hair, CircleShape))
            .clickable(onClick = onClick).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = StrongText.copy(color = if (filled) Bg else TextMain), maxLines = 1) }
}

/**
 * The widget, drawn at its real size from the same renderer as home, and running: the same engine and connection guard.
 * Hold it to lift it, drag it to a side edge to send it home. The buttons do the same without dragging.
 */
@Composable
private fun LiveCardBlock(card: LiveCard, glass: GlassViewModel, animations: Boolean, panelDp: Float, screenDp: Float, onAddHome: () -> Unit) {
    val cur = card.chain.current
    val density = LocalDensity.current
    val screenPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val edgePx = with(density) { 36.dp.toPx() }
    var lifted by remember { mutableStateOf(false) }
    var off by remember { mutableStateOf(Offset.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var sent by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(if (lifted) 1f else 0f, tween(if (animations) 140 else 0), label = "lift")
    val back by animateFloatAsState(1f, tween(0), label = "b")
    val cardW = GlassSize.cardWidthDp(screenDp, card.spec.w).dp
    val cardH = GlassSize.cardHeightDp(screenDp, card.spec.h).dp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(card.spec.name, style = StrongText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            val src = cur?.source.orEmpty()
            val chip = when (src) { "cloud" -> "cloud"; "on_device" -> "on phone"; else -> "template" }
            Text(chip, style = ChipText.copy(color = if (src == "cloud") Blue else if (src == "on_device") Green else TextMuted),
                modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.07f)).padding(horizontal = 10.dp, vertical = 3.dp))
        }
        AnimatedContent(
            targetState = card,
            contentKey = { it.chain.steps.size.toString() + it.chain.current?.json },
            transitionSpec = { (fadeIn(tween(if (animations) 260 else 0)) togetherWith fadeOut(tween(if (animations) 200 else 0))).using(SizeTransform(clip = false)) },
            label = "card",
        ) { c ->
            Box(
                Modifier.size(cardW, cardH)
                    .onGloballyPositioned { origin = it.positionInRoot() }
                    .graphicsLayer {
                        val s = 1f + 0.04f * lift
                        scaleX = s; scaleY = s
                        translationX = off.x; translationY = off.y
                        shadowElevation = 22.dp.toPx() * lift
                        shape = RoundedCornerShape(16.dp); clip = false
                    }
                    .pointerInput(card.id, animations) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { lifted = true; sent = false },
                            onDrag = { change, amount ->
                                change.consume()
                                off += amount
                                val fx = origin.x + change.position.x
                                if (!sent && DropPlan.nearEdge(fx, screenPx, edgePx)) { sent = true; lifted = false; off = Offset.Zero; onAddHome() }
                            },
                            onDragEnd = { lifted = false; off = Offset.Zero },
                            onDragCancel = { lifted = false; off = Offset.Zero },
                        )
                    }
                    .semantics { contentDescription = "${c.spec.name}, hold and drag to the edge to put it on home" },
            ) {
                WidgetFrame(FrameStyle.CARD, Modifier.fillMaxSize()) {
                    WidgetView(c.spec, c.state, c.inputs, glass.callbacks, glass.now, Modifier.fillMaxSize())
                }
            }
        }
        glass.strips[card.id]?.let { Text(it, style = ChipText) }
        if (glass.reviseNext) Text("Type what to change below.", style = MutedText)
        else Row(horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
            Pill("Change it", filled = false) { glass.changeIt() }
            if (card.chain.canUndo) Pill("Undo", filled = false) { glass.undo() }
            Pill("Add to home", filled = true) { onAddHome() }
        }
        Text("Hold the card and drag it to the edge to put it on home.", style = ChipText)
    }
}

@Composable
private fun StaggerIn(index: Int, d: PeekMotion.Durations, content: @Composable () -> Unit) {
    val t = remember { Animatable(if (d.cardIn == 0) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (d.cardIn > 0) { delay((index * d.cardStagger).toLong()); t.animateTo(1f, tween(d.cardIn, easing = PeekMotion.ease(Tokens.Ease.STANDARD_DECELERATE))) }
    }
    val rise = with(LocalDensity.current) { 8.dp.toPx() }
    Box(Modifier.alpha(t.value).offset(y = with(LocalDensity.current) { ((1f - t.value) * rise).toDp() })) { content() }
}

@Composable
private fun CardRow(c: PeekCard, primaryCard: Boolean, onCard: (PeekCard, Boolean) -> Unit) {
    CloudBox(Modifier.fillMaxWidth(), line = if (primaryCard) Green.copy(alpha = 0.4f) else Hair) {
        Text(c.title, style = StrongText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(c.body, style = MutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (c.primary != null || c.secondary != null) {
            Spacer(Modifier.height(Tokens.Space.S2))
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
                if (c.primary != null) Pill(c.primary, filled = true) { onCard(c, true) }
                if (c.secondary != null) Box(Modifier.height(Tokens.MinTouch).clip(CircleShape).clickable { onCard(c, false) }.padding(horizontal = Tokens.Space.S4), Alignment.Center) { Text(c.secondary, style = StrongText) }
            }
        }
    }
}

@Composable
private fun AskLine(focusIt: Boolean, busy: Boolean, revising: Boolean, onAsk: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusIt, revising) { if (focusIt || revising) runCatching { focus.requestFocus() } }
    fun send() { val t = text.trim(); if (t.isNotEmpty() && !busy) { text = ""; onAsk(t) } }
    val field = RoundedCornerShape(26.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(field).background(Color.White.copy(alpha = 0.08f)).border(1.dp, if (revising) Green.copy(alpha = 0.5f) else Hair, field).padding(start = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            textStyle = BodyText, cursorBrush = SolidColor(Green),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }),
            modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Ask Pomo" },
            decorationBox = { inner -> Box(contentAlignment = Alignment.CenterStart) { if (text.isEmpty()) Text(if (revising) "What should change?" else "Ask, or make a widget", style = MutedText, maxLines = 1); inner() } },
        )
        Box(
            Modifier.size(Tokens.MinTouch).padding(2.dp).clip(CircleShape).background(if (text.isNotBlank()) Green else Color.White.copy(alpha = 0.06f))
                .clickable { send() }.semantics { contentDescription = "Send" },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
                val c = if (text.isNotBlank()) Bg else TextMuted
                val w = 2.2.dp.toPx()
                drawLine(c, Offset(size.width / 2, size.height - 2f), Offset(size.width / 2, 3f), w, StrokeCap.Round)
                drawLine(c, Offset(size.width / 2, 2f), Offset(3f, size.height / 2 - 1f), w, StrokeCap.Round)
                drawLine(c, Offset(size.width / 2, 2f), Offset(size.width - 3f, size.height / 2 - 1f), w, StrokeCap.Round)
            }
        }
    }
}
