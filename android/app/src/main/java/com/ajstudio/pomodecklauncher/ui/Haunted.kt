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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.ajstudio.pomodecklauncher.domain.Insight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt
import kotlin.random.Random

class HauntActions(
    val isHaunted: (AppEntry) -> Boolean,
    val tap: (AppEntry) -> HauntTracker.Result,
    val openNow: (AppEntry) -> Unit,
    val setHaunted: (AppEntry, Boolean) -> Unit,
    val insightButton: (Insight) -> String?,
    val applyInsight: (Insight) -> Unit,
    val dismissInsight: () -> Unit,
)

/**
 * A haunted app. Tapping it makes the icon slip away from the finger (away from where you
 * touched), flicker like a ghost, and drift back. After two slips the next tap opens it.
 * Long-press always offers "Open now". It slows you down; it never locks you out.
 */
@Composable
fun HauntedTile(app: AppEntry, onTap: () -> HauntTracker.Result, onLongPress: () -> Unit) {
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

    fun dodge(tap: Offset, n: Int) = scope.launch {
        val c = with(density) { Offset(tileSize.toPx() / 2, tileSize.toPx() / 2) }
        var dir = c - tap
        val len = sqrt(dir.x * dir.x + dir.y * dir.y)
        dir = if (len < 4f) Offset(if (Random.nextBoolean()) 1f else -1f, -0.4f) else dir / len
        val dist = with(density) { (34 + 14 * n).dp.toPx() }
        launch { flicker.animateTo(0.15f, tween(90)); flicker.animateTo(0.85f, tween(140)); flicker.animateTo(0.3f, tween(90)); flicker.animateTo(1f, tween(220)) }
        launch { tilt.animateTo(if (dir.x > 0) 10f else -10f, tween(180)); tilt.animateTo(0f, spring(Spring.DampingRatioMediumBouncy)) }
        offset.animateTo(dir * dist, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
        delay(700)
        offset.animateTo(Offset.Zero, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessVeryLow))
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 2.dp)) {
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
                        onTap = { pos -> when (val r = onTap()) { is HauntTracker.Result.Dodge -> dodge(pos, r.n); else -> Unit } },
                        onLongPress = { onLongPress() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            icon?.let { Image(it, contentDescription = "${app.label}, haunted. Long-press to open now.", modifier = Modifier.size(30.dp)) }
        }
        Spacer(Modifier.height(6.dp))
        Text(app.label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = TextMuted,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun HauntCard(
    app: AppEntry, haunted: Boolean,
    onHaunt: () -> Unit, onUnhaunt: () -> Unit, onOpenNow: () -> Unit, onCancel: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PomoFace(28)
            Spacer(Modifier.size(8.dp))
            Text(app.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextMuted)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (haunted) "${app.label} is haunted. Open it now, or stop haunting it?"
            else "Haunt ${app.label}? It will slip away from your finger twice before it opens.",
            fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextMain,
        )
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (haunted) {
                CardPill("Open now", filled = true, onClick = onOpenNow)
                CardPill("Stop haunting", filled = false, onClick = onUnhaunt)
            } else {
                CardPill("Haunt it", filled = true, onClick = onHaunt)
            }
            CardPill("Cancel", filled = false, onClick = onCancel)
        }
    }
}

@Composable
fun InsightCard(text: String, button: String?, onButton: () -> Unit, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PomoFace(28)
            Spacer(Modifier.size(8.dp))
            Text("Pomo noticed", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = TextMuted)
            Spacer(Modifier.size(8.dp))
            Box(Modifier.size(6.dp).background(Green, RoundedCornerShape(3.dp)))
            Spacer(Modifier.size(4.dp))
            Text("on phone", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = TextMuted)
        }
        Spacer(Modifier.height(8.dp))
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (button != null) CardPill(button, filled = true, onClick = onButton)
            CardPill("Got it", filled = button == null, onClick = onDismiss)
        }
    }
}

@Composable
private fun CardPill(text: String, filled: Boolean, onClick: () -> Unit) {
    Text(
        text, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        color = if (filled) Bg else TextMain,
        modifier = Modifier
            .background(if (filled) Green else Surface2, RoundedCornerShape(99.dp))
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}
