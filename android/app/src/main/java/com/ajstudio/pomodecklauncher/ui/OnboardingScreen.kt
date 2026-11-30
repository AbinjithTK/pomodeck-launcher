package com.ajstudio.pomodecklauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ajstudio.pomodecklauncher.HomeViewModel
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.domain.ObStep
import com.ajstudio.pomodecklauncher.domain.Onboarding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.ajstudio.pomodecklauncher.ui.Tokens.Motion
import com.ajstudio.pomodecklauncher.ui.Tokens.Space

private val StepTitles = mapOf(
    ObStep.HELLO to "Hello", ObStep.NAME to "Name", ObStep.HELP to "Help with", ObStep.LOOK to "Look", ObStep.APPS to "Home apps",
    ObStep.ANSWER to "Pomo answers", ObStep.HAUNT to "Haunt demo", ObStep.ASK to "Ask first", ObStep.HOME to "Your home",
)

/**
 * First-run setup, drawn over the home. Nothing here moves by itself: the person's taps, the dots and the real return from an
 * Android screen are the only things that change the screen. With animations off, screens cross-fade and nothing slides.
 */
@Composable
fun OnboardingScreen(vm: OnboardingViewModel, home: HomeViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val st by home.state.collectAsStateWithLifecycle()
    if (!ui.visible) return
    val reduced = reducedMotion()
    // Back steps down. On the first screen of a replay it leaves the intro, same as Use it as it is.
    BackHandler(enabled = Onboarding.prev(ui.step, ui.steps) != null || ui.replay) { if (!vm.back()) vm.useAsItIs() }
    androidx.compose.runtime.LaunchedEffect(st.all.size, ui.goalTaps) { vm.refreshSteps() }
    val ease = remember { CubicBezierEasing(0f, 0f, 0f, 1f) }
    val slide = with(LocalDensity.current) { 24.dp.roundToPx() }
    // The layer takes every touch, so nothing reaches the home underneath.
    Box(Modifier.fillMaxSize().background(Bg).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}.statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            ObDots(ui.step, ui.reached, ui.steps) { vm.jump(it) }
            AnimatedContent(
                targetState = ui.step, modifier = Modifier.weight(1f).fillMaxWidth(), label = "obstep",
                transitionSpec = {
                    if (reduced) fadeIn(tween(Motion.CARD_OUT)) togetherWith fadeOut(tween(Motion.CARD_OUT))
                    else (fadeIn(tween(Motion.CARD_IN, easing = ease)) + slideInVertically(tween(Motion.CARD_IN, easing = ease)) { slide }) togetherWith fadeOut(tween(Motion.CARD_OUT))
                },
            ) { step ->
                when (step) {
                    ObStep.HELLO -> HelloScreen(ui, st, vm)
                    ObStep.NAME -> NameScreen(ui, vm)
                    ObStep.HELP -> HelpScreen(ui, vm)
                    ObStep.LOOK -> LookScreen(ui, st, home, vm)
                    ObStep.APPS -> AppsScreen(ui, st, vm)
                    ObStep.ANSWER -> AnswerScreen(ui, vm)
                    ObStep.HAUNT -> HauntScreen(ui, st, vm, reduced)
                    ObStep.ASK -> AskScreen(ui, vm)
                    ObStep.HOME -> HomeDoneScreen(ui, st, vm, reduced)
                }
            }
        }
    }
}

/** The dots are the navigation. A dot is tappable up to the furthest screen reached; later ones only show state. */
@Composable
private fun ObDots(step: ObStep, reached: ObStep, steps: List<ObStep>, onJump: (ObStep) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.S3), horizontalArrangement = Arrangement.Center) {
        steps.forEachIndexed { i, s ->
            val can = Onboarding.canJump(s, reached, steps)
            val cur = s == step
            Box(
                Modifier.weight(1f).height(Tokens.MinTouch)
                    .semantics { contentDescription = "Step ${i + 1} of ${steps.size}, ${StepTitles[s]}" + if (cur) ", current" else "" }
                    .then(if (can) Modifier.clickable(role = Role.Button) { onJump(s) } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                val w = if (cur) 20.dp else 8.dp
                Box(
                    Modifier.size(w, 8.dp).clip(CircleShape)
                        .then(if (can || cur) Modifier.background(if (cur) Green else Green.copy(alpha = 0.55f)) else Modifier.border(1.dp, TextMuted.copy(alpha = 0.6f), CircleShape)),
                )
            }
        }
    }
}

/** One screen: a stage, a title, one body line, the controls and the one green button at the bottom. */
@Composable
internal fun ObPage(
    title: String, body: String?, button: String?, onButton: () -> Unit,
    ghost: Pair<String, () -> Unit>? = null, centered: Boolean = false, buttonEnabled: Boolean = true,
    imePad: Boolean = false, controls: @Composable () -> Unit = {}, stage: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxSize().then(if (imePad) Modifier.imePadding() else Modifier).padding(horizontal = Space.S4)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
            stage()
            Spacer(Modifier.height(Space.S4))
            Text(title, fontFamily = Serif, fontSize = Tokens.Type.TITLE.sp.sp, color = TextMain, textAlign = if (centered) TextAlign.Center else TextAlign.Start, maxLines = 3)
            if (body != null) {
                Spacer(Modifier.height(Space.S2))
                Text(body, fontSize = Tokens.Type.BODY.sp.sp, color = TextMuted, textAlign = if (centered) TextAlign.Center else TextAlign.Start, lineHeight = 20.sp)
            }
            Spacer(Modifier.height(Space.S4))
            controls()
            Spacer(Modifier.height(Space.S4))
        }
        if (button != null) ObButton(button, buttonEnabled, onButton)
        if (ghost != null) {
            Box(Modifier.fillMaxWidth().height(Tokens.MinTouch).clickable(role = Role.Button, onClick = ghost.second), contentAlignment = Alignment.Center) {
                Text(ghost.first, fontSize = Tokens.Type.LABEL.sp.sp, color = TextMuted)
            }
        }
        Spacer(Modifier.height(Space.S5))
    }
}

@Composable
internal fun ObButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    val k by animateFloatAsState(if (down) 0.98f else 1f, tween(Motion.PRESS), label = "press")
    Box(
        Modifier.fillMaxWidth().height(52.dp).scale(k).clip(RoundedCornerShape(Tokens.Radius.XL))
            .background(if (enabled) Green else Surface2)
            .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium, color = if (enabled) Bg else TextMuted) }
}

/** Pomo's face with the line he is saying. [chip] says who wrote the line ("on phone", "cloud"); a plain line has none. */
@Composable
internal fun PomoStage(mood: com.ajstudio.pomodecklauncher.domain.Mood, line: String?, chip: String?, busy: Boolean = false, face: Dp = 88.dp) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.S3)) {
        PomoFace(mood = mood, size = face, asking = busy, live = true)
        if (busy || line != null) Column(Modifier.weight(1f).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface1).border(1.dp, Separator, RoundedCornerShape(Tokens.Radius.L)).padding(Space.S3)) {
            Text(
                if (busy) "..." else line.orEmpty(), fontSize = Tokens.Type.BODY.sp.sp, color = TextMain, lineHeight = 20.sp,
                modifier = Modifier.semantics { contentDescription = line ?: "" },
            )
            if (chip != null && !busy) SourceChip(chip)
        }
    }
}

@Composable
internal fun SourceChip(chip: String) {
    val c = if (chip == "cloud") Color(0xFF3C82E6) else Green
    Text(
        chip, fontSize = Tokens.Type.CAPTION.sp.sp, color = c, fontFamily = Mono,
        modifier = Modifier.padding(top = Space.S2).clip(RoundedCornerShape(50)).border(1.dp, c.copy(alpha = 0.5f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
internal fun ObIcon(app: AppEntry, size: Dp, original: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val argb = TextMain.toArgb()
    val icon by produceState<ImageBitmap?>(null, app.key, argb, original) {
        value = withContext(Dispatchers.Default) { runCatching { Apps.icon(context, app, argb, original = original) }.getOrNull() }
    }
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(Surface2), contentAlignment = Alignment.Center) {
        icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(size * 0.7f)) }
    }
}

@Composable
internal fun ObChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(Tokens.MinTouch).clip(RoundedCornerShape(50)).background(if (on) Green.copy(alpha = 0.10f) else Surface2)
            .border(if (on) 2.dp else 1.dp, if (on) Green else Separator, RoundedCornerShape(50))
            .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = Space.S4),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = Tokens.Type.LABEL.sp.sp, color = if (on) Green else TextMain) }
}

@Composable
internal fun CheckDot(on: Boolean, size: Dp = 22.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(if (on) Green else Color.Transparent).border(1.5.dp, if (on) Green else TextMuted, CircleShape), contentAlignment = Alignment.Center) {
        if (on) Text("\u2713", color = Bg, fontSize = (size.value * 0.6f).sp, fontWeight = FontWeight.Bold)
    }
}
