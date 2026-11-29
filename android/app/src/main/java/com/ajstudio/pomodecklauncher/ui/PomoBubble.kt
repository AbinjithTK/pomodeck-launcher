package com.ajstudio.pomodecklauncher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.onClick
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

data class PomoAction(val label: String, val onClick: () -> Unit)

/**
 * Pomo as a floating assistant button, like AssistiveTouch: drag it anywhere, it snaps to
 * the nearest edge, tap it to open a small menu of shortcuts.
 * This version lives on the launcher's own screen. A system-wide overlay over other apps
 * needs the "display over other apps" permission and is a later step.
 */
@Composable
fun PomoBubble(actions: List<PomoAction>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val bubble = 56.dp
        val maxX = with(density) { (maxWidth - bubble).toPx() }
        val maxY = with(density) { (maxHeight - bubble).toPx() }
        // Starts half tucked into the right edge, like AssistiveTouch, so it covers less.
        val tuck = with(density) { (bubble / 2).toPx() }
        var x by remember { mutableFloatStateOf(maxX + tuck) }
        var y by remember { mutableFloatStateOf(maxY * 0.62f) }
        var open by remember { mutableStateOf(false) }

        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .size(bubble)
                .shadow(8.dp, CircleShape)
                .background(PomoRed, CircleShape)
                .semantics {
                    contentDescription = "Pomo assistant. Tap for shortcuts, drag to move."
                    onClick { open = !open; true }
                }
                // Separate detectors: a plain clickable next to a drag detector did not fire on device.
                .pointerInput(Unit) { detectTapGestures(onTap = { open = !open }) }
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragStart = { open = false },
                        onDragEnd = { x = if (x < maxX / 2) -tuck else maxX + tuck },
                    ) { change, drag ->
                        change.consume()
                        x = (x + drag.x).coerceIn(-tuck, maxX + tuck)
                        y = (y + drag.y).coerceIn(0f, maxY)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("P", color = androidx.compose.ui.graphics.Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        AnimatedVisibility(
            visible = open,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier.offset {
                val menuW = with(density) { 200.dp.toPx() }
                val left = if (x < maxX / 2) x + with(density) { 64.dp.toPx() } else x - menuW - with(density) { 8.dp.toPx() }
                IntOffset(left.roundToInt(), (y - with(density) { 40.dp.toPx() }).coerceAtLeast(0f).roundToInt())
            },
        ) {
            Column(
                Modifier
                    .size(width = 200.dp, height = (actions.size * 48 + 16).dp)
                    .shadow(12.dp, RoundedCornerShape(24.dp))
                    .background(Surface2, RoundedCornerShape(24.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                actions.forEach { a ->
                    Text(
                        a.label,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextMain,
                        modifier = Modifier
                            .clickable { open = false; a.onClick() }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                    )
                }
            }
        }
    }
}
