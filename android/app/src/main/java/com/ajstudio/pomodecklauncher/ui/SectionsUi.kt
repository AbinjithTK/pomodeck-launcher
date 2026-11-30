package com.ajstudio.pomodecklauncher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ajstudio.pomodecklauncher.home.SectionHeaderH

/** The small muted name above one row of apps. In edit mode a tap renames it ([onClick]). */
@Composable
internal fun SectionHeader(name: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Box(
        modifier.fillMaxWidth().height(SectionHeaderH)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics { contentDescription = if (onClick != null) "$name, section name, tap to rename" else "$name, section" },
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(name.uppercase(), fontSize = Tokens.Type.CAPTION.sp.sp, fontFamily = Mono, fontWeight = FontWeight.Medium, color = TextMuted,
            letterSpacing = (Tokens.Type.CAPTION.sp / 8f).sp, maxLines = 1, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
    }
}

/** The one text button under the last section: opens the full list of apps. */
@Composable
internal fun AllAppsButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.height(44.dp).clickable(onClick = onClick).padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
        Text("All apps", fontSize = Tokens.Type.BODY.sp.sp, fontWeight = FontWeight.Medium, color = TextMuted)
    }
}

/** Rename a section: one short name, kept as typed when it is not empty. */
@Composable
internal fun RenameSectionDialog(current: String, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = Surface1,
        title = { Text("Section name", color = TextMain, fontSize = Tokens.Type.BODY.sp.sp) },
        text = {
            BasicTextField(
                text, { text = it.take(com.ajstudio.pomodecklauncher.domain.Sections.MAX_NAME) }, singleLine = true,
                textStyle = TextStyle(color = TextMain, fontSize = Tokens.Type.BODY.sp.sp), cursorBrush = SolidColor(Green),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton({ onSave(text) }) { Text("Save", color = Green) } },
        dismissButton = { TextButton(onCancel) { Text("Cancel", color = TextMuted) } },
    )
}

/**
 * The "For now" row: a small name and up to four apps Pomo expects you to want now, drawn with the same AppTile.
 * It sits above the person's own sections and never takes their place. In edit mode it is shown but does not react.
 */
@Composable
internal fun ForNowRow(
    state: com.ajstudio.pomodecklauncher.HomeState, y: androidx.compose.ui.unit.Dp, cellW: androidx.compose.ui.unit.Dp, still: Boolean,
    onLaunch: ((com.ajstudio.pomodecklauncher.data.AppEntry) -> Unit)?, onLongPress: ((com.ajstudio.pomodecklauncher.data.AppEntry) -> Unit)? = null,
) {
    val original = state.look.icons == com.ajstudio.pomodecklauncher.domain.IconStyle.ORIGINAL
    SectionHeader("For now", Modifier.offset(y = y))
    state.forNow.forEachIndexed { i, pick ->
        val app = state.all.firstOrNull { it.component.packageName == pick.pkg } ?: return@forEachIndexed
        Box(Modifier.offset(x = cellW * i, y = y + SectionHeaderH).size(cellW, com.ajstudio.pomodecklauncher.home.HomeCell), contentAlignment = Alignment.TopCenter) {
            AppTile(app, showLabel = true, still = still, original = original, halloween = false,
                usage = state.usage[pick.pkg], heavy = pick.pkg in state.heavy,
                onLongClick = onLongPress?.let { f -> { f(app) } }) { onLaunch?.invoke(app) }
        }
    }
}