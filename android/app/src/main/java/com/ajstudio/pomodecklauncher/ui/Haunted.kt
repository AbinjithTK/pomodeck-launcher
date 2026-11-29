package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.domain.HauntTracker
import com.ajstudio.pomodecklauncher.home.RunAway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The one run an app makes when it first goes to its ghost spot. Cells are on the page; [to] is where the tile sits. */
data class GhostTrip(val from: RunAway.Cell, val via: RunAway.Cell, val to: RunAway.Cell, val cellW: Dp, val cellH: Dp)

/**
 * A haunted app. With [avatar] on (the home grid) it is drawn as a small ghost that keeps the app's name; the
 * grid places it in its ghost spot and the neighbour in its real cell. When [trip] is set, the real icon first
 * runs past a few neighbours, turns into the ghost and settles in the spot (see home/RunAway.kt), once. With
 * animations off it simply appears as the ghost. With [avatar] off (All apps) the app keeps its icon and wears
 * a small ghost badge. The touch area is always the tile's own cell, so three quick taps still open the app,
 * and a long-press offers "Stop haunting" (through [onLongPress]). Nothing here changes the saved order.
 */
@Composable
fun HauntedTile(
    app: AppEntry, onTap: () -> HauntTracker.Result, onLongPress: () -> Unit, still: Boolean,
    avatar: Boolean = false, original: Boolean = false, trip: GhostTrip? = null, onRan: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val argb = TextMain.toArgb()
    val icon by produceState<ImageBitmap?>(null, app.component, argb, original) {
        value = withContext(Dispatchers.Default) { Apps.icon(context, app, argb, original = original) }
    }
    val dim = remember { Animatable(1f) }
    val bump = remember { Animatable(1f) }
    val clock = remember { Animatable(RunAway.RUN_MS.toFloat()) }
    var started by remember { mutableStateOf(false) }

    LaunchedEffect(trip) {
        if (trip == null) return@LaunchedEffect
        if (!still) {
            started = true
            clock.snapTo(0f)
            clock.animateTo(RunAway.RUN_MS.toFloat(), tween(RunAway.RUN_MS, easing = LinearEasing))
            started = false
        }
        onRan()
    }
    val running = trip != null && !still
    val ms = if (running) (if (started) clock.value.toInt() else 0) else RunAway.RUN_MS
    val g = if (!avatar) 0f else if (running) RunAway.morph(ms) else 1f

    // Tapping answers with a small hop, so a tap is always seen (also in All apps). Nothing travels.
    fun hop() = scope.launch {
        if (still) return@launch
        bump.animateTo(0.88f, tween(80)); bump.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
    }
    fun rest() = scope.launch { dim.animateTo(0.45f, tween(140)); dim.animateTo(1f, tween(420)) }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 2.dp)) {
        Box(
            Modifier
                .size(PlateSize)
                .semantics { contentDescription = "${app.label}, haunted. Long-press for Stop haunting or Open now." }
                .pointerInput(app.component) {
                    detectTapGestures(
                        onTap = {
                            when (onTap()) {
                                is HauntTracker.Result.Dodge -> hop()
                                is HauntTracker.Result.Resting -> rest()
                                HauntTracker.Result.Open -> Unit
                            }
                        },
                        onLongPress = { onLongPress() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .graphicsLayer {
                        if (trip != null && running) {
                            val (cx, cy) = RunAway.at(trip.from, trip.via, trip.to, ms)
                            translationX = cx * trip.cellW.toPx(); translationY = cy * trip.cellH.toPx()
                        }
                        scaleX = bump.value; scaleY = bump.value; alpha = dim.value
                    }
                    .size(PlateSize)
                    .background(Surface2.copy(alpha = 1f - g), RoundedCornerShape(PlateRadius))
                    .border(1.dp, Separator.copy(alpha = 1f - g), RoundedCornerShape(PlateRadius)),
                contentAlignment = Alignment.Center,
            ) {
                IconToGhost(icon, g, iconSize = 34.dp, box = PlateSize, original = original)
                if (!avatar) GhostSprite(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(22.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        TileLabel(app.label)
    }
}


/** Words Pomo says about haunting. */
object HauntCopy {
    fun on(label: String) = "$label is haunted now. Tap it and see. The ghost moves after the first tap, so aim again. Long-press opens it straight away."
}
