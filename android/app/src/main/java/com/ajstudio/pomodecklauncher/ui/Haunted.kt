package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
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
import androidx.lifecycle.repeatOnLifecycle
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

private const val DART_OUT_MS = 170
private const val DART_BACK_MS = 750

/**
 * A haunted app. Tapping it makes the icon dart away from the finger, then drift back to its own spot.
 * The dart is only a visual offset: the grid, the saved order and Undo never change, and the touch area
 * stays where the icon lives, so three quick taps still open the app. Once opened it rests for a while:
 * a tap then makes it shiver "no" and Pomo offers "Open anyway". Long-press always offers "Open now".
 * Off when animations are off.
 */
@Composable
fun HauntedTile(
    app: AppEntry, onTap: () -> HauntTracker.Result, onLongPress: () -> Unit, still: Boolean,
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
    // Idle: a still, slightly dimmed icon. No endless animation, so haunted apps cost no battery on the home screen.
    val idle = 0.82f
    val tileSize = 56.dp
    // One smooth dart away from the finger (ease out), then a calm return. Only a draw offset on the icon.
    fun dart(pos: Offset) = scope.launch {
        if (still) return@launch
        val c = Offset(with(density) { tileSize.toPx() } / 2f, with(density) { tileSize.toPx() } / 2f)
        var d = c - pos
        if (d.getDistance() < 4f) d = Offset(-1f, -1f) // a tap dead centre: up and left
        val to = d / d.getDistance() * with(density) { 36.dp.toPx() }
        offset.stop()
        offset.animateTo(to, tween(DART_OUT_MS, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
        offset.animateTo(Offset.Zero, tween(DART_BACK_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }

    // Now and then the icon twitches on its own, as if something is inside. Only while the launcher is on screen.
    if (!still) {
        val life = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(app.component) {
            life.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                while (true) {
                    delay(Random.nextLong(6_000, 14_000))
                    if (offset.isRunning || tilt.isRunning) continue
                    tilt.animateTo(4f, tween(90)); tilt.animateTo(-3f, tween(110)); tilt.animateTo(0f, spring(0.5f))
                }
            }
        }
    }

    // Resting: a quick sideways "no" shiver, then it settles.
    fun shiver() = scope.launch {
        val px = with(density) { 7.dp.toPx() }
        launch { flicker.animateTo(0.45f, tween(120)); flicker.animateTo(1f, tween(400)) }
        repeat(3) { offset.animateTo(Offset(px, 0f), tween(45)); offset.animateTo(Offset(-px, 0f), tween(45)) }
        offset.animateTo(Offset.Zero, spring(0.5f))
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
                                is HauntTracker.Result.Dodge -> dart(pos)
                                is HauntTracker.Result.Resting -> shiver()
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
                        translationX = offset.value.x; translationY = offset.value.y
                        rotationZ = tilt.value
                        alpha = flicker.value * if (flicker.isRunning) 1f else idle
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
