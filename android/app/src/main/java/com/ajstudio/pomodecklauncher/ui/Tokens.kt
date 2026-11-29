package com.ajstudio.pomodecklauncher.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** v1.4 design tokens (docs/research/v14-design-refs.md, section 2). Tokens only: no screen reads them yet. */
object Tokens {
    object Space {
        val S1 = 4.dp; val S2 = 8.dp; val S3 = 12.dp; val S4 = 16.dp; val S5 = 24.dp; val S6 = 32.dp
        val all: List<Dp> = listOf(S1, S2, S3, S4, S5, S6)
    }

    object Radius {
        val S = 8.dp; val M = 12.dp; val L = 16.dp; val XL = 28.dp
        /** Pills, the ask field and chips use a fully rounded shape (50%). */
        const val FULL_PERCENT = 50
    }

    /** Text sizes in sp. Nothing a person must read goes under 12. */
    class TextSize(val sp: Int, val medium: Boolean)
    object Type {
        val TITLE = TextSize(22, false); val CARD_TITLE = TextSize(16, true); val BODY = TextSize(14, false)
        val LABEL = TextSize(14, true); val CAPTION = TextSize(12, false); val MICRO = TextSize(11, true)
        val all = listOf(TITLE, CARD_TITLE, BODY, LABEL, CAPTION, MICRO)
    }

    val MinTouch = 48.dp
    val TouchGap = 8.dp
    val PanelMaxWidth = 360.dp
    const val PanelWidthFraction = 0.88f
    const val MaxCards = 3

    /** Cubic bezier control points x1, y1, x2, y2. */
    object Ease {
        val STANDARD = floatArrayOf(0.2f, 0f, 0f, 1f)
        val STANDARD_DECELERATE = floatArrayOf(0f, 0f, 0f, 1f)
        val STANDARD_ACCELERATE = floatArrayOf(0.3f, 0f, 1f, 1f)
        val EMPHASIZED_DECELERATE = floatArrayOf(0.05f, 0.7f, 0.1f, 1f)
        val EMPHASIZED_ACCELERATE = floatArrayOf(0.3f, 0f, 0.8f, 0.15f)
        val LINEAR = floatArrayOf(0f, 0f, 1f, 1f)
    }

    /** Milliseconds. All of these are 0 when the user turns animations off. */
    object Motion {
        const val PANEL_IN = 300; const val PANEL_OUT = 200; const val SCRIM = 200
        const val CARD_IN = 250; const val CARD_STAGGER = 50; const val CARD_OUT = 150
        const val PRESS = 100; const val BUBBLE_IN = 250; const val PAUSE_IN = 150
    }
}
