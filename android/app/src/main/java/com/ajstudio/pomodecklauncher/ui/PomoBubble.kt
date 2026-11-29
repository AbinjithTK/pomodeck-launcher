package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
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
import com.ajstudio.pomodecklauncher.domain.Kind
import com.ajstudio.pomodecklauncher.domain.Mood
import com.ajstudio.pomodecklauncher.domain.Say
import com.ajstudio.pomodecklauncher.domain.SayAction
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// Speech bubble colours: light bubble, dark words, like a comic. Easy to read over any wallpaper.
private val BubbleBg = Color(0xFFE8EAED)
private val BubbleText = Color(0xFF040507)
private val BubbleMuted = Color(0xFF5B6472)

/**
 * Pomo, the side agent. A face that sits half-tucked into the screen edge (drag it to move),
 * and a speech bubble that pops out beside it when Pomo has something to say.
 * Tap the face with nothing showing and the bubble asks "What do you need?" with a small
 * field inside it. There is no other chat box on the home screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PomoLayer(
    say: Say?,
    asking: Boolean,
    onAction: (SayAction) -> Unit,
    onDismiss: () -> Unit,
    onFaceTap: () -> Unit,
    onFaceLong: () -> Unit,
    side: com.ajstudio.pomodecklauncher.domain.Side,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val face = 64.dp
        val facePx = with(density) { face.toPx() }
        val maxX = with(density) { maxWidth.toPx() } - facePx
        val maxY = with(density) { maxHeight.toPx() } - facePx
        val tuck = facePx * 0.42f
        val margin = with(density) { 10.dp.toPx() }

        var onRight by remember(side) { mutableStateOf(side == com.ajstudio.pomodecklauncher.domain.Side.RIGHT) }
        var y by remember { mutableFloatStateOf(maxY * 0.58f) }
        var dragX by remember { mutableStateOf<Float?>(null) }
        val showing = say != null

        // Pomo slides out of the edge to talk, and tucks back in when done.
        val peek by animateFloatAsState(if (showing) 1f else 0f, spring(0.6f, Spring.StiffnessLow), label = "peek")
        val edgeX = if (onRight) (maxX + tuck) - peek * (tuck + margin) else -tuck + peek * (tuck + margin)
        val x = dragX ?: edgeX

        // A small hop each time a new line arrives.
        val hop = remember { Animatable(1f) }
        LaunchedEffect(say?.at) {
            if (say != null) { hop.animateTo(1.14f, tween(110)); hop.animateTo(1f, spring(0.4f, Spring.StiffnessMedium)) }
        }

        // Tap anywhere else closes a bubble that is waiting for an answer.
        val needsAnswer = say != null && (say.buttons.isNotEmpty() || say.kind == Kind.PROMPT)
        if (needsAnswer) {
            Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null) { onDismiss() })
        }

        if (showing) {
            val maxBubble = with(density) { (maxWidth - face - 28.dp).toPx() }
            val bubbleW = minOf(maxBubble, with(density) { 290.dp.toPx() })
            var bubbleH by remember { mutableIntStateOf(0) }
            val faceCy = y + facePx / 2
            val top = (faceCy - bubbleH * 0.7f).coerceIn(0f, (with(density) { maxHeight.toPx() } - bubbleH).coerceAtLeast(0f))
            val left = if (onRight) x - bubbleW - margin else x + facePx + margin
            val tailY = (faceCy - top).coerceIn(28f, (bubbleH - 28f).coerceAtLeast(28f))

            val pop = remember { Animatable(0.6f) }
            LaunchedEffect(say?.at) { pop.snapTo(0.7f); pop.animateTo(1f, spring(0.55f, Spring.StiffnessMediumLow)) }

            Box(
                Modifier
                    .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .width(with(density) { bubbleW.toDp() })
                    .onSizeChanged { bubbleH = it.height }
                    .graphicsLayer {
                        scaleX = pop.value; scaleY = pop.value; alpha = ((pop.value - 0.6f) / 0.4f).coerceIn(0f, 1f)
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
                    if (say != null) SayInside(say, onAction)
                }
            }
        }

        // The face. The Rive view is an Android View that swallows touches, so a plain
        // Compose layer sits on top of it and takes the taps and drags.
        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .graphicsLayer { scaleX = hop.value; scaleY = hop.value }
                .shadow(10.dp, CircleShape)
                .border(2.dp, if (showing) Green.copy(alpha = 0.7f) else Separator, CircleShape),
        ) {
            PomoFace(mood = if (asking) Mood.TALK else say?.mood, size = face)
            Box(Modifier.size(face)
                .semantics {
                    contentDescription = "Pomo. Tap to search or ask, drag to move."
                    onClick { if (say != null) onDismiss() else onFaceTap(); true }
                }
                .pointerInput(say == null) {
                    detectTapGestures(onLongPress = { onFaceLong() }, onTap = { if (say != null) onDismiss() else onFaceTap() })
                }
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragStart = { dragX = x },
                        onDragEnd = { onRight = (dragX ?: x) > maxX / 2; dragX = null },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SayInside(say: Say, onAction: (SayAction) -> Unit) {
    // Words appear quickly, a few letters at a time, so Pomo reads as talking.
    var shown by remember(say.at, say.text) { mutableIntStateOf(0) }
    LaunchedEffect(say.at, say.text) {
        while (shown < say.text.length) { shown = (shown + 2).coerceAtMost(say.text.length); delay(16) }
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
private fun AskInside(onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }
    Text("What do you need?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BubbleText)
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp).background(Color.White, RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFFD3D7DD), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (text.isEmpty()) Text("Open an app, set a timer, ask...", fontSize = 14.sp, color = BubbleMuted)
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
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
        BubblePill("Quick note", false) { text = "note: " }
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
