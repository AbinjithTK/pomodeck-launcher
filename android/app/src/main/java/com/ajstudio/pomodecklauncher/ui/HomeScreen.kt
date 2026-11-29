package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.HomeState
import com.ajstudio.pomodecklauncher.actions.Plan
import com.ajstudio.pomodecklauncher.ai.AiReply
import com.ajstudio.pomodecklauncher.ai.Source
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.label
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Normal home-screen layout, top to bottom:
 * date and greeting, ask bar, Pomo card, app grid, dock (Phone, Messages, Camera, Browser).
 * The ask bar is at the top like a search widget, so the dock stays free for the essentials.
 */
@Composable
fun HomeScreen(
    state: HomeState,
    onLaunch: (AppEntry) -> Unit,
    onSubmit: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    ghosts: GhostActions,
    haunt: HauntActions,
) {
    var query by remember { mutableStateOf("") }
    var selectedGhost by remember { mutableStateOf<AppEntry?>(null) }
    var selectedApp by remember { mutableStateOf<AppEntry?>(null) }
    val askFocus = remember { FocusRequester() }
    val focus = LocalFocusManager.current

    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(18.dp))
            Text(today(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextMuted,
                modifier = Modifier.padding(horizontal = 4.dp))
            Text(greeting(), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = TextMain,
                modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(14.dp))

            AskBar(
                value = query,
                onChange = { query = it },
                placeholder = if (state.asking) "Pomo is thinking..." else "Ask Pomo or search apps",
                onSend = { onSubmit(query); query = ""; focus.clearFocus() },
                modifier = Modifier.focusRequester(askFocus),
            )
            Spacer(Modifier.height(10.dp))

            val ghost = selectedGhost
            val picked = selectedApp
            when {
                picked != null -> HauntCard(
                    app = picked, haunted = haunt.isHaunted(picked),
                    onHaunt = { haunt.setHaunted(picked, true); selectedApp = null },
                    onUnhaunt = { haunt.setHaunted(picked, false); selectedApp = null },
                    onOpenNow = { haunt.openNow(picked); selectedApp = null },
                    onCancel = { selectedApp = null },
                )
                ghost != null -> GhostCard(
                    line = ghosts.line(ghost),
                    onBringBack = { ghosts.bringBack(ghost); selectedGhost = null },
                    onLayToRest = { ghosts.layToRest(ghost); selectedGhost = null },
                    onLeave = { selectedGhost = null },
                )
                state.plan != null -> PlanCard(state.plan, onConfirm, onDismiss)
                state.answer != null -> PomoCard(state.answer, onDismiss)
                state.ghostOffer && query.isBlank() -> GhostOffer(ghosts.turnOn, ghosts.dismissOffer)
                state.insight != null && query.isBlank() -> InsightCard(
                    text = state.insight.text,
                    button = haunt.insightButton(state.insight),
                    onButton = { haunt.applyInsight(state.insight) },
                    onDismiss = haunt.dismissInsight,
                )
                state.pomoLine != null && query.isBlank() -> PomoCard(state.pomoLine, null)
            }

            val visible = if (query.isBlank()) state.apps
            else state.apps.filter { it.label.contains(query, ignoreCase = true) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f).padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(visible, key = { it.component.flattenToString() }) { app ->
                    val pkg = app.component.packageName
                    val isGhost = pkg in state.ghosts
                    if (pkg in state.haunted) {
                        HauntedTile(app, onTap = { haunt.tap(app) }, onLongPress = { selectedApp = app })
                    } else {
                        AppTile(
                            app, showLabel = true, ghost = isGhost,
                            onLongClick = { if (isGhost) selectedGhost = app else selectedApp = app },
                        ) { onLaunch(app) }
                    }
                }
            }

            Dock(state.dock, onLaunch)
        }

        PomoBubble(
            actions = listOf(
                PomoAction("Ask Pomo") { askFocus.requestFocus() },
                PomoAction("What's next?") { onSubmit("What should I do next for my goal?") },
                PomoAction("Quick note") { query = "note: "; askFocus.requestFocus() },
                PomoAction("5 min break") { onSubmit("set a break for 5 min") },
            ),
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(bottom = 110.dp),
        )
    }
}

@Composable
private fun AskBar(
    value: String, onChange: (String) -> Unit, placeholder: String,
    onSend: () -> Unit, modifier: Modifier,
) {
    Box(
        Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 15.dp),
    ) {
        if (value.isEmpty()) Text(placeholder, color = TextMuted, fontSize = 15.sp)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(Green),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PomoCard(reply: AiReply, onDismiss: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp))
            .then(if (onDismiss != null) Modifier.clickable(onClick = onDismiss) else Modifier)
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        PomoFace(40)
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pomo", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                Spacer(Modifier.size(8.dp))
                SourceChip(reply.source)
            }
            Spacer(Modifier.height(3.dp))
            Text(reply.error ?: reply.text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold,
                color = if (reply.error != null) TextMuted else TextMain,
                maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PlanCard(plan: Plan, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PomoFace(28)
            Spacer(Modifier.size(8.dp))
            SourceChip(Source.LOCAL)
        }
        Spacer(Modifier.height(8.dp))
        Text(plan.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = TextMain)
        if (plan.detail.isNotBlank()) {
            Text(plan.detail, fontSize = 13.sp, color = TextMuted, modifier = Modifier.padding(top = 3.dp))
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(plan.button, filled = true, onClick = onConfirm)
            Pill("Cancel", filled = false, onClick = onDismiss)
        }
    }
}

@Composable
private fun Pill(text: String, filled: Boolean, onClick: () -> Unit) {
    Text(
        text, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        color = if (filled) Bg else TextMain,
        modifier = Modifier
            .background(if (filled) Green else Surface2, RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    )
}

@Composable
fun PomoFace(sizeDp: Int) {
    Box(Modifier.size(sizeDp.dp).background(PomoRed, CircleShape), contentAlignment = Alignment.Center) {
        Text("P", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (sizeDp * 0.42f).sp)
    }
}

@Composable
private fun SourceChip(source: Source) {
    if (source == Source.NONE) return
    // On phone = PomoDeck green; cloud = PomoDeck long-round blue.
    val dot = if (source == Source.CLOUD) Color(0xFF3C82E6) else Green
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(dot, CircleShape))
        Spacer(Modifier.size(4.dp))
        Text(source.label(), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = TextMuted)
    }
}

@Composable
private fun Dock(apps: List<AppEntry>, onLaunch: (AppEntry) -> Unit) {
    if (apps.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp)
            .background(Surface1, RoundedCornerShape(30.dp))
            .border(1.dp, Separator, RoundedCornerShape(30.dp))
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        apps.forEach { AppTile(it, showLabel = false, tint = Green) { onLaunch(it) } }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(
    app: AppEntry, showLabel: Boolean, tint: Color = TextMain, ghost: Boolean = false,
    onLongClick: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val context = LocalContext.current
    val argb = tint.toArgb()
    val icon by produceState<ImageBitmap?>(null, app.component, argb) {
        value = withContext(Dispatchers.Default) { Apps.icon(context, app, argb) }
    }
    // Ghosts drift up and down a little and sit at low opacity. Reduced motion keeps them still.
    val drift = if (ghost && !reducedMotion()) {
        val t = rememberInfiniteTransition(label = "ghost")
        t.animateFloat(
            initialValue = -2f, targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "drift",
        ).value
    } else 0f
    Column(
        Modifier
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 2.dp)
            .graphicsLayer { translationY = drift * density; alpha = if (ghost) 0.38f else 1f },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val shape = RoundedCornerShape(18.dp)
        Box(
            Modifier.size(56.dp)
                .then(
                    if (ghost) Modifier.border(1.5.dp, TextMuted, shape)
                    else Modifier.background(Surface2, shape)
                ),
            contentAlignment = Alignment.Center,
        ) {
            icon?.let { Image(it, contentDescription = if (ghost) "${app.label}, ghost" else app.label, modifier = Modifier.size(30.dp)) }
        }
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(app.label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = TextMuted,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun today(): String = SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date())

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "good morning."
    in 12..16 -> "good afternoon."
    in 17..21 -> "good evening."
    else -> "good night."
}


class GhostActions(
    val line: (AppEntry) -> String,
    val bringBack: (AppEntry) -> Unit,
    val layToRest: (AppEntry) -> Unit,
    val turnOn: () -> Unit,
    val dismissOffer: () -> Unit,
)

@Composable
private fun GhostCard(line: String, onBringBack: () -> Unit, onLayToRest: () -> Unit, onLeave: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PomoFace(28)
            Spacer(Modifier.size(8.dp))
            SourceChip(Source.LOCAL)
        }
        Spacer(Modifier.height(8.dp))
        Text(line, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Bring back", filled = true, onClick = onBringBack)
            Pill("Lay to rest", filled = false, onClick = onLayToRest)
            Pill("Leave it", filled = false, onClick = onLeave)
        }
    }
}

@Composable
private fun GhostOffer(onTurnOn: () -> Unit, onNotNow: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PomoFace(28)
            Spacer(Modifier.size(8.dp))
            Text("Pomo", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = TextMuted)
        }
        Spacer(Modifier.height(8.dp))
        Text("Want apps you've stopped using to fade into ghosts?", fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold, color = TextMain)
        Text("I'd need Usage access. It stays on this phone.", fontSize = 13.sp, color = TextMuted,
            modifier = Modifier.padding(top = 3.dp))
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Turn on", filled = true, onClick = onTurnOn)
            Pill("Not now", filled = false, onClick = onNotNow)
        }
    }
}

@Composable
private fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) == 0f
    }
}
