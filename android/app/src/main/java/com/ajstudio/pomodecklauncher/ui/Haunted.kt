package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.domain.HauntTracker
import com.ajstudio.pomodecklauncher.home.RunAway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A haunted app. Tapping it makes the real icon run away from the finger: it runs 2 to 4 cells across the
 * home screen, hides for a moment, and runs back to its own spot (see home/RunAway.kt). The run is only a draw
 * offset: the grid, the saved order and Undo never change, and the touch area stays where the icon lives, so
 * three quick taps still open the app. Once opened it rests for a while: a tap then dims it briefly and Pomo
 * offers "Open anyway". Long-press always offers "Open now". Off when animations are off.
 *
 * [col], [row], [cols], [rows] place the icon in its page; [cellW] and [cellH] are one cell. With [col] below 0
 * (search) it takes a short run sideways instead.
 */
@Composable
fun HauntedTile(
    app: AppEntry, onTap: () -> HauntTracker.Result, onLongPress: () -> Unit, still: Boolean,
    col: Int = -1, row: Int = -1, cols: Int = 4, rows: Int = 4, cellW: Dp = 80.dp, cellH: Dp = 102.dp,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val argb = TextMain.toArgb()
    val icon by produceState<ImageBitmap?>(null, app.component) {
        value = withContext(Dispatchers.Default) { Apps.icon(context, app, argb) }
    }
    val dim = remember { Animatable(1f) }
    val tileSize = 56.dp
    // Idle: a still, slightly dimmed icon. Nothing runs by itself, so haunted apps cost no battery on the home screen.
    val idle = 0.82f

    // The run: time in ms along RunAway's path. Only read in the draw phase.
    val clock = remember { Animatable(0f) }
    var plan by remember { androidx.compose.runtime.mutableStateOf(RunAway.Plan(0f, 0f)) }
    fun run(tap: Offset) {
        if (still || clock.isRunning) return
        val half = with(density) { tileSize.toPx() } / 2f
        val fx = (tap.x - half) / with(density) { cellW.toPx() }
        val fy = (tap.y - half) / with(density) { cellH.toPx() }
        plan = RunAway.plan(col, row, cols, rows, fx, fy)
        scope.launch {
            clock.snapTo(0f)
            clock.animateTo(RunAway.TOTAL_MS.toFloat(), tween(RunAway.TOTAL_MS, easing = LinearEasing))
            clock.snapTo(0f)
        }
    }

    // Resting: it dims briefly and comes back. No movement.
    fun rest() = scope.launch {
        dim.animateTo(0.45f, tween(140)); dim.animateTo(1f, tween(420))
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 2.dp)) {
        // The touch area is this outer box and never moves; only the icon inside it is drawn displaced.
        Box(
            Modifier
                .size(tileSize)
                .semantics { contentDescription = "${app.label}, haunted. Long-press to open now." }
                .pointerInput(app.component) {
                    detectTapGestures(
                        onTap = { pos ->
                            when (onTap()) {
                                is HauntTracker.Result.Dodge -> run(pos)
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
                        val (cx, cy) = RunAway.at(plan, clock.value.toInt())
                        translationX = cx * cellW.toPx(); translationY = cy * cellH.toPx()
                        alpha = dim.value * if (clock.isRunning) 1f else idle
                    }
                    .size(tileSize)
                    .background(Surface2, RoundedCornerShape(18.dp))
                    .border(1.dp, Separator, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) { IconToGhost(icon, 0f) }
        }
        Spacer(Modifier.height(6.dp))
        Text(app.label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = TextMuted,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
