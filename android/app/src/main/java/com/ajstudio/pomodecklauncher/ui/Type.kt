package com.ajstudio.pomodecklauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.ajstudio.pomodecklauncher.R

// Fonts (all SIL Open Font License, see NOTICE): Instrument Serif for big headings,
// Mona Sans for body text, JetBrains Mono for small labels and chips.
val Serif = FontFamily(
    Font(R.font.instrument_serif, FontWeight.Normal),
    Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic),
)

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, w: FontWeight) =
    Font(res, w, FontStyle.Normal, variationSettings = FontVariation.Settings(w, FontStyle.Normal))

val Sans = FontFamily(
    variable(R.font.mona_sans, FontWeight.Light),
    variable(R.font.mona_sans, FontWeight.Normal),
    variable(R.font.mona_sans, FontWeight.Medium),
    variable(R.font.mona_sans, FontWeight.SemiBold),
    variable(R.font.mona_sans, FontWeight.Bold),
)

val Mono = FontFamily(
    variable(R.font.jetbrains_mono, FontWeight.Normal),
    variable(R.font.jetbrains_mono, FontWeight.Medium),
    variable(R.font.jetbrains_mono, FontWeight.Bold),
)

/**
 * The home and Deck background: near-black, a faint light at the top, and a static grain.
 * The grain is a 128 px noise tile drawn once (no shader program, works on API 26).
 */
@Composable
fun Modifier.grainBackground(): Modifier {
    val grain: ImageBitmap = ImageBitmap.imageResource(R.drawable.grain)
    val brush = remember(grain) { ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)) }
    return drawBehind {
        drawRect(Bg)
        drawRect(Brush.radialGradient(
            listOf(Color(0xFF0C121A), Color(0x00040507)),
            center = Offset(size.width * 0.3f, size.height * 0.1f), radius = size.maxDimension * 0.85f,
        ))
        drawRect(brush, alpha = 0.045f)
    }
}
