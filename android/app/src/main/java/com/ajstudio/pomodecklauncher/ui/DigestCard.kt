package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.domain.NotifCopy
import com.ajstudio.pomodecklauncher.domain.NotifDigest

/**
 * The last page of home when the digest is on: what came in from the apps the person chose, grouped by app,
 * and one or two sentences about whether any of it needs them. Nothing here moves, fades or repeats, so it
 * needs no reduced motion branch. Tapping a row opens that app; the real notifications are never touched.
 */
@Composable
internal fun DigestPage(ui: DigestUi, apps: List<AppEntry>, onOpen: (AppEntry) -> Unit) {
    val view = ui.view
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp)) {
        Text(NotifCopy.CARD_TITLE, fontFamily = Mono, fontSize = 12.sp, color = TextMuted, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        val groups = view?.groups.orEmpty()
        Text(if (view == null) NotifCopy.WRITING else NotifDigest.headline(groups), fontFamily = Serif, fontSize = 30.sp, lineHeight = 34.sp, color = TextMain)
        Spacer(Modifier.height(16.dp))
        if (ui.selected.isEmpty()) {
            Text(NotifCopy.CHOOSE_HINT, fontSize = 15.sp, lineHeight = 21.sp, color = TextMuted)
            return@Column
        }
        if (groups.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(20.dp)).border(1.dp, Separator, RoundedCornerShape(20.dp)).padding(16.dp)) {
                when {
                    view?.summary != null -> {
                        Text(view.summary, fontFamily = Serif, fontSize = 22.sp, lineHeight = 28.sp, color = TextMain)
                        Spacer(Modifier.height(8.dp))
                        Text(NotifCopy.MODEL_NOTE, fontSize = 12.sp, color = TextMuted)
                    }
                    ui.busy -> Text(NotifCopy.WRITING, fontSize = 13.sp, color = TextMuted)
                    else -> Text(if (view?.plainOnly == true) NotifCopy.PLAIN_NOTE else NotifCopy.FAILED_NOTE, fontSize = 12.sp, lineHeight = 17.sp, color = TextMuted)
                }
            }
            Spacer(Modifier.height(16.dp))
            groups.forEach { g ->
                val app = apps.firstOrNull { it.component.packageName == g.pkg }
                Row(
                    Modifier.fillMaxWidth().then(if (app != null) Modifier.clickable { onOpen(app) } else Modifier).padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(ui.labels[g.pkg] ?: app?.label ?: g.pkg, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(NotifDigest.latestLine(g), fontSize = 14.sp, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(g.count.toString(), fontFamily = Mono, fontSize = 14.sp, color = Green)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Separator))
            }
        }
    }
}
