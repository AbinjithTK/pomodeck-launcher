package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The frame around a widget. The person picks it; the widget never rebuilds when it changes. Stored in widget.frame by id. */
enum class FrameStyle(val id: String, val label: String) {
    CARD("card", "Card"), TILE("tile", "Tile"), OUTLINE("outline", "Outline"), GREEN("green", "Green edge"), BARE("bare", "Bare");

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } ?: CARD }
}

private val FrameShape = RoundedCornerShape(Tokens.Radius.L)

/** Applies the frame look to [modifier] and pads the content (12dp, or 4dp for Bare). */
@Composable
fun WidgetFrame(style: FrameStyle, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val look = when (style) {
        FrameStyle.CARD -> Modifier.clip(FrameShape).background(Surface1)
        FrameStyle.TILE -> Modifier.clip(FrameShape).background(Surface2)
        FrameStyle.OUTLINE -> Modifier.clip(FrameShape).border(BorderStroke(1.dp, TextMuted.copy(alpha = 0.4f)), FrameShape)
        FrameStyle.GREEN -> Modifier.clip(FrameShape).background(Surface1).border(BorderStroke(1.5.dp, Green), FrameShape)
        FrameStyle.BARE -> Modifier
    }
    Box(modifier.then(look).padding(if (style == FrameStyle.BARE) 4.dp else Tokens.Space.S3)) { content() }
}

/** A frame swatch for the picker: the style drawn small, 64 by 64dp. */
@Composable
fun FrameSwatch(style: FrameStyle, modifier: Modifier = Modifier) {
    val fill = when (style) { FrameStyle.TILE -> Surface2; FrameStyle.BARE -> Color.Transparent; else -> Surface1 }
    val border = when (style) {
        FrameStyle.OUTLINE -> BorderStroke(1.dp, TextMuted.copy(alpha = 0.4f))
        FrameStyle.GREEN -> BorderStroke(1.5.dp, Green)
        FrameStyle.BARE -> BorderStroke(1.dp, Separator)
        else -> null
    }
    Box(modifier.clip(FrameShape).background(fill).let { if (border != null) it.border(border, FrameShape) else it })
}
