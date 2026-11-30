package com.ajstudio.pomodecklauncher.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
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

private fun style(t: Tokens.TextSize, line: Int) = TextStyle(
    fontFamily = Sans, fontSize = t.sp.sp, lineHeight = line.sp,
    fontWeight = if (t.medium) FontWeight.SemiBold else FontWeight.Normal,
)

/** The four text styles of the v1.6 scale. Screens read these, never a raw sp number. */
object PomoText {
    val Display = style(Tokens.Type.DISPLAY, 52)
    val Title = style(Tokens.Type.TITLE_SIZE, 30)
    val Body = style(Tokens.Type.BODY_SIZE, 22)
    val BodyStrong = Body.copy(fontWeight = FontWeight.SemiBold)
    val Small = style(Tokens.Type.SMALL, 18)
    val GlassBody = style(Tokens.Type.GLASS_BODY, 24)
    val GlassStrong = GlassBody.copy(fontWeight = FontWeight.SemiBold)
}

/** Every Material text role falls onto one of the four sizes, so no component brings its own. */
val PomoTypography = Typography(
    displayLarge = PomoText.Display, displayMedium = PomoText.Display, displaySmall = PomoText.Display,
    headlineLarge = PomoText.Title, headlineMedium = PomoText.Title, headlineSmall = PomoText.Title,
    titleLarge = PomoText.Title, titleMedium = PomoText.BodyStrong, titleSmall = PomoText.BodyStrong,
    bodyLarge = PomoText.Body, bodyMedium = PomoText.Body, bodySmall = PomoText.Small,
    labelLarge = PomoText.BodyStrong, labelMedium = PomoText.Small, labelSmall = PomoText.Small,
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
