package com.ajstudio.pomodecklauncher.overlay

import com.ajstudio.pomodecklauncher.widget.Cells
import com.ajstudio.pomodecklauncher.widget.WidgetGrid
import com.ajstudio.pomodecklauncher.widget.WidgetLayout
import kotlin.math.min

/**
 * Pure rules for the glass chat that opens from the floating Pomo: how see-through it is, how wide it is, how a widget
 * made in the chat is revised and undone, and where a dragged card lands on home. No Android types, so each is tested.
 */
object GlassBlur {
    /** Panel tint is the card colour #0C1017. With real blur behind it the tint is about 70%, without blur about 92%. */
    const val ALPHA_BLUR = 0.70f
    const val ALPHA_FLAT = 0.92f
    const val RADIUS_DP = 24
    /** How far the window blurs what is behind the panel. */
    const val BLUR_DP = 30

    /** Window blur only works on Android 12 and up, and only while the system allows it (MIUI and battery saver turn it off). */
    fun live(sdk: Int, crossWindowBlurEnabled: Boolean) = sdk >= 31 && crossWindowBlurEnabled

    /** The tint alpha that keeps text readable for the blur state we actually have. */
    fun tintAlpha(blurLive: Boolean) = if (blurLive) ALPHA_BLUR else ALPHA_FLAT
}

object GlassSize {
    const val FRACTION = 0.88f
    const val MAX_DP = 380f

    /** About 88% of the screen width, never wider than 380 dp. */
    fun panelWidthDp(screenWidthDp: Float) = min(screenWidthDp * FRACTION, MAX_DP)

    /** The size of one widget cell on home, so a card in the chat can be drawn at its real size. */
    fun cellDp(screenWidthDp: Float) = WidgetGrid.pitchDp(screenWidthDp)

    /** A card [w] by [h] cells at real size, as the home screen draws it (8 dp less than the cells). */
    fun cardWidthDp(screenWidthDp: Float, w: Int) = cellDp(screenWidthDp) * w - 8f
    fun cardHeightDp(screenWidthDp: Float, h: Int) = cellDp(screenWidthDp) * h - 8f

    /** True when a card that wide still fits inside the panel (its padding included). */
    fun cardFits(screenWidthDp: Float, w: Int, padDp: Float = 16f) = cardWidthDp(screenWidthDp, w) <= panelWidthDp(screenWidthDp) - 2 * padDp
}

/** A widget made in the chat, with its name and where it came from. [json] is the spec text that passed the phone's checks. */
data class CardSpec(val json: String, val name: String, val source: String, val w: Int, val h: Int)

/**
 * The revisions of one widget in the chat. "Change it" adds a new spec on top; Undo goes back exactly one step; the first
 * spec cannot be undone (there is nothing before it). Pure and immutable.
 */
data class SpecChain(val steps: List<CardSpec> = emptyList()) {
    val current: CardSpec? get() = steps.lastOrNull()
    val canUndo: Boolean get() = steps.size > 1
    val revisions: Int get() = (steps.size - 1).coerceAtLeast(0)

    fun push(s: CardSpec): SpecChain = SpecChain((steps + s).takeLast(MAX))
    fun undo(): SpecChain = if (canUndo) SpecChain(steps.dropLast(1)) else this

    companion object { const val MAX = 8 }
}

/** What the chat does with a typed line. */
sealed class GlassIntent {
    data class Make(val ask: String) : GlassIntent()
    data class Change(val ask: String) : GlassIntent()
    data class Chat(val text: String) : GlassIntent()
}

object GlassRoute {
    /**
     * [reviseNext] is true after "Change it": the next line revises the open card. Otherwise a widget ask starts a new one,
     * and anything else is a normal question for Pomo. Empty lines go nowhere.
     */
    fun route(text: String, reviseNext: Boolean, isWidgetAsk: (String) -> Boolean): GlassIntent? {
        val t = text.trim()
        if (t.isEmpty()) return null
        if (reviseNext) return GlassIntent.Change(t.take(200))
        return if (isWidgetAsk(t)) GlassIntent.Make(t.take(200)) else GlassIntent.Chat(t)
    }
}

/** A card taken from the chat to home: what home needs to put it on a page. */
data class DropCard(
    val id: String, val name: String, val json: String, val w: Int, val h: Int,
    val source: String, val ask: String, val frame: String = "card",
)

/** Where home puts a widget the chat hands over. Same process, so a plain holder works; it is read once. */
object GlassHandoff {
    @Volatile private var card: DropCard? = null
    fun give(c: DropCard) { card = c }
    fun take(): DropCard? = card.also { card = null }
    fun peek(): DropCard? = card
}

/** One spot on a widget page and whether the dragged card fits there. [hint] is the nearest spot that fits when it does not. */
data class DropTarget(val cells: Cells, val fits: Boolean, val hint: Cells?)

object DropPlan {
    /**
     * The first widget page that has a free spot for a [w] by [h] card, with that spot. Looks at [pages] pages of cells, then
     * one more empty page if [allowNew] and there is room for another page. Null means no room anywhere.
     */
    fun freeSpot(pagesTaken: List<List<Cells>>, w: Int, h: Int, rows: Int, maxPages: Int): Pair<Int, Cells>? {
        for (p in 0 until maxPages) {
            val taken = pagesTaken.getOrElse(p) { emptyList() }
            WidgetGrid.firstFree(w, h, taken, rows)?.let { return p to it }
        }
        return null
    }

    /**
     * The target under a finger at ([x], [y]) on a widget page. The finger holds the middle of the card, so the card's top
     * start is half its size up and back from the finger. [pitch] is one cell in the same unit as the point, [side] the page margin.
     */
    fun target(x: Float, y: Float, pitch: Float, side: Float, w: Int, h: Int, taken: List<Cells>, rows: Int): DropTarget {
        val cx = ((x - side) / pitch - w / 2f).let { Math.round(it) }
        val cy = (y / pitch - h / 2f).let { Math.round(it) }
        val want = WidgetGrid.move(Cells(0, 0, w, h), cx, cy, rows)
        val ok = WidgetGrid.fits(want, taken, rows)
        return DropTarget(want, ok, if (ok) null else WidgetLayout.nearestFit(want, taken, rows))
    }

    /** True when a finger at [x] is inside [edgePx] of either side of a screen [screenW] wide: that means "take it to home". */
    fun nearEdge(x: Float, screenW: Float, edgePx: Float) = x <= edgePx || x >= screenW - edgePx
}
