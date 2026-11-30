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
