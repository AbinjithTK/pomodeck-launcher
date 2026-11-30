package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ajstudio.pomodecklauncher.widget.BuildCopy
import com.ajstudio.pomodecklauncher.widget.BuildFail
import com.ajstudio.pomodecklauncher.widget.WState
import com.ajstudio.pomodecklauncher.widget.WidgetPlace
import com.ajstudio.pomodecklauncher.widget.WidgetRec
import com.ajstudio.pomodecklauncher.widget.WidgetSpec
import com.ajstudio.pomodecklauncher.widget.WidgetVersion

/** What one widget card in a chat shows. Built from the widget row, its values and entries, and its older versions. */
data class WidgetCardState(
    val rec: WidgetRec?,
    val spec: WidgetSpec?,
    val state: WState,
    val versions: List<WidgetVersion>,
    /** The version being looked at, or null for the latest. Looking never changes data. */
    val viewing: Int? = null,
    val viewSpec: WidgetSpec? = null,
    val inputs: Map<String, String> = emptyMap(),
    val now: Long = 0L,
) {
    enum class Kind { BUILDING, FAILED, READY, REMOVED, GONE }

    val kind: Kind get() {
        val r = rec ?: return Kind.GONE
        if (r.deletedAt > 0) return if (now - r.deletedAt < REMOVED_MS) Kind.REMOVED else Kind.GONE
        if (r.err.isNotBlank()) return Kind.FAILED
        if (spec == null) return if (now - r.updated < STALE_MS) Kind.BUILDING else Kind.FAILED
        return Kind.READY
    }

    companion object {
        const val REMOVED_MS = 24L * 60 * 60 * 1000
        /** A build that shows no progress this long is called failed, so nobody stares at a bar that does not move. */
        const val STALE_MS = 3L * 60 * 1000
        /** One grid cell, the same pitch the home pages use. */
        const val CELL_DP = 74
    }
}

/** What the card asks the chat to do. The chat view model implements it; the card never touches storage. */
interface ChatWidgetHost {
    val cards: Map<String, WidgetCardState>
    val activeWid: String?
    fun load(wid: String)
    fun input(wid: String, id: String, v: String)
    fun act(wid: String, action: String, rowId: Long?)
    fun setVar(wid: String, varId: String, value: String, action: String?)
    fun timer(minutes: Int, label: String)
    fun openApp(label: String)
    fun view(wid: String, rev: Int?)
    fun useVersion(wid: String, rev: Int)
    fun save(wid: String)
    fun clearTest(wid: String)
    fun remove(wid: String)
    fun bringBack(wid: String)
    fun retry(wid: String)
    fun cancelBuild(wid: String)
    fun useTemplate(wid: String)
    fun suggest(wid: String, text: String)
}

val LocalWidgetHost = staticCompositionLocalOf<ChatWidgetHost?> { null }

private val Body = PomoText.Body.copy(color = TextMain)
private val Small = PomoText.Small.copy(color = TextMuted)

@Composable
private fun Pill(label: String, tag: String, primary: Boolean = false, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = Tokens.MinTouch).clip(RoundedCornerShape(50)).background(if (primary || selected) Green else Surface2)
            .clickable(onClick = onClick).testTag(tag).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = Body.copy(color = if (primary || selected) Bg else TextMain, fontWeight = FontWeight.SemiBold)) }
}

/** The live widget in the chat. Only the id is stored in the message; everything else is read from the widget row. */
@Composable
fun ChatWidgetCard(wid: String, host: ChatWidgetHost, modifier: Modifier = Modifier) {
    LaunchedEffect(wid) { host.load(wid) }
    val c = host.cards[wid]
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.Radius.L)).background(Surface1).padding(Tokens.Space.S3), verticalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
        if (c == null) { Text("One moment", style = Small); return@Column }
        when (c.kind) {
            WidgetCardState.Kind.BUILDING -> {
                Text(c.rec?.step?.ifBlank { BuildCopy.READING } ?: BuildCopy.READING, style = Body, modifier = Modifier.testTag("wc_step"))
                Text("Building your widget. You can keep chatting.", style = Small)
                Pill("Cancel", "wc_cancel") { host.cancelBuild(wid) }
            }
            WidgetCardState.Kind.FAILED -> {
                val why = runCatching { BuildFail.valueOf(c.rec?.err.orEmpty()) }.getOrDefault(if (c.rec?.err.isNullOrBlank()) BuildFail.TIMEOUT else BuildFail.INVALID)
                Text(BuildCopy.line(why), style = Body, modifier = Modifier.testTag("wc_failed"))
                Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
                    Pill("Try again", "wc_retry", primary = true) { host.retry(wid) }
                    Pill("Use a template", "wc_templates") { host.useTemplate(wid) }
                }
            }
            WidgetCardState.Kind.REMOVED -> {
                Text("This widget was removed.", style = Body)
                Pill("Bring it back", "wc_back") { host.bringBack(wid) }
            }
            WidgetCardState.Kind.GONE -> Text("This widget is gone.", style = Body)
            WidgetCardState.Kind.READY -> Ready(wid, c, host)
        }
    }
}

@Composable
private fun Ready(wid: String, c: WidgetCardState, host: ChatWidgetHost) {
    val rec = c.rec!!
    val shown = c.viewSpec ?: c.spec!!
    val viewing = c.viewing != null
    var chips by remember(wid) { mutableStateOf(false) }
    var more by remember(wid) { mutableStateOf(false) }
    val vm = WidgetsViewModel.current
    val home = vm?.items?.firstOrNull { it.rec.id == wid }?.rec
    var seenHome by remember(wid) { mutableStateOf(home != null) }
    // The chat's own copy of the card is read again when the widget goes onto or off the home pages.
    LaunchedEffect(wid, home != null) { if ((home != null) != seenHome) { seenHome = home != null; host.load(wid) } }
    Row(Modifier.fillMaxWidth().semantics { contentDescription = "Widget: ${rec.name}, version ${rec.rev}" }, verticalAlignment = Alignment.CenterVertically) {
        Text(rec.name, style = Body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), maxLines = 1)
        if (c.versions.isNotEmpty()) Pill("v${rec.rev}", "wc_versions", selected = chips) { chips = !chips }
        else Text("v${rec.rev}", style = Small)
    }
    if (chips && c.versions.isNotEmpty()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            for (v in c.versions) Pill("v${v.rev}", "wc_v${v.rev}", selected = c.viewing == v.rev) { host.view(wid, v.rev) }
            Pill("v${rec.rev}", "wc_vcur", selected = c.viewing == null) { host.view(wid, null) }
        }
        val note = if (viewing) c.versions.firstOrNull { it.rev == c.viewing }?.note else rec.step
        if (!note.isNullOrBlank()) Text(note, style = Small)
    }
    if (viewing) {
        Text("Viewing version ${c.viewing}.", style = Body, modifier = Modifier.testTag("wc_viewing"))
        Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            Pill("Use this one", "wc_use", primary = true) { host.useVersion(wid, c.viewing!!) }
            Pill("Back to latest", "wc_latest") { host.view(wid, null) }
        }
    }
    // True size: the same cell pitch the home pages use. A wide widget on a narrow phone scrolls sideways, never shrinks below 13 sp text.
    Box(Modifier.horizontalScroll(rememberScrollState())) {
        WidgetFrame(FrameStyle.TILE) {
            val cb = if (viewing) WidgetCallbacks({ _, _ -> }, { _, _ -> }, { _, _, _ -> }, { _, _ -> }, { }) else remember(wid) {
                WidgetCallbacks({ i, v -> host.input(wid, i, v) }, { a, r -> host.act(wid, a, r) }, { v, x, a -> host.setVar(wid, v, x, a) }, host::timer, host::openApp)
            }
            WidgetView(shown, c.state, c.inputs, cb, c.now, Modifier.size((shown.w * WidgetCardState.CELL_DP).dp, (shown.h * WidgetCardState.CELL_DP).dp).testTag("wc_widget"))
        }
    }
    if (!viewing) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            if (home != null) Text("On home, widget page ${home.page + 1}", style = Small, modifier = Modifier.padding(Tokens.Space.S3).testTag("wc_onhome"))
            else {
                if (rec.state == WidgetRec.DRAFT) Pill("Save", "wc_save", primary = true) { host.save(wid) } else Text("Saved", style = Small, modifier = Modifier.padding(Tokens.Space.S3))
                if (vm != null) Pill("Put on home", "wc_home", primary = rec.state != WidgetRec.DRAFT) { vm.putOnHome(wid) }
            }
            if (home != null && vm != null && vm.undos.lastOrNull()?.let { it.verb == "put" && it.id == wid } == true) Pill("Undo", "wc_undo_home") { vm.undoLast() }
            Pill(if (more) "Less" else "More", "wc_more") { more = !more }
        }
        val offer = vm?.offer?.takeIf { it.wid == wid }
        if (vm != null && offer != null) {
            Text("There is no free spot for the full size.", style = Body, modifier = Modifier.testTag("wc_offer"))
            if (offer.options.any { it.smaller }) Text(WidgetPlace.MAY_CUT, style = Small)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
                offer.options.forEachIndexed { i, o -> Pill(o.label, "wc_offer$i", primary = i == 0) { vm.putChoose(wid, o) } }
                Pill("Not now", "wc_offer_no") { vm.putCancel() }
            }
        }
        vm?.putNote?.takeIf { it.first == wid }?.let { Text(it.second, style = Body, modifier = Modifier.testTag("wc_putnote")) }
        if (more) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
            Pill("Clear test entries", "wc_clear") { host.clearTest(wid); more = false }
            Pill("Remove", "wc_remove") { host.remove(wid) }
        }
        if (host.activeWid == wid) {
            val tries = buildList {
                add("Bigger")
                if (c.spec?.tables?.any { t -> t.cols.any { it.type.numeric } } == true && c.spec.calc.none { it.where == "week" }) add("Add a weekly total")
                add("Smaller")
            }.take(3)
            Text("Try", style = Small)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.S2)) {
                for (t in tries) Pill(t, "wc_try_" + t.take(6).lowercase().replace(' ', '_')) { host.suggest(wid, t) }
            }
        }
    }
}
