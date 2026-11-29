package com.ajstudio.pomodecklauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ajstudio.pomodecklauncher.domain.LimitCopy

@Composable
private fun Pill(label: String, primary: Boolean = true, onClick: () -> Unit) =
    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (primary) Bg else TextMain,
        modifier = Modifier.then(if (primary) Modifier.background(Green, RoundedCornerShape(99.dp)) else Modifier.border(1.dp, Separator, RoundedCornerShape(99.dp)))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp))

/** A 48dp touch target for the - and + on a limit row. */
@Composable
private fun StepButton(glyph: String, description: String, onClick: () -> Unit) =
    Box(Modifier.size(48.dp).clickable(onClick = onClick).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Text(glyph, fontSize = 22.sp, color = Green)
    }

@Composable
private fun Panel(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(20.dp)).border(1.dp, Separator, RoundedCornerShape(20.dp)).padding(16.dp)) { content() }

@Composable
private fun SmallLabel(text: String) =
    Text(text.uppercase(), fontFamily = Mono, fontSize = 11.sp, color = TextMuted, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))

@Composable
private fun AccessNote(onTurnOn: () -> Unit) {
    Panel {
        Text(LimitCopy.NEEDS_ACCESS, fontSize = 14.sp, color = TextMain)
        Spacer(Modifier.height(10.dp))
        Pill("Turn on Usage access", onClick = onTurnOn)
    }
}

/** The Deck's limits list: each limit with an on/off switch and its minutes. Empty and off by default. */
@Composable
fun LimitsSection(vm: LimitsViewModel, onOpenInsight: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    var removing by remember { mutableStateOf<String?>(null) }
    removing?.let { pkg ->
        Dialog(onDismissRequest = { removing = null }) {
            Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(20.dp)) {
                Text("Remove this limit?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Pill("Remove") { vm.remove(pkg); removing = null }
                    Pill("Cancel", primary = false) { removing = null }
                }
            }
        }
    }
    SmallLabel("App limits")
    Panel {
        if (ui.limits.isEmpty()) {
            Text("No limits. Say \"limit Maps to 30 min\" to Pomo, or set one from Usage insight. Limits only add a pause when you open an app from home.",
                fontSize = 14.sp, color = TextMuted)
        }
        ui.limits.forEachIndexed { i, l ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Separator))
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l.label, fontSize = 15.sp, color = TextMain)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StepButton("\u2212", "Less time for ${l.label}") { vm.setMinutes(l.pkg, l.minutes - 5) }
                        Text("${l.minutes} min a day", fontFamily = Mono, fontSize = 12.sp, color = TextMuted)
                        StepButton("+", "More time for ${l.label}") { vm.setMinutes(l.pkg, l.minutes + 5) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.heightIn(min = 48.dp).clickable { removing = l.pkg }.padding(end = 16.dp), contentAlignment = Alignment.CenterStart) {
                        Text("Remove", fontFamily = Mono, fontSize = 12.sp, color = TextMuted)
                    }
                }
                Switch(l.enabled, { vm.toggle(l.pkg, it) }, colors = SwitchDefaults.colors(
                    checkedThumbColor = Bg, checkedTrackColor = Green, uncheckedThumbColor = TextMuted,
                    uncheckedTrackColor = Surface2, uncheckedBorderColor = Separator))
            }
        }
        if (ui.limits.any { it.enabled } && !ui.hasAccess) {
            Spacer(Modifier.height(8.dp))
            Text(LimitCopy.NEEDS_ACCESS, fontSize = 13.sp, color = TextMuted)
            Spacer(Modifier.height(8.dp))
            Pill("Turn on Usage access", onClick = vm::openAccess)
        }
    }
    Spacer(Modifier.height(12.dp))
    Pill("Usage insight", primary = false, onClick = onOpenInsight)
}

/** Today and the last 7 days per app, the time-waste hits in plain words, and a Set a limit per app. All from local data. */
@Composable
fun InsightScreen(vm: LimitsViewModel, onClose: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var asking by remember { mutableStateOf<UseRow?>(null) }
    var minutes by remember { mutableStateOf(30) }
    LaunchedEffect(Unit) { vm.refresh(withInsight = true) }
    BackHandler { onClose() }
    Box(Modifier.fillMaxSize().background(Bg).grainBackground()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("USAGE INSIGHT", fontFamily = Mono, fontSize = 12.sp, color = TextMuted, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                Text("Close", fontFamily = Mono, fontSize = 12.sp, color = TextMuted, modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            Text("Your screen time", fontFamily = Serif, fontSize = 36.sp, lineHeight = 40.sp, color = TextMain,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 8.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                Text("This stays on your phone.", fontSize = 13.sp, color = TextMuted)
                when {
                    !ui.loaded -> Spacer(Modifier.height(1.dp))
                    !ui.hasAccess -> { Spacer(Modifier.height(16.dp)); AccessNote(vm::openAccess) }
                    else -> {
                        if (ui.notes.isNotEmpty()) {
                            SmallLabel("Worth a look")
                            Panel { ui.notes.forEachIndexed { i, n -> if (i > 0) Spacer(Modifier.height(8.dp)); Text(n, fontSize = 15.sp, lineHeight = 21.sp, color = TextMain) } }
                        }
                        SmallLabel("Today and the last 7 days")
                        if (ui.use.isEmpty()) Panel { Text("Nothing to show yet. It fills in as you use your phone.", fontSize = 14.sp, color = TextMuted) }
                        ui.use.forEach { u ->
                            Panel {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(u.label, fontSize = 16.sp, color = TextMain, modifier = Modifier.weight(1f))
                                    Text("${u.todayMin} min today", fontFamily = Mono, fontSize = 12.sp, color = Green)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("${u.weekMin} min in 7 days" + (u.limit?.let { "  ·  limit $it min" } ?: ""), fontFamily = Mono, fontSize = 12.sp, color = TextMuted)
                                Spacer(Modifier.height(10.dp))
                                Bars(u.days)
                                Spacer(Modifier.height(10.dp))
                                if (asking?.pkg == u.pkg) {
                                    Text(LimitCopy.title(u.label, minutes), fontSize = 15.sp, color = TextMain)
                                    Text(LimitCopy.DETAIL, fontSize = 13.sp, color = TextMuted)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Pill("−5", false) { minutes = (minutes - 5).coerceAtLeast(5) }
                                        Pill("+5", false) { minutes = (minutes + 5).coerceAtMost(720) }
                                        Pill("Set limit") { vm.confirmLimit(u.pkg, minutes); asking = null }
                                        Pill("Cancel", false) { asking = null }
                                    }
                                } else {
                                    Pill(if (u.limit != null) "Change limit" else "Set a limit", false) {
                                        minutes = u.limit ?: (((u.todayMin.coerceAtLeast(10)) / 5) * 5).coerceIn(5, 120); asking = u
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

/** Seven small bars, oldest to today, scaled to the busiest day. */
@Composable
private fun Bars(days: List<Int>) {
    val max = (days.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(36.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { i, m ->
            val h = (4 + 32f * m / max).dp
            Box(Modifier.weight(1f).height(h).background(if (i == days.lastIndex) Green else Color(0xFF2A3342), RoundedCornerShape(3.dp)))
        }
    }
}
