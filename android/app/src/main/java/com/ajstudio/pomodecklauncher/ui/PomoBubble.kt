package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import com.ajstudio.pomodecklauncher.chat.CardAction
import com.ajstudio.pomodecklauncher.chat.CardView
import com.ajstudio.pomodecklauncher.chat.PeekAnswer
import com.ajstudio.pomodecklauncher.chat.UiMessage
import com.ajstudio.pomodecklauncher.domain.QuickAct
import com.ajstudio.pomodecklauncher.domain.QuickAnswer
import com.ajstudio.pomodecklauncher.domain.QuickChatState
import com.ajstudio.pomodecklauncher.domain.FaceSignal
import com.ajstudio.pomodecklauncher.domain.TYPE_MS
import com.ajstudio.pomodecklauncher.domain.Kind
import com.ajstudio.pomodecklauncher.domain.Say
import com.ajstudio.pomodecklauncher.domain.SayAction
import com.ajstudio.pomodecklauncher.domain.Visemes
import com.ajstudio.pomodecklauncher.home.PomoMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Speech bubble colours: light bubble, dark words, like a comic. Easy to read over any wallpaper.
private val BubbleBg = Color(0xFFE8EAED)
private val BubbleText = Color(0xFF040507)
private val BubbleMuted = Color(0xFF5B6472)

/**
 * Pomo, the side agent. A face that sits half-tucked into the screen edge (drag it to move),
 * and a speech bubble that opens from it when Pomo has something to say.
 * Tap the face and the bubble asks "What do you need?" with a small field inside it.
 * This is the only chat box in the launcher.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PomoLayer(
    say: Say?,
    asking: Boolean,
    askOpen: Boolean,
    onAction: (SayAction) -> Unit,
    onDismiss: () -> Unit,
    onFaceTap: () -> Unit,
    onFaceLong: () -> Unit,
    onSubmit: (String) -> Unit,
    side: com.ajstudio.pomodecklauncher.domain.Side,
    modifier: Modifier = Modifier,
    quick: QuickBridge? = null,
) {
    val still = reducedMotion()
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()
        val face = 64.dp
        val facePx = with(density) { face.toPx() }
        val maxX = with(density) { maxWidth.toPx() } - facePx
        val maxY = with(density) { maxHeight.toPx() } - facePx
        val tuck = facePx * 0.42f
        val margin = with(density) { 10.dp.toPx() }

        var onRight by remember(side) { mutableStateOf(side == com.ajstudio.pomodecklauncher.domain.Side.RIGHT) }
        var y by remember { mutableFloatStateOf(maxY * 0.58f) }
        // The keyboard shrinks this area: keep Pomo (and so the bubble) inside it.
        LaunchedEffect(maxY) { y = y.coerceIn(0f, maxY.coerceAtLeast(0f)) }
        var dragX by remember { mutableStateOf<Float?>(null) }
        var askText by remember { mutableStateOf("") }
        val quickOpen = quick?.state?.open == true
        val showing = say != null || askOpen || quickOpen
        LaunchedEffect(askOpen) { if (!askOpen) askText = "" }

        // Pomo slides out of the edge to talk, and tucks back in when done: one smooth ease.
        val peek by animateFloatAsState(if (showing) 1f else 0f, if (still) snap() else tween(420, easing = FastOutSlowInEasing), label = "peek")
        val edgeX = if (onRight) (maxX + tuck) - peek * (tuck + margin) else -tuck + peek * (tuck + margin)
        // After a drag Pomo eases to the edge instead of jumping there.
        val release = remember { Animatable(1f) }
        var releaseX by remember { mutableFloatStateOf(0f) }
        val x = dragX ?: (releaseX + (edgeX - releaseX) * release.value)

        // Idle motion: drift, breath and a faint tilt, read in the draw phase only. Paused while dragged or off screen.
        var clock by remember { mutableFloatStateOf(0f) }
        val amp by animateFloatAsState(if (dragX != null || still) 0f else 1f, tween(350, easing = FastOutSlowInEasing), label = "amp")
        if (!still) {
            val life = LocalLifecycleOwner.current.lifecycle
            LaunchedEffect(Unit) {
                life.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (true) withFrameNanos { clock = it / 1_000_000_000f }
                }
            }
        }

        // A soft settle each time a new line arrives: a small swell and a slow return, no bounce.
        val swell = remember { Animatable(1f) }
        LaunchedEffect(say?.at) {
            if (say != null && !still) {
                swell.animateTo(1.06f, tween(180, easing = FastOutSlowInEasing))
                swell.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            }
        }

        // Tap anywhere else closes a bubble that is waiting for an answer. A half-typed question is never thrown away.
        val needsAnswer = (say != null && (say.buttons.isNotEmpty() || say.kind == Kind.PROMPT)) || askOpen || quickOpen
        if (needsAnswer) {
            // The quick chat always closes on a tap outside, and on a swipe.
            Box(Modifier.fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, indication = null) {
                    if (quickOpen || !(askOpen && askText.isNotBlank())) onDismiss()
                }
                .pointerInput(quickOpen) {
                    if (quickOpen) detectDragGestures(onDragStart = { onDismiss() }) { change, _ -> change.consume() }
                })
        }

        // The bubble opens from Pomo (scale and fade) and closes the same way. It keeps its last content while fading out.
        val open by animateFloatAsState(if (showing) 1f else 0f, if (still) snap() else tween(240, easing = FastOutSlowInEasing), label = "bubble")
        var lastSay by remember { mutableStateOf<Say?>(null) }
        var lastAsk by remember { mutableStateOf(false) }
        var lastQuick by remember { mutableStateOf(false) }
        if (showing) { lastSay = say; lastAsk = askOpen; lastQuick = quickOpen }
        val shownSay = if (showing) say else lastSay
        val shownAsk = if (showing) askOpen else lastAsk
        val shownQuick = if (showing) quickOpen else lastQuick

        if (open > 0.01f && (shownSay != null || shownAsk || shownQuick)) {
            val listMax = maxHeight * 0.4f
            val maxBubble = with(density) { (maxWidth - face - 28.dp).toPx() }
            val bubbleW = minOf(maxBubble, with(density) { 290.dp.toPx() })
            var bubbleH by remember { mutableIntStateOf(0) }
            val faceCy = y + facePx / 2
            val top = (faceCy - bubbleH * 0.7f).coerceIn(0f, (with(density) { maxHeight.toPx() } - bubbleH).coerceAtLeast(0f))
            val left = if (onRight) x - bubbleW - margin else x + facePx + margin
            val tailY = (faceCy - top).coerceIn(28f, (bubbleH - 28f).coerceAtLeast(28f))

            Box(
                Modifier
                    .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .width(with(density) { bubbleW.toDp() })
                    .onSizeChanged { bubbleH = it.height }
                    .graphicsLayer {
                        val s = 0.86f + 0.14f * open
                        scaleX = s; scaleY = s; alpha = open
                        transformOrigin = TransformOrigin(if (onRight) 1f else 0f, if (bubbleH > 0) tailY / bubbleH else 0.5f)
                    },
            ) {
                // Tail pointing at Pomo.
                Canvas(Modifier.size(1.dp).offset { IntOffset(if (onRight) bubbleW.roundToInt() else 0, 0) }) {
                    val t = 9.dp.toPx(); val d = if (onRight) 1f else -1f
                    drawPath(Path().apply {
                        moveTo(0f, tailY - t); lineTo(d * t * 1.3f, tailY); lineTo(0f, tailY + t); close()
                    }, BubbleBg)
                }
                Column(
                    Modifier.fillMaxWidth().shadow(14.dp, RoundedCornerShape(22.dp))
                        .background(BubbleBg, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (shownQuick && quick != null) QuickInside(quick, listMax, still)
                    else if (shownAsk) AskInside(askText, { askText = it }, onSubmit, onDismiss)
                    else if (shownSay != null) SayInside(shownSay, onAction, still)
                }
            }
        }

        // A soft shadow on the ground under Pomo. It narrows a little as Pomo drifts up.
        Box(
            Modifier
                .offset { IntOffset((x + facePx * 0.17f).roundToInt(), (y + facePx * 0.98f).roundToInt()) }
                .graphicsLayer {
                    val k = 1f + (PomoMotion.shadow(clock) - 1f) * amp
                    scaleX = k; scaleY = k; alpha = 0.55f * (1f - peek * 0.5f)
                }
                .size(face * 0.66f, 9.dp)
                .background(Brush.radialGradient(listOf(Color(0x66000000), Color.Transparent)), CircleShape),
        )

        // The face. The Rive view is an Android View that swallows touches, so a plain
        // Compose layer sits on top of it and takes the taps and drags.
        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .graphicsLayer {
                    val s = swell.value * (1f + (PomoMotion.breath(clock) - 1f) * amp)
                    scaleX = s; scaleY = s
                    translationY = PomoMotion.dy(clock) * amp * density.density
                    translationX = PomoMotion.dx(clock) * amp * density.density
                    rotationZ = PomoMotion.tilt(clock) * amp
                }
                .shadow(10.dp, CircleShape)
                .border(2.dp, if (showing) Green.copy(alpha = 0.7f) else Separator, CircleShape),
        ) {
            PomoFace(mood = say?.mood, size = face, asking = asking)
            Box(Modifier.size(face)
                .semantics {
                    contentDescription = "Pomo. Tap to ask, drag to move."
                    onClick { if (showing) onDismiss() else onFaceTap(); true }
                }
                .pointerInput(showing) {
                    detectTapGestures(onLongPress = { onFaceLong() }, onTap = { if (showing) onDismiss() else onFaceTap() })
                }
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragStart = { dragX = x },
                        onDragEnd = {
                            val from = dragX ?: x
                            onRight = from > maxX / 2
                            releaseX = from; dragX = null
                            scope.launch { release.snapTo(0f); release.animateTo(1f, tween(if (still) 1 else 420, easing = FastOutSlowInEasing)) }
                        },
                        onDragCancel = { dragX = null },
                    ) { change, drag ->
                        change.consume()
                        dragX = ((dragX ?: x) + drag.x).coerceIn(-tuck, maxX + tuck)
                        y = (y + drag.y).coerceIn(0f, maxY)
                    }
                })
        }
    }
}

/** How fast the bubble types: about 40 characters a second, close to speech, so the mouth has time to show each shape. */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SayInside(say: Say, onAction: (SayAction) -> Unit, still: Boolean) {
    var shown by remember(say.at, say.text) { mutableIntStateOf(if (still) say.text.length else 0) }
    // A placeholder ("Let me think...") has no words to mouth; the face already looks thoughtful.
    val mouthed = !still && !say.text.startsWith("Let me think")
    LaunchedEffect(say.at, say.text) {
        while (shown < say.text.length) {
            shown++
            // One owner for the mouth: the phone's voice or the live voice when they run, else the typing.
            if (mouthed && !FaceSignal.voiceOn.value && !FaceSignal.listening.value) FaceSignal.mouth.value = Visemes.at(say.text, shown - 1)
            delay(TYPE_MS)
        }
        if (!FaceSignal.voiceOn.value) FaceSignal.mouth.value = Visemes.REST
    }
    // A dismissed or replaced bubble never leaves the mouth open.
    DisposableEffect(say.at, say.text) {
        onDispose { if (!FaceSignal.voiceOn.value) FaceSignal.mouth.value = Visemes.REST }
    }
    if (!say.chip.isNullOrBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
            Box(Modifier.size(6.dp).background(if (say.chip == "cloud") Color(0xFF3C82E6) else Color(0xFF02A964), CircleShape))
            Spacer(Modifier.width(5.dp))
            Text(say.chip, fontSize = 10.5.sp, fontFamily = Mono, fontWeight = FontWeight.Bold, color = BubbleMuted)
        }
    }
    Box {
        // The full text is laid out invisibly first so the bubble does not grow while typing.
        Text(say.text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.Transparent)
        Text(say.text.take(shown), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = BubbleText)
    }
    if (say.buttons.isNotEmpty()) {
        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            say.buttons.forEach { b -> BubblePill(b.label, b.primary) { onAction(b.action) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskInside(text: String, onText: (String) -> Unit, onSend: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }
    Text("What do you need?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BubbleText)
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp).background(Color.White, RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFFD3D7DD), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (text.isEmpty()) Text("Open an app, set a timer, ask...", fontSize = 14.sp, color = BubbleMuted)
        BasicTextField(
            value = text, onValueChange = onText, singleLine = true,
            textStyle = TextStyle(color = BubbleText, fontSize = 14.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(BubbleText),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (text.isNotBlank()) onSend(text) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BubblePill("What's next?", false) { onSend("What should I do next for my goal?") }
        BubblePill("5 min break", false) { onSend("set a break for 5 min") }
        BubblePill("Quick note", false) { onText("note: ") }
        BubblePill("Close", false) { onClose() }
    }
}

/** Everything the bubble needs for its own chat. The home screen builds it from the view models. */
class QuickBridge(
    val state: QuickChatState,
    /** The chat message behind an answer, read live so a Confirm that was answered shows its result. */
    val message: (Long) -> UiMessage?,
    val send: (String) -> Unit,
    val onCard: (Long, CardAction) -> Unit,
    val act: (QuickAct) -> Unit,
    val openFull: () -> Unit,
    val close: () -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickInside(q: QuickBridge, listMax: androidx.compose.ui.unit.Dp, still: Boolean) {
    val s = q.state
    var text by remember { mutableStateOf("") }
    val scroll = androidx.compose.foundation.rememberScrollState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }
    LaunchedEffect(s.turns.size, s.busy) { delay(60); scroll.animateScrollTo(scroll.maxValue) }
    fun go(t: String) { val v = t.trim(); if (v.isNotEmpty() && !s.busy) { text = ""; q.send(v) } }

    if (s.turns.isEmpty()) Text("What do you need?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BubbleText)
    else Column(
        Modifier.fillMaxWidth().heightIn(max = listMax).verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        s.turns.forEachIndexed { i, t ->
            Text(
                t.question, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = BubbleMuted, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            val a = t.answer
            if (a == null) Text("Thinking...", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BubbleMuted)
            else QuickAnswerView(t.id, a, q, latest = i == s.turns.lastIndex, still = still)
        }
    }
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp).background(Color.White, RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFFD3D7DD), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (text.isEmpty()) Text(if (s.turns.isEmpty()) "Open an app, set a timer, ask..." else "Ask a follow up", fontSize = 14.sp, color = BubbleMuted)
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            textStyle = TextStyle(color = BubbleText, fontSize = 14.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(BubbleText),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { go(text) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Ask Pomo" },
        )
    }
    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (s.turns.isEmpty()) {
            BubblePill("What's next?", false) { go("What should I do next for my goal?") }
            BubblePill("5 min break", false) { go("set a break for 5 min") }
        } else if (!s.busy) BubblePill("Open full chat", false) { q.openFull() }
        BubblePill(if (s.turns.isEmpty()) "Close" else "Thanks", false) { q.close() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAnswerView(turnId: Long, a: QuickAnswer, q: QuickBridge, latest: Boolean, still: Boolean) {
    val msg = a.msgId?.let(q.message)
    val text = msg?.text ?: a.text
    val surface = msg?.surface
    val chip = surface?.chip
    if (PeekAnswer(text, surface, a.msgId).showText) {
        SayInside(Say(text, Kind.REPLY, turnId, chip = chip), {}, still || !latest)
    } else if (!chip.isNullOrBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(if (chip == "cloud") Color(0xFF3C82E6) else Color(0xFF02A964), CircleShape))
            Spacer(Modifier.width(5.dp))
            Text(chip, fontSize = 10.5.sp, fontFamily = Mono, fontWeight = FontWeight.Bold, color = BubbleMuted)
        }
    }
    if (surface != null && !surface.isEmpty && a.msgId != null) {
        // The cards are drawn for a dark surface, so they sit on a dark panel inside the light bubble.
        Box(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(14.dp)).padding(10.dp)) {
            CardView(surface) { act -> q.onCard(a.msgId, act) }
        }
    }
    // Buttons belong to the newest answer only; an older "Draw it" would act on the wrong words.
    if (latest && a.buttons.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        a.buttons.forEach { b -> BubblePill(b.label, b.primary) { q.act(b.act) } }
    }
}

@Composable
private fun BubblePill(label: String, primary: Boolean, onClick: () -> Unit) {
    Text(
        label, fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
        color = if (primary) Color(0xFF02140B) else BubbleText,
        modifier = Modifier
            .then(if (primary) Modifier.background(Green, RoundedCornerShape(99.dp))
                  else Modifier.border(1.dp, Color(0xFFC3C8CF), RoundedCornerShape(99.dp)))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}
