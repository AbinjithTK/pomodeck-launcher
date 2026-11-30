package com.ajstudio.pomodecklauncher.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.atan2

/**
 * Pomo quick menu, pure core: the item list and where the items go.
 * No Android types, so the Compose menu on home and the View menu on the floating Pomo share it.
 * All sizes are dp (and sp for text, scaled by [LayoutInput.fontScale]).
 */
enum class QuickId { CHAT, TALK, FOCUS, QUIET, ON_TOP, HIDE_TODAY, SETTINGS }

enum class QuickKind { SWITCH, GO }

data class QuickItem(
    val id: QuickId,
    val label: String,
    /** Empty when the item shows no state line. */
    val state: String,
    val kind: QuickKind,
    /** For a switch, or Focus while a round runs. */
    val on: Boolean,
    /** One spoken description for TalkBack. */
    val description: String,
)

data class QuickState(
    val now: Long,
    val zone: ZoneId,
    val quietUntil: Long = 0,
    /** End of the running focus round, 0 when none. */
    val focusUntil: Long = 0,
    val onTop: Boolean = false,
    /** Voice is set up and the microphone is not permanently denied. Talk is hidden otherwise. */
    val voiceReady: Boolean = true,
    /** The floating Pomo swaps On top for Hide today. */
    val floating: Boolean = false,
)

object QuickMenu {
    const val FOCUS_MINUTES = 25
    private val clock = DateTimeFormatter.ofPattern("HH:mm")

    fun focusRunning(s: QuickState) = s.focusUntil > s.now

    /** Fixed order, no customising: Chat, Talk, Focus, Quiet, On top (or Hide today), Settings. */
    fun items(s: QuickState): List<QuickItem> {
        val quiet = Quiet.active(s.quietUntil, s.now)
        val running = focusRunning(s)
        val focusState = if (running) "Ends " + clock.format(Instant.ofEpochMilli(s.focusUntil).atZone(s.zone)) else "$FOCUS_MINUTES min"
        val list = mutableListOf<QuickItem>()
        list += go(QuickId.CHAT, "Chat")
        if (s.voiceReady) list += go(QuickId.TALK, "Talk")
        list += QuickItem(
            QuickId.FOCUS, "Focus", focusState, QuickKind.GO, running,
            if (running) "Focus, $focusState. Double tap to end the round" else "Focus, $FOCUS_MINUTES minutes. Double tap to start",
        )
        val qs = Quiet.stateLine(s.quietUntil, s.now, s.zone)
        list += QuickItem(
            QuickId.QUIET, "Quiet", qs, QuickKind.SWITCH, quiet,
            if (quiet) "Quiet, $qs. Double tap to turn off" else "Quiet, off. Double tap to turn on",
        )
        if (s.floating) list += go(QuickId.HIDE_TODAY, "Hide today")
        else list += QuickItem(
            QuickId.ON_TOP, "On top", if (s.onTop) "On" else "Off", QuickKind.SWITCH, s.onTop,
            if (s.onTop) "On top, on. Double tap to turn off" else "On top, off. Double tap to turn on",
        )
        list += go(QuickId.SETTINGS, "Settings")
        return list
    }

    private fun go(id: QuickId, label: String) = QuickItem(id, label, "", QuickKind.GO, false, label)

    // ---- layout ----

    const val ROW_DP = 56f
    const val ROW_GAP_DP = 8f
    const val EDGE_DP = 8f
    const val POMO_RADIUS_DP = 40f
    const val ARC_RADIUS_DP = 128f
    const val ARC_SPAN_DEG = 150f
    const val BUTTON_DP = 56f

    /** From this font scale, or with a screen reader, the arc is never used. */
    const val LIST_ONLY_FONT_SCALE = 1.3f

    data class Rect(val l: Float, val t: Float, val r: Float, val b: Float) {
        val w get() = r - l
        val h get() = b - t
        fun intersects(o: Rect) = l < o.r && o.l < r && t < o.b && o.t < b
        fun inside(o: Rect) = l >= o.l && t >= o.t && r <= o.r && b <= o.b
        fun union(o: Rect) = Rect(minOf(l, o.l), minOf(t, o.t), maxOf(r, o.r), maxOf(b, o.b))
    }

    data class Insets(val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f)

    data class LayoutInput(
        val windowW: Float,
        val windowH: Float,
        val insets: Insets = Insets(),
        /** Centre of Pomo, already clamped to what is visible. */
        val anchorX: Float,
        val anchorY: Float,
        val fontScale: Float = 1f,
        val screenReader: Boolean = false,
        val count: Int = 6,
    ) {
        val safe get() = Rect(
            insets.left + EDGE_DP, insets.top + EDGE_DP,
            windowW - insets.right - EDGE_DP, windowH - insets.bottom - EDGE_DP,
        )
    }

    enum class Mode { LIST, ARC }

    /** One item slot. [touch] holds the whole target: the button (or row) and its label. */
    data class Slot(val index: Int, val button: Rect, val label: Rect, val touch: Rect)

    data class Layout(
        val mode: Mode,
        val slots: List<Slot>,
        /** True when every slot is inside the safe area and no two touch rects overlap. */
        val fits: Boolean,
        /** True when the list is taller than the safe area and must scroll. */
        val scrolls: Boolean = false,
    )

    /** Row height grows with the font scale so two text lines never clip. */
    fun rowHeight(fontScale: Float) = maxOf(ROW_DP, ceil(44f * fontScale))

    fun rowWidth(i: LayoutInput) = minOf(if (i.fontScale >= LIST_ONLY_FONT_SCALE) 280f else 240f, i.safe.w)

    /** Vertical list of rows beside Pomo (list layout first, plan review 8 Q3). Always returns a usable layout. */
    fun list(i: LayoutInput): Layout {
        val safe = i.safe
        val rowH = rowHeight(i.fontScale)
        val w = rowWidth(i)
        val total = i.count * rowH + (i.count - 1) * ROW_GAP_DP
        val scrolls = total > safe.h
        val left = if (i.anchorX > i.windowW / 2f) i.anchorX - POMO_RADIUS_DP - ROW_GAP_DP - w else i.anchorX + POMO_RADIUS_DP + ROW_GAP_DP
        val x = left.coerceIn(safe.l, maxOf(safe.l, safe.r - w))
        val top = if (scrolls) safe.t else (i.anchorY - total / 2f).coerceIn(safe.t, safe.b - total)
        val slots = List(i.count) { n ->
            val t = top + n * (rowH + ROW_GAP_DP)
            val row = Rect(x, t, x + w, t + rowH)
            Slot(n, button = Rect(x, t, x + BUTTON_DP.coerceAtMost(w), t + rowH), label = row, touch = row)
        }
        return Layout(Mode.LIST, slots, fits = !scrolls && ok(slots, safe), scrolls = scrolls)
    }

    /**
     * Arc of round buttons with the label under each, fanned from Pomo toward the screen centre,
     * rotated in 15 degree steps until everything fits. Falls back to [list] when the font scale is large,
     * a screen reader is on, or no rotation fits (state lines like "Ends 10:40" are wider than the spacing).
     */
    fun arc(i: LayoutInput): Layout {
        if (i.fontScale >= LIST_ONLY_FONT_SCALE || i.screenReader) return list(i)
        val safe = i.safe
        val labelW = 76f
        val labelH = 36f * i.fontScale
        val toCentre = atan2(i.windowH / 2f - i.anchorY, i.windowW / 2f - i.anchorX)
        val step = (ARC_SPAN_DEG / (i.count - 1)) * PI.toFloat() / 180f
        var turn = 0
        while (turn <= 24) {
            for (sign in if (turn == 0) intArrayOf(1) else intArrayOf(1, -1)) {
                val centre = toCentre + sign * turn * (15f * PI.toFloat() / 180f)
                val slots = List(i.count) { n ->
                    val a = centre + (n - (i.count - 1) / 2f) * step
                    val cx = i.anchorX + ARC_RADIUS_DP * cos(a)
                    val cy = i.anchorY + ARC_RADIUS_DP * sin(a)
                    val b = Rect(cx - BUTTON_DP / 2, cy - BUTTON_DP / 2, cx + BUTTON_DP / 2, cy + BUTTON_DP / 2)
                    val lb = Rect(cx - labelW / 2, b.b, cx + labelW / 2, b.b + labelH)
                    Slot(n, b, lb, b.union(lb))
                }
                if (ok(slots, safe)) return Layout(Mode.ARC, slots, fits = true)
            }
            turn++
        }
        return list(i)
    }

    /** Pick by mode; the list is the default. */
    fun layout(mode: Mode, i: LayoutInput): Layout = if (mode == Mode.ARC) arc(i) else list(i)

    /** True when two touch rects (button plus label) overlap. */
    fun hasOverlap(slots: List<Slot>): Boolean {
        for (a in slots.indices) for (b in a + 1 until slots.size) if (slots[a].touch.intersects(slots[b].touch)) return true
        return false
    }

    private fun ok(slots: List<Slot>, safe: Rect) = slots.all { it.touch.inside(safe) } && !hasOverlap(slots)
}
