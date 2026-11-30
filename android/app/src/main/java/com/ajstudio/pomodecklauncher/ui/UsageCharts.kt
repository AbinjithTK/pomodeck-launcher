package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ajstudio.pomodecklauncher.domain.ChartMath

private val BarMuted = Color(0xFF8B95A5).copy(alpha = 0.6f)
private val LateBand = Color(0xFF141922)

/**
 * 24 bars, one per hour. The current hour is green, past hours muted, hours still to come are empty stubs.
 * Hours 23 to 5 sit on a slightly lighter band. [animate] is false when the person turned animations off.
 */
@Composable
fun HourStrip(values: LongArray, nowHour: Int?, modifier: Modifier = Modifier, describe: String, onPick: (Int?) -> Unit = {}) {
    Canvas(
        modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = describe }
            .pointerInput(values.toList()) { detectTapGestures(onPress = { o -> onPick((o.x / (size.width / 24f)).toInt().coerceIn(0, 23)); tryAwaitRelease(); onPick(null) }) },
    ) {
        val gap = 3.dp.toPx()
        val slot = size.width / 24f
        val bw = (slot - gap).coerceAtLeast(2f)
        val full = size.height - 4.dp.toPx()
        val hs = ChartMath.heights(values.toList(), full, 3.dp.toPx(), 2.dp.toPx())
        for (h in 0 until 24) {
            val x = h * slot + gap / 2
            if (h >= 23 || h <= 4) drawRect(LateBand, Offset(h * slot, 0f), Size(slot, size.height))
            val future = nowHour != null && h > nowHour
            val color = when { future -> Surface2; h == nowHour -> Green; else -> BarMuted }
            val bh = if (future) 3.dp.toPx() else hs[h]
            drawRoundRect(color, Offset(x, size.height - bh), Size(bw, bh), CornerRadius(2.dp.toPx()))
        }
    }
}

/** Bars for a handful of days (seven). The selected one is green. A dashed line marks the average. */
@Composable
fun DayBars(
    values: List<Long>, selected: Int, averageMs: Long?, modifier: Modifier = Modifier, describe: String,
    onSelect: (Int) -> Unit = {}, height: Dp = 110.dp,
) {
    Canvas(
        modifier.fillMaxWidth().height(height).semantics { contentDescription = describe }
            .pointerInput(values) { detectTapGestures { o -> onSelect((o.x / (size.width / values.size)).toInt().coerceIn(0, values.size - 1)) } },
    ) {
        val gap = 8.dp.toPx()
        val slot = size.width / values.size
        val bw = (slot - gap).coerceAtLeast(2f)
        val full = size.height - 4.dp.toPx()
        val hs = ChartMath.heights(values, full, 3.dp.toPx(), 2.dp.toPx())
        values.indices.forEach { i ->
            drawRoundRect(if (i == selected) Green else BarMuted, Offset(i * slot + gap / 2, size.height - hs[i]), Size(bw, hs[i]), CornerRadius(3.dp.toPx()))
        }
        if (averageMs != null && averageMs > 0) {
            val y = size.height - ChartMath.lineHeight(averageMs, values, full)
            drawLine(TextMuted, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        }
    }
}

/** A thin share bar: green on a dark track. */
@Composable
fun ShareBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).background(Surface2, RoundedCornerShape(4.dp))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).height(8.dp).background(Green, RoundedCornerShape(4.dp)))
    }
}
