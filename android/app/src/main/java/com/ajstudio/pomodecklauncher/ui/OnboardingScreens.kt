package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.HomeState
import com.ajstudio.pomodecklauncher.HomeViewModel
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.domain.CheckItem
import com.ajstudio.pomodecklauncher.domain.HauntChase
import com.ajstudio.pomodecklauncher.domain.IconStyle
import com.ajstudio.pomodecklauncher.domain.Mood
import com.ajstudio.pomodecklauncher.domain.Onboarding
import com.ajstudio.pomodecklauncher.domain.OnboardingCopy
import com.ajstudio.pomodecklauncher.domain.Primer
import com.ajstudio.pomodecklauncher.domain.Side
import com.ajstudio.pomodecklauncher.ui.Tokens.Motion
import com.ajstudio.pomodecklauncher.ui.Tokens.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val Decelerate = CubicBezierEasing(0f, 0f, 0f, 1f)

// ---------- 1 Hello ----------

@Composable
internal fun HelloScreen(ui: ObUi, st: HomeState, vm: OnboardingViewModel) {
    ObPage(
        title = OnboardingCopy.HELLO_TITLE, body = OnboardingCopy.HELLO_BODY, button = OnboardingCopy.HELLO_BUTTON, onButton = vm::cont,
        ghost = OnboardingCopy.HELLO_SKIP to vm::useAsItIs, centered = true,
        stage = {
            PomoStage(Mood.CALM, OnboardingCopy.HELLO_BUBBLE, null, face = 72.dp)
            Spacer(Modifier.height(Space.S4))
            // Landscape has no room for the picture above the title, so it is left out there.
            if (androidx.compose.ui.platform.LocalConfiguration.current.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                MiniHome(st.apps.ifEmpty { st.all }, st.look.columns, st.look.icons == IconStyle.ORIGINAL, st.look.side)
        },
    )
}

/** A small picture of the real home: the clock, two rows of the person's own apps, and Pomo on his side. */
@Composable
internal fun MiniHome(apps: List<AppEntry>, cols: Int, original: Boolean, side: Side) {
    val time = remember { java.time.LocalTime.now().let { "%d:%02d".format(it.hour, it.minute) } }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface1).border(1.dp, Separator, RoundedCornerShape(Tokens.Radius.L)).padding(Space.S3)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(time, fontFamily = Serif, fontSize = 30.sp, color = TextMain)
            Spacer(Modifier.height(Space.S2))
            apps.filter { it.work == null }.take(cols * 2).chunked(cols).forEach { row ->
                Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(Space.S3)) { row.forEach { ObIcon(it, 38.dp, original) } }
            }
            Spacer(Modifier.height(36.dp))
        }
        Box(Modifier.align(if (side == Side.RIGHT) Alignment.BottomEnd else Alignment.BottomStart)) { PomoFace(Mood.CALM, 40.dp, live = true) }
    }
}

// ---------- 2 Name ----------

@Composable
internal fun NameScreen(ui: ObUi, vm: OnboardingViewModel) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }
    val shown = ui.bubble ?: "Hi, I'm ${ui.name}."
    ObPage(
        title = OnboardingCopy.NAME_TITLE, body = OnboardingCopy.NAME_BODY, button = if (ui.nameReacted) "Next" else "Continue", onButton = vm::cont, imePad = true,
        stage = { PomoStage(if (ui.bubble != null) Mood.HAPPY else Mood.CALM, shown, ui.bubbleChip, ui.bubbleBusy) },
        controls = {
            BasicTextField(
                value = ui.nameText, onValueChange = vm::setNameText, singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = TextMain, fontSize = 16.sp, fontFamily = Sans),
                cursorBrush = SolidColor(Green),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.cont() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth().height(Tokens.MinTouch).clip(RoundedCornerShape(Tokens.Radius.M)).background(Surface2).padding(horizontal = Space.S4), contentAlignment = Alignment.CenterStart) {
                        if (ui.nameText.isEmpty()) Text("Pomo", fontSize = 16.sp, color = TextMuted)
                        inner()
                    }
                },
            )
            Text(OnboardingCopy.NAME_NOTE, fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted, modifier = Modifier.padding(top = Space.S2))
            Row(Modifier.padding(top = Space.S3), horizontalArrangement = Arrangement.spacedBy(Space.S2)) {
                OnboardingCopy.NAME_CHIPS.forEach { n -> ObChip(n, ui.nameText == n && n != "Pomo" || (n == "Pomo" && ui.nameText.isEmpty())) { vm.setNameText(if (n == "Pomo") "" else n) } }
            }
        },
    )
}

// ---------- 3 Help with ----------

@Composable
internal fun HelpScreen(ui: ObUi, vm: OnboardingViewModel) {
    ObPage(
        title = OnboardingCopy.HELP_TITLE, body = OnboardingCopy.HELP_BODY, button = "Continue", onButton = vm::cont,
        stage = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { PomoFace(ui.mood, 84.dp, live = true) } },
        controls = {
            OnboardingCopy.GOALS.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = Space.S2), horizontalArrangement = Arrangement.spacedBy(Space.S2)) {
                    pair.forEach { g ->
                        val on = g.id in ui.goalTaps
                        Column(
                            Modifier.weight(1f).heightIn(min = 96.dp).clip(RoundedCornerShape(Tokens.Radius.L))
                                .background(if (on) Green.copy(alpha = 0.10f) else Surface2)
                                .border(if (on) 2.dp else 1.dp, if (on) Green else Separator, RoundedCornerShape(Tokens.Radius.L))
                                .semantics { selected = on }
                                .clickable(role = Role.Checkbox) { vm.toggleGoal(g.id) }.padding(Space.S3),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(g.label, fontSize = Tokens.Type.LABEL.sp.sp, fontWeight = FontWeight.Medium, color = TextMain, modifier = Modifier.weight(1f))
                                if (on) CheckDot(true, 20.dp)
                            }
                            Text(g.sub, fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted, modifier = Modifier.padding(top = Space.S1))
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        },
    )
}

// ---------- 4 Look ----------

@Composable
internal fun LookScreen(ui: ObUi, st: HomeState, home: HomeViewModel, vm: OnboardingViewModel) {
    val look = st.look
    ObPage(
        title = OnboardingCopy.LOOK_TITLE, body = OnboardingCopy.LOOK_BODY, button = "Continue", onButton = vm::cont,
        stage = {
            if (ui.goalLine != null) { PomoStage(Mood.CALM, ui.goalLine, ui.goalChip, face = 56.dp); Spacer(Modifier.height(Space.S3)) }
            MiniHome(st.apps.ifEmpty { st.all }, look.columns, look.icons == IconStyle.ORIGINAL, look.side)
        },
        controls = {
            LookRow("Icons") {
                ObChip("One colour", look.icons == IconStyle.ONE_COLOUR) { home.setLook(look.copy(icons = IconStyle.ONE_COLOUR)) }
                ObChip("Original", look.icons == IconStyle.ORIGINAL) { home.setLook(look.copy(icons = IconStyle.ORIGINAL)) }
            }
            Text(OnboardingCopy.LOOK_ICONS_NOTE, fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted, modifier = Modifier.padding(bottom = Space.S3))
            LookRow("Columns") {
                ObChip("4", look.columns == 4) { home.setLook(look.copy(columns = 4)) }
                ObChip("5", look.columns == 5) { home.setLook(look.copy(columns = 5)) }
            }
            LookRow("Pomo on the") {
                ObChip("Right", look.side == Side.RIGHT) { home.setLook(look.copy(side = Side.RIGHT)) }
                ObChip("Left", look.side == Side.LEFT) { home.setLook(look.copy(side = Side.LEFT)) }
            }
        },
    )
}

@Composable
private fun LookRow(label: String, chips: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = Space.S2), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = Tokens.Type.BODY.sp.sp, color = TextMain, modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.S2)) { chips() }
    }
}

// ---------- 5 Home apps ----------

@Composable
internal fun AppsScreen(ui: ObUi, st: HomeState, vm: OnboardingViewModel) {
    val favs = ui.favs.orEmpty()
    val dock = st.dock.map { it.component.packageName }.toSet()
    val apps = st.all.filter { it.work == null }
    Column(Modifier.fillMaxSize().padding(horizontal = Space.S4)) {
        Spacer(Modifier.height(Space.S4))
        Text(OnboardingCopy.APPS_TITLE, fontFamily = Serif, fontSize = Tokens.Type.TITLE.sp.sp, color = TextMain, maxLines = 2)
        Text(OnboardingCopy.APPS_BODY, fontSize = Tokens.Type.BODY.sp.sp, color = TextMuted, modifier = Modifier.padding(top = Space.S2), lineHeight = 20.sp)
        Row(Modifier.fillMaxWidth().height(Tokens.MinTouch), verticalAlignment = Alignment.CenterVertically) {
            Text("${favs.size} on home", fontSize = Tokens.Type.LABEL.sp.sp, color = Green, modifier = Modifier.weight(1f))
            Box(Modifier.height(Tokens.MinTouch).clickable(role = Role.Button, onClick = vm::clearApps).padding(horizontal = Space.S2), contentAlignment = Alignment.Center) {
                Text("Clear all", fontSize = Tokens.Type.LABEL.sp.sp, color = TextMuted)
            }
        }
        if (apps.isEmpty()) {
            Text(OnboardingCopy.APPS_FAILED, fontSize = Tokens.Type.BODY.sp.sp, color = TextMuted, modifier = Modifier.weight(1f).padding(top = Space.S4))
        } else {
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.S2), horizontalArrangement = Arrangement.spacedBy(Space.S2)) {
                items(apps, key = { it.key }) { a ->
                    val pkg = a.component.packageName
                    val locked = pkg in dock
                    val on = pkg in favs || locked
                    Column(
                        Modifier.clip(RoundedCornerShape(Tokens.Radius.M)).background(if (on) Green.copy(alpha = 0.10f) else Color.Transparent)
                            .border(if (on) 2.dp else 0.dp, if (on) Green else Color.Transparent, RoundedCornerShape(Tokens.Radius.M))
                            .semantics { selected = on; contentDescription = a.label + if (locked) ", in the dock" else "" }
                            .clickable(role = Role.Checkbox) { vm.toggleApp(pkg) }.padding(vertical = Space.S2),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box { ObIcon(a, 48.dp, st.look.icons == IconStyle.ORIGINAL); if (on) Box(Modifier.align(Alignment.TopEnd)) { CheckDot(true, 18.dp) } }
                        TileLabel(a.label)
                    }
                }
            }
        }
        Text(ui.favNote.orEmpty(), fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted, modifier = Modifier.padding(vertical = Space.S1))
        ObButton("Continue") { vm.cont() }
        Spacer(Modifier.height(Space.S5))
    }
}

// ---------- 6 Pomo answers ----------

@Composable
internal fun AnswerScreen(ui: ObUi, vm: OnboardingViewModel) {
    val a = ui.answer
    ObPage(
        title = OnboardingCopy.ANSWER_TITLE, body = OnboardingCopy.ANSWER_BODY, button = "Continue", onButton = vm::cont,
        stage = {
            when {
                a.consentFor != null -> PomoStage(Mood.CALM, OnboardingCopy.ASK_CLOUD, null)
                else -> PomoStage(if (a.text != null) Mood.HAPPY else Mood.CALM, a.text, a.chip, a.busy)
            }
        },
        controls = {
            val consent = a.consentFor
            if (consent != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.S2)) {
                    Box(Modifier.weight(1f)) { ObButton(OnboardingCopy.ASK_SEND) { vm.sendOnce(consent) } }
                    Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(Tokens.Radius.XL)).background(Surface2).clickable(role = Role.Button) { vm.keepHere(consent) }, contentAlignment = Alignment.Center) {
                        Text(OnboardingCopy.ASK_KEEP, fontSize = Tokens.Type.LABEL.sp.sp, color = TextMain)
                    }
                }
            } else {
                OnboardingCopy.chipsFor(ui.goalTaps).forEach { c ->
                    Box(
                        Modifier.fillMaxWidth().padding(bottom = Space.S2).height(Tokens.MinTouch).clip(RoundedCornerShape(50)).background(Surface2)
                            .border(1.dp, Separator, RoundedCornerShape(50)).clickable(enabled = !a.busy, role = Role.Button) { vm.ask(c) }.padding(horizontal = Space.S4),
                        contentAlignment = Alignment.CenterStart,
                    ) { Text(c.text, fontSize = Tokens.Type.LABEL.sp.sp, color = TextMain) }
                }
            }
        },
    )
}

// ---------- 7 Haunt demo ----------

@Composable
internal fun HauntScreen(ui: ObUi, st: HomeState, vm: OnboardingViewModel, reduced: Boolean) {
    val mine = ui.favs.orEmpty().mapNotNull { p -> st.all.firstOrNull { it.component.packageName == p && it.work == null } }
    val icons = (mine + st.all.filter { it.work == null && it !in mine }).take(6)
    ObPage(
        title = OnboardingCopy.HAUNT_TITLE, body = if (ui.chased) OnboardingCopy.HAUNT_AFTER else OnboardingCopy.HAUNT_BODY, button = "Continue", onButton = vm::cont,
        stage = {
            if (ui.hauntLine != null) { PomoStage(Mood.SPOOKY, ui.hauntLine, ui.bubbleChip, face = 56.dp); Spacer(Modifier.height(Space.S3)) }
            ChaseStage(icons, st.look.icons == IconStyle.ORIGINAL, reduced, vm::chased)
        },
    )
}

/**
 * Six real icons, one ringed. Touch near the ringed one and it runs from the finger, shoving up to three neighbours a little,
 * and hides until the finger lifts, then returns. Offsets are drawn only: the grid order is never touched.
 */
@Composable
private fun ChaseStage(icons: List<AppEntry>, original: Boolean, reduced: Boolean, onChased: () -> Unit) {
    val hapt = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val run = remember { Animatable(0f) }
    val shove = remember { Animatable(0f) }
    var offs by remember { mutableStateOf<Map<Int, HauntChase.P>>(emptyMap()) }
    var dim by remember { mutableStateOf(false) }
    var openNote by remember { mutableStateOf(false) }
    val taps = remember { ArrayList<Long>() }
    val ringed = 1
    BoxWithConstraints(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface1).border(1.dp, Separator, RoundedCornerShape(Tokens.Radius.L))) {
        val d = LocalDensity.current
        val w = with(d) { maxWidth.toPx() }; val h = with(d) { maxHeight.toPx() }
        val iconPx = with(d) { 56.dp.toPx() }
        val centres = remember(w, h, icons.size) {
            icons.indices.map { i -> HauntChase.P(w / 6f * (1 + 2 * (i % 3)), h / 4f * (1 + 2 * (i / 3))) }
        }
        Box(
            Modifier.fillMaxSize().pointerInput(centres) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val now = System.currentTimeMillis()
                    taps.removeAll { now - it > 1500 }; taps.add(now)
                    openNote = taps.size >= 3
                    val r = HauntChase.run(centres, ringed, HauntChase.P(down.position.x, down.position.y), iconPx, w, h)
                    if (r.isNotEmpty()) {
                        onChased()
                        if (reduced) scope.launch { dim = true; delay(Motion.PAUSE_IN.toLong()); dim = false }
                        else {
                            offs = r
                            scope.launch { run.snapTo(run.value); run.animateTo(1f, tween(320, easing = Decelerate)); hapt.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            scope.launch { shove.snapTo(0f); shove.animateTo(1f, tween(120)); shove.animateTo(0f, tween(450, easing = Decelerate)) }
                        }
                    }
                    waitForUpOrCancellation()
                    // A quick tap lifts before the run has moved at all, so the return is keyed on the chase, not on run.value.
                    if (!reduced && r.isNotEmpty()) scope.launch { run.animateTo(0f, tween(1400, easing = Decelerate)) }
                }
            },
        ) {
            icons.forEachIndexed { i, a ->
                val c = centres[i]
                val o = offs[i]
                val k = if (i == ringed) run.value else shove.value
                val ox = (o?.x ?: 0f) * k; val oy = (o?.y ?: 0f) * k
                Box(
                    Modifier.offset { IntOffset((c.x - iconPx / 2 + ox).roundToInt(), (c.y - iconPx / 2 + oy).roundToInt()) }.size(56.dp)
                        .alpha(if (i == ringed && dim) 0.4f else 1f)
                        .then(if (i == ringed) Modifier.border(1.5.dp, TextMuted, RoundedCornerShape(18.dp)) else Modifier),
                ) { ObIcon(a, 56.dp, original) }
            }
        }
        if (openNote) Text(OnboardingCopy.HAUNT_OPEN, fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Space.S2))
    }
}

// ---------- 8 Ask first ----------

@Composable
internal fun AskScreen(ui: ObUi, vm: OnboardingViewModel) {
    val p = ui.primers.getOrNull(ui.primerIdx)
    if (p == null) { Box(Modifier.fillMaxSize()); return }
    val c = OnboardingCopy.primer(p)
    ObPage(
        title = c.title, body = c.body, button = c.button, onButton = { vm.primerAction(p) }, ghost = OnboardingCopy.NOT_NOW to { vm.primerNotNow(p) },
        stage = {
            Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface1).border(1.dp, Separator, RoundedCornerShape(Tokens.Radius.L)), contentAlignment = Alignment.Center) {
                PrimerPreview(p, c.preview)
                if (ui.primerOk) Box(Modifier.align(Alignment.TopEnd).padding(Space.S3)) { CheckDot(true, 28.dp) }
            }
        },
    )
}

@Composable
private fun PrimerPreview(p: Primer, label: String) {
    when (p) {
        Primer.HOME -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("9:41", fontFamily = Serif, fontSize = 28.sp, color = TextMain)
            Spacer(Modifier.height(Space.S3))
            Row(Modifier.clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface2).padding(Space.S2), horizontalArrangement = Arrangement.spacedBy(Space.S2)) {
                repeat(4) { Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(if (it == 0) Green else Separator)) }
            }
        }
        Primer.USAGE -> Column(Modifier.padding(Space.S4), verticalArrangement = Arrangement.spacedBy(Space.S2)) {
            listOf(0.8f, 0.5f, 0.3f).forEach { f -> Box(Modifier.fillMaxWidth(f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Green.copy(alpha = 0.7f))) }
            Text(label, fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted)
        }
        Primer.OVERLAY -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.S3)) {
            PomoFace(Mood.CALM, 56.dp, live = false)
            Text("Ask me", fontSize = Tokens.Type.BODY.sp.sp, color = TextMain, modifier = Modifier.clip(RoundedCornerShape(Tokens.Radius.M)).background(Surface2).padding(Space.S3))
        }
        Primer.NOTIF -> Column(Modifier.fillMaxWidth().padding(Space.S4).clip(RoundedCornerShape(Tokens.Radius.M)).background(Surface2).padding(Space.S3)) {
            Text("Pomo", fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted)
            Text(label, fontSize = Tokens.Type.BODY.sp.sp, color = TextMain)
        }
        Primer.MIC -> Row(Modifier.fillMaxWidth().padding(Space.S4).height(48.dp).clip(RoundedCornerShape(50)).background(Surface2).padding(start = Space.S4, end = Space.S2), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = Tokens.Type.BODY.sp.sp, color = TextMuted, modifier = Modifier.weight(1f))
            Box(Modifier.size(36.dp).clip(CircleShape).background(Green), contentAlignment = Alignment.Center) { Box(Modifier.size(10.dp, 16.dp).clip(RoundedCornerShape(5.dp)).background(Bg)) }
        }
    }
}

// ---------- 9 Your home ----------

@Composable
internal fun HomeDoneScreen(ui: ObUi, st: HomeState, vm: OnboardingViewModel, reduced: Boolean) {
    val hop = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val rise = remember { Animatable(if (reduced) 1f else 0f) }
    // The celebration: once, when the real work is finished and the favourites really changed. Never on a timer, never with animations off.
    LaunchedEffect(ui.homeReady) {
        if (!ui.homeReady || reduced || !ui.homeChanged) { rise.snapTo(1f); return@LaunchedEffect }
        launch { hop.animateTo(1f, tween(Motion.CARD_IN, easing = Decelerate)); hop.animateTo(0f, tween(Motion.CARD_IN, easing = Decelerate)) }
        launch { glow.animateTo(1f, tween(Motion.CARD_IN)); glow.animateTo(0f, tween(Motion.PANEL_IN)) }
        rise.animateTo(1f, tween(Motion.CARD_IN, easing = Decelerate))
    }
    val show = st.apps.filter { it.work == null }.take(8)
    ObPage(
        title = if (ui.homeReady) "This is your home" else OnboardingCopy.HOME_SETTING_UP, body = null,
        button = OnboardingCopy.HOME_OPEN, buttonEnabled = ui.homeReady, onButton = vm::cont,
        stage = {
            if (!ui.homeReady) {
                Column(Modifier.fillMaxWidth().padding(top = Space.S4), verticalArrangement = Arrangement.spacedBy(Space.S3)) {
                    ui.rows.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.S3)) {
                            CheckDot(r.state == RowState.DONE, 22.dp)
                            Text(r.text, fontSize = Tokens.Type.BODY.sp.sp, color = if (r.state == RowState.PENDING) TextMuted else TextMain)
                            if (r.state == RowState.SKIPPED) Text("Skipped", fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted)
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth().graphicsLayer { translationY = -hop.value * 24.dp.toPx() }) { PomoStage(Mood.HAPPY, ui.homeLine, ui.homeChip, face = 72.dp) }
                Spacer(Modifier.height(Space.S4))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface1).border(1.dp, Separator, RoundedCornerShape(Tokens.Radius.L)).padding(Space.S4)) {
                    Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(Green.copy(alpha = 0.2f * glow.value), Color.Transparent))))
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        show.chunked(4).forEachIndexed { r, row ->
                            Row(Modifier.padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(Space.S3)) {
                                row.forEachIndexed { c, a ->
                                    val delayed = ((r * 4 + c) * Motion.CARD_STAGGER).coerceAtMost(200) / 250f
                                    val k = ((rise.value - delayed) / (1f - delayed)).coerceIn(0f, 1f)
                                    Box(Modifier.graphicsLayer { alpha = k; translationY = (1f - k) * 8.dp.toPx() }) { ObIcon(a, 48.dp, st.look.icons == IconStyle.ORIGINAL) }
                                }
                            }
                        }
                        if (show.isEmpty()) Text(OnboardingCopy.APPS_BODY, fontSize = Tokens.Type.BODY.sp.sp, color = TextMuted, textAlign = TextAlign.Center)
                    }
                }
            }
        },
    )
}

// ---------- the checklist on the real home ----------

/** Small card on the real home. Items tick from real state. Collapsed it is a one line pill. */
@Composable
fun ObChecklist(items: List<CheckItem>, onItem: (String) -> Unit, onHide: () -> Unit, modifier: Modifier = Modifier) {
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val done = items.count { it.done }
    Column(modifier.clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface1).border(1.dp, Separator, RoundedCornerShape(Tokens.Radius.L))) {
        Row(
            Modifier.fillMaxWidth().height(Tokens.MinTouch).clickable(role = Role.Button) { open = !open }.padding(horizontal = Space.S4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Setup $done of ${items.size}", fontSize = Tokens.Type.LABEL.sp.sp, color = TextMain, modifier = Modifier.weight(1f))
            Text(if (open) "Close" else "Open", fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted)
        }
        if (open) {
            items.forEach { it ->
                Row(Modifier.fillMaxWidth().height(Tokens.MinTouch).clickable(enabled = !it.done, role = Role.Button) { onItem(it.id) }.padding(horizontal = Space.S4), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.S3)) {
                    CheckDot(it.done, 20.dp)
                    Text(it.label, fontSize = Tokens.Type.BODY.sp.sp, color = if (it.done) TextMuted else TextMain)
                }
            }
            Box(Modifier.fillMaxWidth().height(Tokens.MinTouch).clickable(role = Role.Button, onClick = onHide), contentAlignment = Alignment.Center) {
                Text(OnboardingCopy.CHECK_HIDE, fontSize = Tokens.Type.CAPTION.sp.sp, color = TextMuted)
            }
        }
    }
}
