package com.ajstudio.pomodecklauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.domain.LimitCopy

/**
 * The gentle pause. Pomo asks one warm question; Open anyway is the big button and always opens the app.
 * There is no counter, no lock and no "can't open today". Nothing here moves or fades, so reduced motion needs no special case.
 */
@Composable
fun PauseScreen(label: String, usedMin: Int, limitMin: Int, pkg: String, onOpenAnyway: () -> Unit, onNotNow: () -> Unit) {
    BackHandler { onNotNow() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // The numbers show at once. Pomo's sentence is written live and fades in, or never appears. Open anyway never waits for it.
    val live by androidx.compose.runtime.produceState<com.ajstudio.pomodecklauncher.domain.LiveLine?>(null, pkg) {
        value = com.ajstudio.pomodecklauncher.ai.LiveAi.line(
            ctx, com.ajstudio.pomodecklauncher.domain.LineKind.PAUSE,
            mapOf("label" to label, "min" to usedMin.toString(), "limit" to limitMin.toString()), target = pkg, asked = true, pkg = pkg,
        )
    }
    Box(Modifier.fillMaxSize().background(Bg).grainBackground()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Text("POMO", fontFamily = Mono, fontSize = 12.sp, color = PomoRed, letterSpacing = 2.sp)
            Spacer(Modifier.height(16.dp))
            Text("$label, $usedMin min today", fontFamily = Serif, fontSize = 30.sp, lineHeight = 36.sp,
                color = TextMain, textAlign = TextAlign.Center)
            live?.takeIf { it.lane != com.ajstudio.pomodecklauncher.domain.Lane.FACTS }?.let {
                Spacer(Modifier.height(14.dp))
                Text(it.text, fontFamily = Serif, fontSize = 20.sp, lineHeight = 26.sp, color = TextMain, textAlign = TextAlign.Center)
                Text(it.lane.chip, fontFamily = Mono, fontSize = 12.sp, color = TextMuted)
            }
            Spacer(Modifier.height(18.dp))
            Text("$usedMin min today  ·  your limit is $limitMin min", fontFamily = Mono, fontSize = 13.sp, color = TextMuted)
            Spacer(Modifier.weight(1f))
            Text("Open anyway", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Bg, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(Green, RoundedCornerShape(99.dp))
                    .semantics { role = Role.Button }.clickable(onClick = onOpenAnyway).padding(vertical = 20.dp))
            Spacer(Modifier.height(10.dp))
            Text("Not now", fontSize = 15.sp, color = TextMuted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().semantics { role = Role.Button }.clickable(onClick = onNotNow).padding(vertical = 16.dp))
            Spacer(Modifier.height(12.dp))
        }
    }
}
