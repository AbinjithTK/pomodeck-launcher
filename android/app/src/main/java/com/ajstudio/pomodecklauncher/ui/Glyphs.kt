package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.ajstudio.pomodecklauncher.data.Essential

/**
 * The quick button glyphs, drawn on one 24 unit grid with the same round 2 unit stroke and no fills,
 * so they read as one set: a magnifier for Search, three sliders for Deck, a speech bubble for Ask.
 */
@Composable
fun QuickGlyph(id: String, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        when (id) {
            Essential.SEARCH -> {
                drawCircle(tint, 7f * u, p(10.5f, 10.5f), style = stroke)
                drawLine(tint, p(15.8f, 15.8f), p(21f, 21f), 2f * u, StrokeCap.Round)
            }
            Essential.DECK -> {
                for ((y, k) in listOf(6f to 8f, 12f to 15f, 18f to 10f)) {
                    drawLine(tint, p(3.5f, y), p(20.5f, y), 2f * u, StrokeCap.Round)
                    drawCircle(Color(0xFF141922), 2.6f * u, p(k, y))
                    drawCircle(tint, 2.6f * u, p(k, y), style = stroke)
                }
            }
            else -> {
                val bubble = Path().apply {
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(p(3f, 4f).x, p(3f, 4f).y, p(21f, 17f).x, p(21f, 17f).y, CornerRadius(5f * u)))
                }
                drawPath(bubble, tint, style = stroke)
                val tail = Path().apply { moveTo(8f * u, 17f * u); lineTo(8f * u, 21f * u); lineTo(12.5f * u, 17f * u) }
                drawPath(tail, tint, style = stroke)
                drawLine(tint, p(8.5f, 10.5f), p(8.6f, 10.5f), 2.4f * u, StrokeCap.Round)
                drawLine(tint, p(12f, 10.5f), p(12.1f, 10.5f), 2.4f * u, StrokeCap.Round)
                drawLine(tint, p(15.5f, 10.5f), p(15.6f, 10.5f), 2.4f * u, StrokeCap.Round)
            }
        }
    }
}
