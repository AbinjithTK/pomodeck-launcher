package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.HomeState
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.domain.HauntTracker
import com.ajstudio.pomodecklauncher.domain.SayAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A normal home screen: clock and date, the app grid, the dock.
 * Pomo lives on the edge and talks in a speech bubble; there is no chat box on the page.
 */
@Composable
fun HomeScreen(
    state: HomeState,
    onLaunch: (AppEntry) -> Unit,
    onLongPress: (AppEntry) -> Unit,
    onTapHaunted: (AppEntry) -> HauntTracker.Result,
    onAction: (SayAction) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val still = reducedMotion()
    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp),
        ) {
            Clock()
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f).padding(top = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(state.apps, key = { it.component.flattenToString() }) { app ->
                    val pkg = app.component.packageName
                    if (pkg in state.haunted) {
                        HauntedTile(app, onTap = { onTapHaunted(app) }, onLongPress = { onLongPress(app) }, still = still)
                    } else {
                        AppTile(app, showLabel = true, ghost = pkg in state.ghosts, still = still,
                            onLongClick = { onLongPress(app) }) { onLaunch(app) }
                    }
                }
            }
            Dock(state.dock, onLaunch, onLongPress)
        }

        PomoLayer(
            say = state.say,
            asking = state.asking,
            onAction = onAction,
            onDismiss = onDismiss,
            onSubmit = onSubmit,
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(bottom = 104.dp),
        )
    }
}

@Composable
private fun Clock() {
    val now by produceState(Date()) {
        while (true) { value = Date(); delay(60_000 - System.currentTimeMillis() % 60_000) }
    }
    Column(Modifier.padding(start = 6.dp, top = 34.dp)) {
        Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(now), fontSize = 64.sp,
            fontWeight = FontWeight.Light, color = TextMain, letterSpacing = (-1.5).sp, lineHeight = 66.sp)
        Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now), fontSize = 15.sp,
            fontWeight = FontWeight.Medium, color = TextMuted)
    }
}

@Composable
private fun Dock(apps: List<AppEntry>, onLaunch: (AppEntry) -> Unit, onLongPress: (AppEntry) -> Unit) {
    if (apps.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp)
            .background(Surface1, RoundedCornerShape(30.dp))
            .border(1.dp, Separator, RoundedCornerShape(30.dp))
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        apps.forEach { AppTile(it, showLabel = false, tint = Green, still = true, onLongClick = { onLongPress(it) }) { onLaunch(it) } }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(
    app: AppEntry, showLabel: Boolean, tint: Color = TextMain, ghost: Boolean = false, still: Boolean,
    onLongClick: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val context = LocalContext.current
    val argb = tint.toArgb()
    val icon by produceState<ImageBitmap?>(null, app.component, argb) {
        value = withContext(Dispatchers.Default) { Apps.icon(context, app, argb) }
    }
    // Ghosts drift up and down a little and sit at low opacity. Reduced motion keeps them still.
    val drift = if (ghost && !still) {
        rememberInfiniteTransition(label = "ghost").animateFloat(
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
                .then(if (ghost) Modifier.border(1.5.dp, TextMuted, shape) else Modifier.background(Surface2, shape)),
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

@Composable
private fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(
            context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) == 0f
    }
}
