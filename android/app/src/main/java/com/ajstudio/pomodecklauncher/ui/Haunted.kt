package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.domain.HauntTracker
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * A haunted app. Tapping it makes the icon slip away from the finger (away from where you
 * touched), flicker like a ghost, and drift back. After two slips the next tap opens it.
 * Once opened it rests for a while: a tap then makes it shiver "no" and Pomo offers
 * "Open anyway". Every so often it twitches by itself. Long-press always offers "Open now".
 */
/* [col], [cols] and [cell] place the ghost hop (see home/GhostHop.kt); with [col] below 0 there is no hop.
 * [hopTick] changes each time home is shown, which starts one hop. */
@Composable
fun HauntedTile(
    app: AppEntry, onTap: () -> HauntTracker.Result, onLongPress: () -> Unit, still: Boolean,
    col: Int = -1, cols: Int = 4, cell: androidx.compose.ui.unit.Dp = 0.dp, hopTick: Long = 0L,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val argb = TextMain.toArgb()
    val icon by produceState<ImageBitmap?>(null, app.component) {
        value = withContext(Dispatchers.Default) { Apps.icon(context, app, argb) }
    }
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val flicker = remember { Animatable(1f) }
    val tilt = remember { Animatable(0f) }
    // Idle: a slow breathing shimmer, so haunted apps read as different at a glance.
    val idle by rememberInfiniteTransition(label = "haunt").animateFloat(
        0.62f, 0.9f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "breath",
    )
    val tileSize = 56.dp
    // The ghost copy: only this moves, so the grid, the saved order and taps are untouched.
    val hopT = remember { Animatable(0f) }
    var hopPlan by remember { androidx.compose.runtime.mutableStateOf(com.ajstudio.pomodecklauncher.home.GhostHop.Plan(0, 1)) }
    fun hop() {
        if (still || col < 0 || hopT.isRunning) return
        val p = com.ajstudio.pomodecklauncher.home.GhostHop.plan(col, cols)
        if (p.hops == 0) return
        hopPlan = p
        scope.launch {
            hopT.snapTo(0f)
            hopT.animateTo(p.durationMs.toFloat(), tween(p.durationMs, easing = androidx.compose.animation.core.LinearEasing))
            hopT.snapTo(0f)
        }
    }
    LaunchedEffect(hopTick) { if (hopTick != 0L) { delay(400); hop() } }

    // Now and then the icon twitches on its own, as if something is inside.
    if (!still) LaunchedEffect(app.component) {
        while (true) {
            delay(Random.nextLong(6_000, 14_000))
            if (offset.isRunning || tilt.isRunning) continue
            tilt.animateTo(7f, tween(70)); tilt.animateTo(-6f, tween(90)); tilt.animateTo(0f, spring(0.3f))
        }
    }

    fun dodge(tap: Offset, n: Int) = scope.launch {
        val c = with(density) { Offset(tileSize.toPx() / 2, tileSize.toPx() / 2) }
        var dir = c - tap
        val len = sqrt(dir.x * dir.x + dir.y * dir.y)
        dir = if (len < 4f) Offset(if (Random.nextBoolean()) 1f else -1f, -0.4f) else dir / len
        val dist = with(density) { (34 + 14 * n).dp.toPx() }
        launch { flicker.animateTo(0.15f, tween(90)); flicker.animateTo(0.85f, tween(140)); flicker.animateTo(0.3f, tween(90)); flicker.animateTo(1f, tween(220)) }
        launch { tilt.animateTo(if (dir.x > 0) 10f else -10f, tween(180)); tilt.animateTo(0f, spring(Spring.DampingRatioMediumBouncy)) }
        // Slips away and is back in about 600 ms, so three quick taps can still land on it.
        offset.animateTo(dir * dist, tween(160))
        delay(120)
        offset.animateTo(Offset.Zero, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium))
    }

    // Resting: a quick sideways "no" shiver, then it settles.
    fun shiver() = scope.launch {
        val px = with(density) { 7.dp.toPx() }
        launch { flicker.animateTo(0.45f, tween(120)); flicker.animateTo(1f, tween(400)) }
        repeat(3) { offset.animateTo(Offset(px, 0f), tween(45)); offset.animateTo(Offset(-px, 0f), tween(45)) }
        offset.animateTo(Offset.Zero, spring(0.5f))
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 2.dp)) {
        Box(contentAlignment = Alignment.Center) {
        // Drawn first and without any touch handling, so a tap during the hop reaches the real icon.
        if (hopT.isRunning) Box(
            Modifier.graphicsLayer {
                val (x, y, a) = com.ajstudio.pomodecklauncher.home.GhostHop.at(hopPlan, hopT.value.toInt())
                translationX = x * cell.toPx(); translationY = y * cell.toPx(); alpha = a
            }.size(tileSize).border(1.5.dp, TextMuted, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) { icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(30.dp)) } }
        Box(
            Modifier
                .graphicsLayer {
                    translationX = offset.value.x; translationY = offset.value.y
                    rotationZ = tilt.value
                    alpha = flicker.value * if (flicker.isRunning) 1f else idle
                }
                .size(tileSize)
                .background(Surface2, RoundedCornerShape(18.dp))
                .border(1.dp, Separator, RoundedCornerShape(18.dp))
                .pointerInput(app.component) {
                    detectTapGestures(
                        onTap = { pos ->
                            when (val r = onTap()) {
                                is HauntTracker.Result.Dodge -> { dodge(pos, r.n); hop() }
                                is HauntTracker.Result.Resting -> shiver()
                                HauntTracker.Result.Open -> Unit
                            }
                        },
                        onLongPress = { onLongPress() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            icon?.let { Image(it, contentDescription = "${app.label}, haunted. Long-press to open now.", modifier = Modifier.size(30.dp)) }
        }
        }
        Spacer(Modifier.height(6.dp))
        Text(app.label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = TextMuted,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
