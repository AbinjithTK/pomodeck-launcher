package com.ajstudio.pomodecklauncher.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import kotlin.math.abs
import kotlin.math.min

/**
 * Turns any app icon into a one-colour glyph so the home screen stays in the PomoDeck
 * palette instead of a wall of brand colours.
 *
 * 1. Adaptive icons: draw only the foreground layer, which is the logo without its
 *    coloured background.
 * 2. Glyph mask: if the result still fills most of the square (legacy full-bleed icons),
 *    the logo is whatever differs from the edge colour, so alpha = contrast with the edge.
 *    Otherwise alpha is the icon's own alpha.
 * 3. Paint the mask in a single tint.
 */
object IconStyler {
    fun glyph(d: Drawable, size: Int, tint: Int): Bitmap {
        val src = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(src)
        if (d is AdaptiveIconDrawable && d.foreground != null) {
            // The foreground layer is 108dp with the logo in the middle 72dp; scale it up
            // slightly so the logo fills the tile.
            val pad = -(size * 0.18f).toInt()
            d.foreground.setBounds(pad, pad, size - pad, size - pad)
            d.foreground.draw(c)
        } else {
            d.setBounds(0, 0, size, size)
            d.draw(c)
        }

        val px = IntArray(size * size)
        src.getPixels(px, 0, size, 0, 0, size, size)
        src.recycle()

        val opaque = px.count { (it ushr 24) > 200 }
        // MIUI pads its icon shapes, so measure against the opaque area, not the canvas.
        val fullBleed = opaque > px.size * 0.3

        // Background colour = the most common colour among opaque pixels (the icon's plate).
        var er = 0; var eg = 0; var eb = 0
        if (fullBleed) {
            val hist = HashMap<Int, Int>()
            for (p in px) if ((p ushr 24) > 200) {
                val q = (((p shr 16) and 0xff) shr 4 shl 8) or (((p shr 8) and 0xff) shr 4 shl 4) or ((p and 0xff) shr 4)
                hist[q] = (hist[q] ?: 0) + 1
            }
            val mode = hist.maxByOrNull { it.value }!!.key
            er = ((mode shr 8) and 0xf) * 16 + 8; eg = ((mode shr 4) and 0xf) * 16 + 8; eb = (mode and 0xf) * 16 + 8
        }

        val tr = (tint shr 16) and 0xff; val tg = (tint shr 8) and 0xff; val tb = tint and 0xff
        val out = IntArray(px.size)
        for (i in px.indices) {
            val p = px[i]
            val a = p ushr 24
            val alpha = if (fullBleed) {
                val r = (p shr 16) and 0xff; val g = (p shr 8) and 0xff; val b = p and 0xff
                val diff = (abs(r - er) + abs(g - eg) + abs(b - eb)) / 3
                // Soft threshold so anti-aliased edges stay smooth.
                min(255, (diff - 22).coerceAtLeast(0) * 5) * a / 255
            } else a
            out[i] = (alpha shl 24) or (tr shl 16) or (tg shl 8) or tb
        }
        return Bitmap.createBitmap(out, size, size, Bitmap.Config.ARGB_8888)
    }
}
