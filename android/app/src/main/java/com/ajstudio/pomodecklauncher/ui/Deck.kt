package com.ajstudio.pomodecklauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ajstudio.pomodecklauncher.DeckState
import com.ajstudio.pomodecklauncher.HomeViewModel
import com.ajstudio.pomodecklauncher.data.AppEntry
import com.ajstudio.pomodecklauncher.domain.Days
import com.ajstudio.pomodecklauncher.domain.GhostMode
import com.ajstudio.pomodecklauncher.domain.Helper
import com.ajstudio.pomodecklauncher.domain.HelperAction
import com.ajstudio.pomodecklauncher.domain.Helpers
import com.ajstudio.pomodecklauncher.domain.IconStyle
import com.ajstudio.pomodecklauncher.domain.LookPrefs
import com.ajstudio.pomodecklauncher.domain.MemRow
import com.ajstudio.pomodecklauncher.domain.CloudSummary
import com.ajstudio.pomodecklauncher.domain.NotifCopy
import com.ajstudio.pomodecklauncher.domain.PrivacyCopy
import com.ajstudio.pomodecklauncher.domain.VoiceCopy
import com.ajstudio.pomodecklauncher.domain.Side
import java.time.DayOfWeek

private val CloudBlue = Color(0xFF3C82E6)

private enum class DeckTab(val label: String, val title: String) {
    HELPERS("Helpers", "Things Pomo can do for you"),
    LOOK("Look", "How home looks"),
    MEMORY("Memory", "What I remember"),
    PRIVACY("Privacy", "Where your data lives"),
}

/** The Deck: one calm page at a time. Back closes it. */
@Composable
fun DeckScreen(vm: HomeViewModel, limits: LimitsViewModel, digest: DigestViewModel, onOpenInsight: () -> Unit, onClose: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val deck by vm.deck.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(DeckTab.HELPERS) }
    androidx.compose.runtime.LaunchedEffect(tab) { vm.refreshDeck() }
    BackHandler { onClose() }

    Box(Modifier.fillMaxSize().grainBackground()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("DECK", fontFamily = Mono, fontSize = 12.sp, color = TextMuted, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                Text("Close", fontFamily = Mono, fontSize = 12.sp, color = TextMuted,
                    modifier = Modifier.clickable { onClose() }.padding(8.dp))
            }
            Text(tab.title, fontFamily = Serif, fontSize = 36.sp, lineHeight = 40.sp, color = TextMain,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    DeckTab.HELPERS -> HelpersPage(deck, state.all, vm, limits, digest, onOpenInsight)
                    DeckTab.LOOK -> LookPage(state.look, state.haunted.size, state.all.filter { it.key in state.hidden }, deck.isHome, vm)
                    DeckTab.MEMORY -> MemoryPage(deck, vm)
                    DeckTab.PRIVACY -> PrivacyPage(deck, vm)
                }
            }
            Spacer(Modifier.height(88.dp).navigationBarsPadding())
        }
        // Floating pill nav.
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
                .background(Surface2, RoundedCornerShape(99.dp)).border(1.dp, Separator, RoundedCornerShape(99.dp)).padding(6.dp),
        ) {
            DeckTab.entries.forEach { t ->
                val on = t == tab
                Text(t.label, fontFamily = Mono, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    color = if (on) Bg else TextMuted,
                    modifier = Modifier.then(if (on) Modifier.background(Green, RoundedCornerShape(99.dp)) else Modifier)
                        .clickable { tab = t }.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
    }
}

// --- Shared pieces ---

@Composable
private fun Page(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Label(text: String) =
    Text(text.uppercase(), fontFamily = Mono, fontSize = 11.sp, color = TextMuted, letterSpacing = 1.5.sp,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))

@Composable
private fun Body(text: String, color: Color = TextMain, size: Int = 15) =
    Text(text, fontSize = size.sp, lineHeight = (size + 6).sp, color = color)

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(20.dp)).border(1.dp, Separator, RoundedCornerShape(20.dp)).padding(16.dp)) { content() }
}

@Composable
private fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) =
    Switch(on, onChange, colors = SwitchDefaults.colors(
        checkedThumbColor = Bg, checkedTrackColor = Green, uncheckedThumbColor = TextMuted,
        uncheckedTrackColor = Surface2, uncheckedBorderColor = Separator,
    ))

@Composable
private fun Chip(label: String, on: Boolean, onClick: () -> Unit) =
    Text(label, fontFamily = Mono, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (on) Bg else TextMain,
        modifier = Modifier.clip(RoundedCornerShape(99.dp)).then(if (on) Modifier.background(Green, RoundedCornerShape(99.dp)) else Modifier.border(1.dp, Separator, RoundedCornerShape(99.dp)))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp))

@Composable
private fun PillButton(label: String, primary: Boolean = true, onClick: () -> Unit) =
    Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (primary) Bg else TextMain,
        modifier = Modifier.then(if (primary) Modifier.background(Green, RoundedCornerShape(99.dp)) else Modifier.border(1.dp, Separator, RoundedCornerShape(99.dp)))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 11.dp))

/** A row: words on the left, the value on the right. */
/** The name Pomo answers to. Saved when the keyboard's Done is pressed; stays on this phone. */
@Composable
private fun PomoNameField(vm: HomeViewModel) {
    var text by remember { mutableStateOf(vm.pomoName()) }
    BasicTextField(
        value = text, onValueChange = { text = it.take(com.ajstudio.pomodecklauncher.domain.Onboarding.MAX_NAME) }, singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(color = TextMain, fontSize = 15.sp, fontFamily = Sans),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(Green),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { vm.setPomoName(text); text = com.ajstudio.pomodecklauncher.domain.Onboarding.cleanName(text) }),
        modifier = Modifier.width(140.dp).height(40.dp).clip(RoundedCornerShape(12.dp)).background(Surface2).padding(horizontal = 12.dp).wrapContentHeight(Alignment.CenterVertically),
    )
}

@Composable
private fun ValueRow(label: String, onClick: (() -> Unit)? = null, right: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 15.sp, color = TextMain, modifier = Modifier.weight(1f).padding(end = 12.dp))
        right()
    }
}

@Composable
private fun Rule() = Box(Modifier.fillMaxWidth().height(1.dp).background(Separator))

// --- Helpers ---

@Composable
private fun HelpersPage(deck: DeckState, apps: List<AppEntry>, vm: HomeViewModel, limits: LimitsViewModel, digest: DigestViewModel, onOpenInsight: () -> Unit) {
    var building by remember { mutableStateOf(false) }
    Page {
        if (building) {
            Builder(apps, onSave = { vm.addHelper(it); building = false }, onCancel = { building = false })
        } else {
            Body("A helper makes Pomo speak at a time you choose. It can say a line, show a card, or ask. It never hides or locks anything.", TextMuted, 14)
            Label("Working on")
            if (deck.tasks.isEmpty()) Body("Nothing yet. Type \u201Cprepare for Friday's exam\u201D in search to try one.", TextMuted)
            deck.tasks.forEach { tv -> TaskCard(tv, vm) }
            Label("Your helpers")
            if (deck.helpers.isEmpty()) Body("None yet.", TextMuted)
            deck.helpers.forEach { h ->
                Card(Modifier.padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(Helpers.sentence(h), fontFamily = Serif, fontSize = 21.sp, lineHeight = 26.sp,
                            color = if (h.enabled) TextMain else TextMuted, modifier = Modifier.weight(1f).padding(end = 12.dp))
                        Toggle(h.enabled) { vm.setHelperOn(h.id, it) }
                    }
                    Text("Remove", fontFamily = Mono, fontSize = 11.sp, color = TextMuted,
                        modifier = Modifier.padding(top = 10.dp).clickable { vm.deleteHelper(h.id) })
                }
            }
            Spacer(Modifier.height(16.dp))
            PillButton("New helper") { building = true }
            LimitsSection(limits, onOpenInsight)
            NotifSection(digest, apps)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskCard(tv: com.ajstudio.pomodecklauncher.TaskView, vm: HomeViewModel) {
    Card(Modifier.padding(bottom = 10.dp)) {
        Text(tv.task.goal, fontFamily = Serif, fontSize = 22.sp, lineHeight = 26.sp, color = TextMain)
        Text(tv.status, fontSize = 13.sp, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
        tv.plan?.let { Text(it, fontSize = 13.sp, lineHeight = 19.sp, color = TextMain, modifier = Modifier.padding(top = 10.dp)) }
        tv.latest?.let { Text("Last check-in: $it", fontSize = 13.sp, lineHeight = 19.sp, color = TextMuted, modifier = Modifier.padding(top = 8.dp)) }
        val live = tv.task.state == com.ajstudio.pomodecklauncher.domain.TaskState.ACTIVE || tv.task.state == com.ajstudio.pomodecklauncher.domain.TaskState.PAUSED
        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tv.ask?.let { a ->
                Chip("Do it", true) { vm.doStep(a.id, skip = false) }
                Chip("Skip", false) { vm.doStep(a.id, skip = true) }
            }
            if (live) {
                val paused = tv.task.state == com.ajstudio.pomodecklauncher.domain.TaskState.PAUSED
                Chip(if (paused) "Resume" else "Pause", false) { vm.pauseTask(tv.task.id, !paused) }
                Chip("Stop", false) { vm.stopTask(tv.task.id) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Builder(apps: List<AppEntry>, onSave: (Helper) -> Unit, onCancel: () -> Unit) {
    var hour by remember { mutableStateOf(22) }
    var minute by remember { mutableStateOf(0) }
    var days by remember { mutableStateOf(Days.WEEKDAYS) }
    var action by remember { mutableStateOf(HelperAction.SAY) }
    var line by remember { mutableStateOf("Good night. Time to wind down.") }
    var app by remember { mutableStateOf<AppEntry?>(null) }
    var picking by remember { mutableStateOf(false) }

    val draft = Helper(0, hour, minute, days, action, if (action == HelperAction.ASK_REST) app?.label.orEmpty() else line.trim(),
        if (action == HelperAction.ASK_REST) app?.component?.packageName else null)
    val ok = Helpers.valid(draft)

    Label("Reads as")
    Text(if (ok) Helpers.sentence(draft) else "Pick a time, days and what Pomo does.", fontFamily = Serif, fontSize = 26.sp, lineHeight = 31.sp, color = TextMain)

    Label("At")
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Stepper("%02d".format(hour), { hour = (hour + 1) % 24 }, { hour = (hour + 23) % 24 })
            Text(" : ", fontFamily = Mono, fontSize = 22.sp, color = TextMuted)
            Stepper("%02d".format(minute), { minute = (minute + 5) % 60 }, { minute = (minute + 55) % 60 })
        }
    }

    Label("On")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Every day", days == Days.ALL) { days = Days.ALL }
        Chip("Weekdays", days == Days.WEEKDAYS) { days = Days.WEEKDAYS }
        Chip("Weekends", days == Days.WEEKEND) { days = Days.WEEKEND }
    }
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DayOfWeek.entries.forEach { d ->
            Chip(d.name.take(1) + d.name.drop(1).take(2).lowercase(), d in days) { days = if (d in days) days - d else days + d }
        }
    }

    Label("Pomo will")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Say a line", action == HelperAction.SAY) { action = HelperAction.SAY }
        Chip("Show a card", action == HelperAction.CARD) { action = HelperAction.CARD }
        Chip("Ask to rest an app", action == HelperAction.ASK_REST) { action = HelperAction.ASK_REST }
    }
    Spacer(Modifier.height(12.dp))
    if (action == HelperAction.ASK_REST) {
        Card(Modifier.clickable { picking = true }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(app?.label ?: "Choose an app", fontSize = 15.sp, color = if (app == null) TextMuted else TextMain, modifier = Modifier.weight(1f))
                Text("Change", fontFamily = Mono, fontSize = 11.sp, color = TextMuted)
            }
        }
        Spacer(Modifier.height(6.dp))
        Body("Pomo only asks. You choose whether the app rests.", TextMuted, 13)
    } else {
        Card {
            BasicTextField(
                value = line, onValueChange = { line = it.take(120) },
                textStyle = TextStyle(color = TextMain, fontSize = 15.sp, fontFamily = Sans),
                cursorBrush = SolidColor(Green), modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    Spacer(Modifier.height(24.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton("Cancel", primary = false, onClick = onCancel)
        if (ok) PillButton("Add helper") { onSave(draft) }
        else Text("Add helper", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMuted,
            modifier = Modifier.border(1.dp, Separator, RoundedCornerShape(99.dp)).padding(horizontal = 18.dp, vertical = 11.dp))
    }

    if (picking) AppPicker(apps, onPick = { app = it; picking = false }, onDismiss = { picking = false })
}

@Composable
private fun Stepper(value: String, up: () -> Unit, down: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("+", fontFamily = Mono, fontSize = 20.sp, color = TextMuted, modifier = Modifier.clickable(onClick = up).padding(horizontal = 18.dp, vertical = 6.dp))
        Text(value, fontFamily = Serif, fontSize = 40.sp, color = TextMain)
        Text("-", fontFamily = Mono, fontSize = 20.sp, color = TextMuted, modifier = Modifier.clickable(onClick = down).padding(horizontal = 18.dp, vertical = 6.dp))
    }
}

@Composable
private fun AppPicker(apps: List<AppEntry>, onPick: (AppEntry) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().height(440.dp).background(Surface1, RoundedCornerShape(24.dp)).padding(16.dp)) {
            Text("Choose an app", fontFamily = Serif, fontSize = 26.sp, color = TextMain, modifier = Modifier.padding(bottom = 8.dp))
            LazyColumn {
                items(apps.sortedBy { it.label.lowercase() }, key = { it.key }) { a ->
                    Text(a.label, fontSize = 15.sp, color = TextMain, modifier = Modifier.fillMaxWidth().clickable { onPick(a) }.padding(vertical = 12.dp))
                }
            }
        }
    }
}

// --- Look ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookPage(look: LookPrefs, hauntedCount: Int, hidden: List<AppEntry>, isHome: Boolean, vm: HomeViewModel) {
    Page {
        if (com.ajstudio.pomodecklauncher.domain.HomePrompt.deckRow(isHome)) {
            Card(Modifier.padding(bottom = 12.dp)) {
                ValueRow("Home app") { PillButton("Make it home") { vm.requestHome() } }
                Body("PomoDeck is not your home app yet. Your phone asks you first, and you can change it back in its settings.", TextMuted, 13)
            }
        }
        Card(Modifier.padding(bottom = 12.dp)) {
            ValueRow(com.ajstudio.pomodecklauncher.domain.OnboardingCopy.NAME_ROW) { PomoNameField(vm) }
            Rule()
            ValueRow(com.ajstudio.pomodecklauncher.domain.OnboardingCopy.REPLAY_TITLE) { PillButton("Replay", primary = false) { vm.onReplayIntro?.invoke() } }
            Body(com.ajstudio.pomodecklauncher.domain.OnboardingCopy.REPLAY_SUB, TextMuted, 13)
        }
        Card {
            ValueRow("Home layout") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Sections", look.layout == com.ajstudio.pomodecklauncher.domain.HomeLayout.SECTIONS) { vm.setLook(look.copy(layout = com.ajstudio.pomodecklauncher.domain.HomeLayout.SECTIONS)) }
                    Chip("Grid", look.layout == com.ajstudio.pomodecklauncher.domain.HomeLayout.GRID) { vm.setLook(look.copy(layout = com.ajstudio.pomodecklauncher.domain.HomeLayout.GRID)) }
                }
            }
            if (look.layout == com.ajstudio.pomodecklauncher.domain.HomeLayout.SECTIONS) {
                Rule()
                ValueRow("Apps on page one") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(4, 6, 8, 10, 12).forEach { n -> Chip("$n", look.sectionCap == n) { vm.setLook(look.copy(sectionCap = n)) } }
                    }
                }
            }
            Rule()
            ValueRow("Icon style") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("One colour", look.icons == IconStyle.ONE_COLOUR) { vm.setLook(look.copy(icons = IconStyle.ONE_COLOUR)) }
                    Chip("Original", look.icons == IconStyle.ORIGINAL) { vm.setLook(look.copy(icons = IconStyle.ORIGINAL)) }
                }
            }
            Rule()
            ValueRow("Columns") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("4", look.columns == 4) { vm.setLook(look.copy(columns = 4)) }
                    Chip("5", look.columns == 5) { vm.setLook(look.copy(columns = 5)) }
                }
            }
            Rule()
            ValueRow("Pomo sits on the") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Right", look.side == Side.RIGHT) { vm.setLook(look.copy(side = Side.RIGHT)) }
                    Chip("Left", look.side == Side.LEFT) { vm.setLook(look.copy(side = Side.LEFT)) }
                }
            }
            Rule()
            ValueRow("Apps you stopped using") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Fade", look.ghosts == GhostMode.FADE) { vm.setLook(look.copy(ghosts = GhostMode.FADE)) }
                    Chip("Leave", look.ghosts == GhostMode.LEAVE) { vm.setLook(look.copy(ghosts = GhostMode.LEAVE)) }
                }
            }
            Rule()
            ValueRow("Halloween ghost style") { Toggle(look.halloween) { vm.setLook(look.copy(halloween = it)) } }
            Rule()
            ValueRow("Show clock") { Toggle(look.showClock) { vm.setLook(look.copy(showClock = it)) } }
            Rule()
            ValueRow("Show date") { Toggle(look.showDate) { vm.setLook(look.copy(showDate = it)) } }
        }
        Spacer(Modifier.height(8.dp))
        Body("Ghost style makes faded apps drift and show an outline. Off keeps them plain. Hold the clock on home to hide it. With both off, your apps move up.", TextMuted, 13)
        Label("Haunting")
        Body(if (hauntedCount == 0) "Nothing is haunted right now." else "$hauntedCount haunted ${if (hauntedCount == 1) "app" else "apps"}. You can always open them with Open anyway.", TextMuted)
        Spacer(Modifier.height(12.dp))
        PillButton("Turn off all haunting", primary = false) { vm.turnOffHaunting() }
        Label("Hidden apps")
        if (hidden.isEmpty()) Body("Nothing is hidden. Hold an app, tap More, then Hide. Hidden apps leave home and search but always show here.", TextMuted, 13)
        else Card {
            hidden.forEachIndexed { i, a ->
                if (i > 0) Rule()
                ValueRow(a.label) { PillButton("Unhide", primary = false) { vm.unhide(a.key) } }
            }
        }
        Label("Backup")
        Body("Save how home is arranged to a file, or bring it back. The file holds app order, favourites, hidden apps, how home looks and drawn widgets that use no connection. Never usage, chats or keys.", TextMuted, 13)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Save to a file", primary = false) { vm.onPickExport?.invoke() }
            PillButton("Restore from a file", primary = false) { vm.onPickImport?.invoke() }
        }
        val note by vm.backupNote.collectAsStateWithLifecycle()
        androidx.compose.runtime.LaunchedEffect(note) { if (note != null) { kotlinx.coroutines.delay(15_000); vm.backupNote.value = null } }
        note?.let { Spacer(Modifier.height(10.dp)); Body(it, Green, 14) }
    }
}

// --- Memory ---

@Composable
private fun MemoryPage(deck: DeckState, vm: HomeViewModel) {
    var editing by remember { mutableStateOf<MemRow?>(null) }
    Page {
        Card {
            ValueRow("Let Pomo learn from my week") { Toggle(deck.learn) { vm.setLearn(it) } }
            Body("On: Pomo notes which suggestions you accept or skip. Off: it stops learning and ignores what it learned.", TextMuted, 13)
        }
        deck.memory.forEach { g ->
            Label(g.title)
            if (g.rows.isEmpty()) Body("Nothing here yet.", TextMuted, 14)
            g.rows.forEach { r ->
                Column(Modifier.fillMaxWidth().clickable { editing = r }.padding(vertical = 10.dp)) {
                    Body(r.text)
                    Text(r.source, fontFamily = Mono, fontSize = 11.sp, color = TextMuted, modifier = Modifier.padding(top = 3.dp))
                }
                Rule()
            }
        }
        Spacer(Modifier.height(8.dp))
        Body("Tap a line to edit or forget it. Tell Pomo \u201Cremember: ...\u201D in search to add one.", TextMuted, 13)
    }
    editing?.let { r ->
        var text by remember(r.id) { mutableStateOf(r.text) }
        Dialog(onDismissRequest = { editing = null }) {
            Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(20.dp)) {
                Text(if (r.editable) "Edit" else "Learned", fontFamily = Serif, fontSize = 26.sp, color = TextMain)
                Spacer(Modifier.height(12.dp))
                if (r.editable) {
                    Box(Modifier.fillMaxWidth().background(Surface2, RoundedCornerShape(14.dp)).padding(14.dp)) {
                        BasicTextField(text, { text = it.take(300) }, textStyle = TextStyle(color = TextMain, fontSize = 15.sp, fontFamily = Sans),
                            cursorBrush = SolidColor(Green), modifier = Modifier.fillMaxWidth())
                    }
                } else Body(r.text)
                Spacer(Modifier.height(16.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (r.editable) PillButton("Save") { vm.editMemory(r.id, text); editing = null }
                    PillButton("Forget it", primary = false) { vm.forgetMemory(r.id); editing = null }
                    PillButton("Cancel", primary = false) { editing = null }
                }
            }
        }
    }
}

// --- Privacy ---

/** Opt-in switches for Pomo. The floating Pomo is off until the person turns it on here. */
@Composable
private fun PomoSwitchesSection(deck: DeckState, vm: HomeViewModel) {
    var askedPermission by remember { mutableStateOf(false) }
    val maker = android.os.Build.MANUFACTURER.lowercase()
    val xiaomi = maker.contains("xiaomi") || maker.contains("redmi") || maker.contains("poco")
    Label("Pomo switches")
    Card {
        ValueRow(VoiceCopy.SPEAK_TITLE) { Toggle(deck.speak) { vm.setSpeak(it) } }
        Body(if (deck.speak) VoiceCopy.SPEAK_ON else VoiceCopy.SPEAK_OFF, TextMuted, 13)
        Spacer(Modifier.height(12.dp))
        Rule()
        Spacer(Modifier.height(12.dp))
        ValueRow(VoiceCopy.LIVE_TITLE) { Toggle(deck.live) { vm.setLive(it) } }
        Body(if (deck.live) VoiceCopy.LIVE_ON else VoiceCopy.LIVE_OFF, TextMuted, 13)
        deck.liveNote?.let { Spacer(Modifier.height(6.dp)); Body(it, TextMuted, 13) }
        Spacer(Modifier.height(12.dp))
        Rule()
        Spacer(Modifier.height(12.dp))
        ValueRow(VoiceCopy.CHECKINS_TITLE) { Toggle(deck.checkins) { vm.setCheckins(it) } }
        Body(if (deck.checkins) VoiceCopy.CHECKINS_LINE else VoiceCopy.CHECKINS_OFF, TextMuted, 13)
        if (!deck.usageAccess) Body(VoiceCopy.CHECKINS_NEEDS_ACCESS, Green, 13)
        Spacer(Modifier.height(12.dp))
        Rule()
        Spacer(Modifier.height(12.dp))
        ValueRow(com.ajstudio.pomodecklauncher.overlay.OverlayCopy.SWITCH_TITLE) {
            Toggle(deck.overlay) { askedPermission = it; vm.setOverlay(it) }
        }
        Body(if (deck.overlay) com.ajstudio.pomodecklauncher.overlay.OverlayCopy.SWITCH_ON else com.ajstudio.pomodecklauncher.overlay.OverlayCopy.SWITCH_OFF, TextMuted, 13)
        if (askedPermission && !deck.overlay) {
            Spacer(Modifier.height(8.dp))
            Body(com.ajstudio.pomodecklauncher.overlay.OverlayCopy.ASK_PERMISSION, TextMuted, 13)
        }
        if (xiaomi) {
            Spacer(Modifier.height(8.dp))
            Body(com.ajstudio.pomodecklauncher.overlay.OverlayCopy.PHONE_STEPS, TextMuted, 13)
        }
        Spacer(Modifier.height(12.dp))
        Body(VoiceCopy.CHIP_LINE, TextMuted, 13)
    }
}


@Composable
private fun PrivacyPage(deck: DeckState, vm: HomeViewModel) {
    var confirm by remember { mutableStateOf(false) }
    var connections by remember { mutableStateOf(false) }
    var seeSent by remember { mutableStateOf(false) }
    Page {
        Label("Stays on this phone")
        PrivacyCopy.onPhone.forEach { line ->
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 7.dp).size(7.dp).background(Green, CircleShape))
                Spacer(Modifier.width(12.dp))
                Body(line)
            }
        }
        Label("May use the cloud")
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(top = 7.dp).size(7.dp).background(CloudBlue, CircleShape))
            Spacer(Modifier.width(12.dp))
            Body(PrivacyCopy.CLOUD)
        }
        Label("Widgets and connections")
        PrivacyCopy.widgetLines.forEach { line ->
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 7.dp).size(7.dp).background(CloudBlue, CircleShape))
                Spacer(Modifier.width(12.dp))
                Body(line)
            }
        }
        Label("What is stored now")
        Card {
            PrivacyCopy.countLines(deck.counts).forEachIndexed { i, (name, n) ->
                if (i > 0) Rule()
                ValueRow(name) { Text(n.toString(), fontFamily = Mono, fontSize = 14.sp, color = TextMuted) }
            }
        }
        Label("Usage summary")
        Card {
            ValueRow(CloudSummary.TITLE) { Toggle(deck.cloudSummary) { vm.setCloudSummary(it) } }
            Body(if (deck.cloudSummary) CloudSummary.ON else CloudSummary.OFF, TextMuted, 13)
            Spacer(Modifier.height(10.dp))
            Rule()
            ValueRow(CloudSummary.SEE, onClick = { seeSent = true }) {
                Text("Open", fontFamily = Mono, fontSize = 12.sp, color = Green)
            }
        }
        Label("Usage access")
        Card {
            ValueRow(if (deck.usageAccess) "On. Used for ghost apps and your week." else "Off. Ghost apps and your week stay empty.", onClick = { vm.openUsageAccess() }) {
                Text(if (deck.usageAccess) "Manage" else "Turn on", fontFamily = Mono, fontSize = 12.sp, color = Green)
            }
        }
        Label("Widget connections")
        Card {
            ValueRow("Services your widgets read numbers from. Keys stay on this phone.", onClick = { connections = true }) {
                Text("Manage", fontFamily = Mono, fontSize = 12.sp, color = Green)
            }
        }
        PomoSwitchesSection(deck, vm)
        Spacer(Modifier.height(28.dp))
        PillButton("Delete everything on this phone", primary = false) { confirm = true }
    }
    if (connections) ConnectionsDialog { connections = false }
    if (seeSent) {
        val sent by androidx.compose.runtime.produceState<String?>(null) { value = vm.cloudSummaryPreview() }
        Dialog(onDismissRequest = { seeSent = false }) {
            Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(20.dp)) {
                Text(CloudSummary.SEE, fontFamily = Serif, fontSize = 26.sp, color = TextMain)
                Spacer(Modifier.height(10.dp))
                Body(CloudSummary.SEE_NOTE, TextMuted, 13)
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().background(Surface2, RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Text(sent ?: "...", fontFamily = Mono, fontSize = 12.sp, color = TextMain)
                }
                Spacer(Modifier.height(18.dp))
                PillButton(CloudSummary.CLOSE) { seeSent = false }
            }
        }
    }
    if (confirm) {
        Dialog(onDismissRequest = { confirm = false }) {
            Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(20.dp)) {
                Text("Delete everything?", fontFamily = Serif, fontSize = 26.sp, color = TextMain)
                Spacer(Modifier.height(10.dp))
                Body(PrivacyCopy.DELETE_WARNING, TextMuted, 14)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Delete", primary = false) { vm.deleteAll(); confirm = false }
                    PillButton("Keep it") { confirm = false }
                }
            }
        }
    }
}

// --- Notification note (opt in) ---

@Composable
private fun NotifSection(digest: DigestViewModel, apps: List<AppEntry>) {
    val ui by digest.ui.collectAsStateWithLifecycle()
    var primer by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) { digest.refresh(apps) }
    androidx.compose.runtime.LaunchedEffect(ui.view, ui.on, ui.selected) { saved = digest.savedCount() }
    Label(NotifCopy.ROW_TITLE)
    Card {
        ValueRow(NotifCopy.ROW_TITLE) { Toggle(ui.on) { if (it) primer = true else digest.setOn(false, apps) } }
        Body(when { !ui.on -> NotifCopy.ROW_OFF; !ui.access -> NotifCopy.ROW_WAITING; else -> NotifCopy.ROW_ON }, TextMuted, 13)
        if (ui.on && !ui.access) { Spacer(Modifier.height(10.dp)); PillButton(NotifCopy.OPEN_SETTINGS) { digest.openAccessSettings() } }
        if (ui.on) {
            Spacer(Modifier.height(10.dp)); Rule()
            ValueRow(NotifCopy.APPS_TITLE, onClick = { picking = true }) { Text(NotifCopy.CHOOSE, fontFamily = Mono, fontSize = 12.sp, color = Green) }
            val names = apps.filter { it.component.packageName in ui.selected }.map { it.label }.sorted()
            Body(if (names.isEmpty()) NotifCopy.APPS_NONE else names.joinToString(", "), TextMuted, 13)
            Spacer(Modifier.height(10.dp)); Rule()
            ValueRow("$saved saved on this phone, kept 48 hours") { PillButton(NotifCopy.DELETE, primary = false) { digest.deleteSaved(apps) } }
            Body(NotifCopy.SEEN_NOTE, TextMuted, 12)
        }
    }
    if (primer) {
        Dialog(onDismissRequest = { primer = false }) {
            Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(20.dp)) {
                Text(NotifCopy.PRIMER_TITLE, fontFamily = Serif, fontSize = 26.sp, lineHeight = 30.sp, color = TextMain)
                Spacer(Modifier.height(10.dp))
                Body(NotifCopy.PRIMER_BODY, TextMuted, 14)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(NotifCopy.PRIMER_NO, primary = false) { primer = false }
                    PillButton(NotifCopy.PRIMER_YES) {
                        primer = false
                        digest.setOn(true, apps)
                        if (!ui.access) digest.openAccessSettings()
                    }
                }
            }
        }
    }
    if (picking) {
        var chosen by remember { mutableStateOf(ui.selected) }
        val sorted = remember(apps) { apps.sortedBy { it.label.lowercase() } }
        val byPkg = remember(apps) { apps.associateBy { it.component.packageName } }
        val suggested = ui.suggest.mapNotNull { byPkg[it] }
        Dialog(onDismissRequest = { picking = false }) {
            Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(24.dp)).padding(20.dp)) {
                Text(NotifCopy.APPS_TITLE, fontFamily = Serif, fontSize = 26.sp, color = TextMain)
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    if (suggested.isNotEmpty()) {
                        item { Label(NotifCopy.APPS_SUGGEST) }
                        items(suggested, key = { "s" + it.key }) { a ->
                            val pkg = a.component.packageName
                            ValueRow(a.label) { Toggle(pkg in chosen) { on -> chosen = if (on) chosen + pkg else chosen - pkg } }
                        }
                    }
                    item { Label(NotifCopy.APPS_ALL) }
                    items(sorted, key = { it.key }) { a ->
                        val pkg = a.component.packageName
                        ValueRow(a.label) { Toggle(pkg in chosen) { on -> chosen = if (on) chosen + pkg else chosen - pkg } }
                    }
                }
                Spacer(Modifier.height(14.dp))
                PillButton(NotifCopy.APPS_DONE) { digest.setApps(chosen, apps); picking = false }
            }
        }
    }
}
