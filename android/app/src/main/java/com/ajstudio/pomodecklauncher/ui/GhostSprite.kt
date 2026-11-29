package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val GhostWhite = Color(0xFFF4F5F7)
private val GhostEye = Color(0xFF1A1320)

/** The little white ghost an app turns into while it floats: round head, two eyes, a small mouth, a wavy hem. */
@Composable
fun GhostSprite(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val body = Path().apply {
            moveTo(w * 0.16f, h * 0.46f)
            cubicTo(w * 0.16f, h * 0.02f, w * 0.84f, h * 0.02f, w * 0.84f, h * 0.46f)
            lineTo(w * 0.84f, h * 0.86f)
            // Wavy hem, right to left.
            quadraticTo(w * 0.77f, h * 0.98f, w * 0.68f, h * 0.87f)
            quadraticTo(w * 0.59f, h * 0.98f, w * 0.50f, h * 0.87f)
            quadraticTo(w * 0.41f, h * 0.98f, w * 0.32f, h * 0.87f)
            quadraticTo(w * 0.23f, h * 0.98f, w * 0.16f, h * 0.86f)
            // A small arm on the left, waving.
            lineTo(w * 0.16f, h * 0.66f)
            quadraticTo(w * 0.04f, h * 0.70f, w * 0.06f, h * 0.60f)
            quadraticTo(w * 0.10f, h * 0.54f, w * 0.16f, h * 0.56f)
            close()
        }
        drawPath(body, GhostWhite)
        val eye = Size(w * 0.10f, h * 0.13f)
        drawOval(GhostEye, Offset(w * 0.36f, h * 0.34f), eye)
        drawOval(GhostEye, Offset(w * 0.56f, h * 0.34f), eye)
        drawOval(GhostEye.copy(alpha = 0.55f), Offset(w * 0.46f, h * 0.54f), Size(w * 0.09f, h * 0.07f))
    }
}

/**
 * An app icon that turns into the ghost and back. [g] 0 is the plain icon, 1 is the ghost.
 * The icon shrinks away as the ghost grows, so for a moment it is clearly gone.
 */
@Composable
fun IconToGhost(icon: ImageBitmap?, g: Float, iconSize: Dp = 30.dp, box: Dp = 56.dp, original: Boolean = false) {
    Box(Modifier.size(box), contentAlignment = Alignment.Center) {
        if (g < 1f) icon?.let {
            Image(it, contentDescription = null, modifier = Modifier.size(if (original) 42.dp else iconSize)
                .graphicsLayer { val s = 1f - g; scaleX = s; scaleY = s; alpha = 1f - g })
        }
        if (g > 0f) GhostSprite(Modifier.size(box * 0.82f).graphicsLayer { scaleX = 0.4f + 0.6f * g; scaleY = 0.4f + 0.6f * g; alpha = g })
    }
}
