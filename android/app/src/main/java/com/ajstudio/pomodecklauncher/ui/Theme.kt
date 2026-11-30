package com.ajstudio.pomodecklauncher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The rounded plate behind an app icon on home, and the type size of the name under it. */
/** Mona Sans is the default font for every Text, and Material components read the four size scale. */
@androidx.compose.runtime.Composable
fun PomoTheme(content: @androidx.compose.runtime.Composable () -> Unit) =
    androidx.compose.material3.MaterialTheme(typography = PomoTypography) {
        androidx.compose.material3.ProvideTextStyle(androidx.compose.ui.text.TextStyle(fontFamily = Sans), content)
    }

val PlateSize = 60.dp
val PlateRadius = 21.dp
val TileLabelSp = Tokens.Type.SMALL.sp.sp

// PomoDeck dark tokens (pomotroid/static/themes/pomodeck.json), with the background
// taken further toward black for the launcher.
val Bg = Color(0xFF040507)          // near-black (PomoDeck bg is #0C1017)
val Surface1 = Color(0xFF0C1017)    // cards: PomoDeck --color-background
val Surface2 = Color(0xFF141922)    // tiles, pills: --color-background-light
val Separator = Color(0xFF1C212A)   // --color-separator
val TextMain = Color(0xFFE8EAED)    // --color-foreground
val TextMuted = Color(0xFF8B95A5)   // --color-foreground-darker
val Green = Color(0xFF05EC8C)       // --color-accent
val PomoRed = Color(0xFFD03535)     // Pomo himself, and the light-theme accent
