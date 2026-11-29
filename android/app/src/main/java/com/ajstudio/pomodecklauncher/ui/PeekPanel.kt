package com.ajstudio.pomodecklauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.chat.CardAction
import com.ajstudio.pomodecklauncher.chat.CardView
import com.ajstudio.pomodecklauncher.chat.PeekCard
import com.ajstudio.pomodecklauncher.chat.PeekSwipe
import com.ajstudio.pomodecklauncher.chat.PeekUi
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

private val CardTitle = TextStyle(fontFamily = Sans, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = TextMain)
private val Body14 = TextStyle(fontFamily = Sans, fontSize = 14.sp, color = TextMuted)
private val Label14 = TextStyle(fontFamily = Sans, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextMain)
private val Chip12 = TextStyle(fontFamily = Sans, fontSize = 12.sp, color = TextMuted)

/**
 * The side panel. Stateless: [ui] is what to show. The panel slides in from its edge, shows the Pomo line, at most
 * three cards, one ask line and "Open full chat". An answer replaces the cards. [onClose] runs after the slide out.
 */
@Composable
fun PeekPanel(
    ui: PeekUi, line: String, rightSide: Boolean, animations: Boolean, focusAsk: Boolean,
    onCard: (PeekCard, Boolean) -> Unit,
    onAsk: (String) -> Unit,
    onAnswerAction: (CardAction) -> Unit,
    onOpenChat: () -> Unit,
    onClose: () -> Unit,
) {
    val d = remember(animations) { PeekMotion.durations(animations) }
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    LaunchedEffect(closing) { if (closing) { shown = false; delay(d.panelOut.toLong()); onClose() } }
    var dragX by remember { mutableStateOf(0f) }
    val close = { closing = true }
    BackHandler { close() }

    val scrim by animateFloatAsState(if (shown) 0.52f else 0f, tween(d.scrim), label = "scrim")
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() }
            .windowInsetsPadding(WindowInsets.systemBars).imePadding()
            .semantics { contentDescription = "Pomo panel" },
        contentAlignment = if (rightSide) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = if (rightSide) Alignment.CenterEnd else Alignment.CenterStart) {
            val panelW = minOf(maxWidth * Tokens.PanelWidthFraction, Tokens.PanelMaxWidth)
            val px = with(LocalDensity.current) { panelW.roundToPx() }
            val dir = if (rightSide) 1 else -1
            AnimatedVisibility(
                visible = shown,
                enter = slideInHorizontally(tween(d.panelIn, easing = PeekMotion.ease(Tokens.Ease.EMPHASIZED_DECELERATE))) { dir * px },
                exit = slideOutHorizontally(tween(d.panelOut, easing = PeekMotion.ease(Tokens.Ease.EMPHASIZED_ACCELERATE))) { dir * px },
            ) {
                val edge = 0.dp; val inner = Tokens.Radius.L
                val shape = if (rightSide) RoundedCornerShape(inner, edge, edge, inner) else RoundedCornerShape(edge, inner, inner, edge)
                Column(
                    Modifier.width(panelW)
                        .offset { androidx.compose.ui.unit.IntOffset(dragX.roundToInt(), 0) }
                        .heightIn(max = maxHeight * 0.7f)
                        .clip(shape).background(Surface1).border(1.dp, Surface2, shape)
                        // A swipe toward the panel's edge closes it (a quarter of its width, or a fling).
                        .draggable(
                            orientation = Orientation.Horizontal,
                            state = rememberDraggableState { dx -> dragX = if (rightSide) (dragX + dx).coerceAtLeast(0f) else (dragX + dx).coerceAtMost(0f) },
                            onDragStopped = { v -> if (PeekSwipe.closes(dragX, v, px.toFloat(), rightSide)) close() else dragX = 0f },
                        )
                        // A tap inside the panel must not reach the scrim.
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(Tokens.Space.S4),
                ) {
                    // "Open full chat" stays outside the scroll area, so the keyboard never clips it.
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        Header(line, close)
                        Spacer(Modifier.height(Tokens.Space.S3))
                        Body(ui, d, onCard, onAnswerAction)
                        Spacer(Modifier.height(Tokens.Space.S3))
                        AskLine(focusAsk, ui.asking, onAsk)
                    }
                    Box(
                        Modifier.fillMaxWidth().height(Tokens.MinTouch).clickable { onOpenChat() },
                        contentAlignment = Alignment.CenterStart,
                    ) { Text("Open full chat", style = Label14) }
                }
            }
        }
    }
}



@Composable
private fun Header(line: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 4.dp).size(40.dp).clip(CircleShape).background(PomoRed))
        Spacer(Modifier.size(Tokens.Space.S3))
        Text(line, style = CardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(top = 10.dp))
        Box(
            Modifier.size(Tokens.MinTouch).clickable { onClose() }.semantics { contentDescription = "Close" },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
                val w = 2.dp.toPx()
                drawLine(TextMuted, androidx.compose.ui.geometry.Offset(2f, 2f), androidx.compose.ui.geometry.Offset(size.width - 2f, size.height - 2f), w, StrokeCap.Round)
                drawLine(TextMuted, androidx.compose.ui.geometry.Offset(size.width - 2f, 2f), androidx.compose.ui.geometry.Offset(2f, size.height - 2f), w, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun Body(ui: PeekUi, d: PeekMotion.Durations, onCard: (PeekCard, Boolean) -> Unit, onAnswerAction: (CardAction) -> Unit) {
    val a = ui.answer
    when {
        ui.asking && a == null -> Text("Thinking...", style = Body14, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).padding(Tokens.Space.S4))
        a != null -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).padding(Tokens.Space.S4), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            if (a.showText) Text(a.text, style = TextStyle(fontFamily = Sans, fontSize = 14.sp, color = TextMain))
            val s = a.surface
            if (s != null && !s.isEmpty) CardView(s, onAnswerAction)
            val chip = s?.chip
            if (!chip.isNullOrBlank()) Text(chip, style = Chip12.copy(color = if (chip == "cloud") Color(0xFF3C82E6) else Green))
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            ui.cards.orEmpty().forEachIndexed { i, c -> StaggerIn(i, d) { CardRow(c, i == 0 && c.primary != null, onCard) } }
        }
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
    val shape = RoundedCornerShape(Tokens.Radius.L)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Surface2)
            .then(if (primaryCard) Modifier.border(1.dp, Green.copy(alpha = 0.4f), shape) else Modifier)
            .padding(Tokens.Space.S4),
    ) {
        Text(c.title, style = Label14, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(c.body, style = Body14, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (c.primary != null || c.secondary != null) {
            Spacer(Modifier.height(Tokens.Space.S3))
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.TouchGap), verticalAlignment = Alignment.CenterVertically) {
                if (c.primary != null) Box(
                    Modifier.height(Tokens.MinTouch).clip(CircleShape).background(Green).clickable { onCard(c, true) }.padding(horizontal = Tokens.Space.S5),
                    contentAlignment = Alignment.Center,
                ) { Text(c.primary, style = Label14.copy(color = Bg)) }
                if (c.secondary != null) Box(
                    Modifier.height(Tokens.MinTouch).clip(CircleShape).clickable { onCard(c, false) }.padding(horizontal = Tokens.Space.S4),
                    contentAlignment = Alignment.Center,
                ) { Text(c.secondary, style = Label14) }
            }
        }
    }
}

@Composable
private fun AskLine(focusIt: Boolean, busy: Boolean, onAsk: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusIt) { if (focusIt) runCatching { focus.requestFocus() } }
    fun send() { val t = text.trim(); if (t.isNotEmpty() && !busy) { text = ""; onAsk(t) } }
    Row(
        Modifier.fillMaxWidth().height(Tokens.MinTouch).clip(CircleShape).background(Surface2).padding(start = Tokens.Space.S4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            textStyle = TextStyle(fontFamily = Sans, fontSize = 14.sp, color = TextMain), cursorBrush = SolidColor(Green),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }),
            modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Ask Pomo" },
            decorationBox = { inner -> Box(contentAlignment = Alignment.CenterStart) { if (text.isEmpty()) Text("Ask Pomo", style = Body14); inner() } },
        )
        if (text.isNotBlank()) Box(
            Modifier.size(Tokens.MinTouch).clickable { send() }.semantics { contentDescription = "Send" },
            contentAlignment = Alignment.Center,
        ) { Text("Send", style = Label14.copy(color = Green)) }
    }
}
