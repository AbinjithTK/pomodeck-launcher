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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ajstudio.pomodecklauncher.domain.AppDetail
import com.ajstudio.pomodecklauncher.domain.AppTotal
import com.ajstudio.pomodecklauncher.domain.ChartMath
import com.ajstudio.pomodecklauncher.domain.LimitCopy
import com.ajstudio.pomodecklauncher.domain.PageFacts
import com.ajstudio.pomodecklauncher.domain.PagesData
import java.time.format.TextStyle
import java.util.Locale

private fun min(ms: Long) = ((ms + 30_000) / 60_000).toInt()
private fun dur(ms: Long) = ChartMath.duration(min(ms))

@Composable
private fun UPill(label: String, primary: Boolean = true, selected: Boolean = false, onClick: () -> Unit) =
    Box(
        Modifier.heightIn(min = 48.dp).clickable(onClick = onClick)
            .then(if (primary || selected) Modifier.background(Green, RoundedCornerShape(99.dp)) else Modifier.border(1.dp, Separator, RoundedCornerShape(99.dp)))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (primary || selected) Bg else TextMain) }

@Composable
private fun UCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(20.dp)).border(1.dp, Separator, RoundedCornerShape(20.dp)).padding(16.dp)) { content() }

@Composable
private fun ULabel(text: String) =
    Text(text.uppercase(), fontFamily = Mono, fontSize = 12.sp, color = TextMuted, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))

/** Pomo's reading of a page: a live sentence when the AI writes one, the plain fact line until then. The chip says where it came from. */
@Composable
private fun ReadingCard(vm: UsageViewModel, key: String, facts: Map<String, String>, pkg: String? = null) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(key, facts["line"]) { vm.read(key, facts, pkg) }
    val r = ui.readings[key]
    val text = r?.text ?: facts["line"].orEmpty()
    if (text.isBlank()) return
    UCard {
        Text("POMO", fontFamily = Mono, fontSize = 12.sp, color = PomoRed, letterSpacing = 2.sp)
        Spacer(Modifier.height(8.dp))
        Text(text, fontFamily = Serif, fontSize = 17.sp, lineHeight = 24.sp, color = TextMain)
        Spacer(Modifier.height(6.dp))
        Text(r?.chip ?: "facts", fontFamily = Mono, fontSize = 12.sp, color = TextMuted, modifier = Modifier.align(Alignment.End))
    }
}

@Composable
private fun AppRow(a: AppTotal, total: Long, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick).padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(a.label, fontSize = 16.sp, color = TextMain, modifier = Modifier.weight(1f))
            Text("${min(a.ms)} min", fontFamily = Mono, fontSize = 13.sp, color = TextMain)
        }
        Spacer(Modifier.height(6.dp))
        ShareBar(if (total > 0) a.ms.toFloat() / total else 0f)
        Text(if (a.opens == 1) "1 open" else "${a.opens} opens", fontSize = 12.sp, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
    }
}

/**
 * Today, 7 days and Patterns, plus a page per app. Everything is read from this phone and drawn on a Canvas.
 * No Usage access shows a primer with Not now; no data yet shows a plain note.
 */
@Composable
fun UsageScreen(
    vm: UsageViewModel, limits: LimitsViewModel, isHaunted: (String) -> Boolean, onHaunt: (String, Boolean) -> Unit, onClose: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.load(); limits.refresh() }
    BackHandler { if (detail != null) detail = null else onClose() }
    Box(Modifier.fillMaxSize().background(Bg).grainBackground()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("USAGE", fontFamily = Mono, fontSize = 12.sp, color = TextMuted, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                Box(Modifier.heightIn(min = 48.dp).clickable { if (detail != null) detail = null else onClose() }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(if (detail != null) "Back" else "Close", fontFamily = Mono, fontSize = 12.sp, color = TextMuted)
                }
            }
            Text("Your screen time", fontFamily = Serif, fontSize = 36.sp, lineHeight = 40.sp, color = TextMain, modifier = Modifier.padding(horizontal = 24.dp))
            Text("Worked out on this phone. Sent only if you turn on the usage summary.", fontSize = 13.sp, color = TextMuted, modifier = Modifier.padding(start = 24.dp, top = 4.dp, bottom = 8.dp))
            val p = ui.pages
            when {
                !ui.loaded -> Spacer(Modifier.height(1.dp))
                !ui.hasAccess -> Column(Modifier.padding(horizontal = 24.dp)) {
                    UCard {
                        Text(LimitCopy.NEEDS_ACCESS, fontSize = 14.sp, color = TextMain)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            UPill("Turn on Usage access") { vm.openAccess() }
                            UPill("Not now", primary = false, onClick = onClose)
                        }
                    }
                }
                p == null || !p.hasData -> Column(Modifier.padding(horizontal = 24.dp)) {
                    UCard { Text("Nothing to show yet. It fills in as you use your phone.", fontSize = 14.sp, color = TextMuted) }
                }
                else -> {
                    if (detail == null) Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Today", "7 days", "Patterns").forEachIndexed { i, t -> UPill(t, primary = false, selected = tab == i) { tab = i } }
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                        val d = detail
                        when {
                            d != null -> AppPage(vm, limits, p, d, isHaunted, onHaunt)
                            tab == 0 -> TodayPage(vm, p) { detail = it }
                            tab == 1 -> WeekPage(vm, p) { detail = it }
                            else -> PatternsPage(vm, p)
                        }
                        Spacer(Modifier.height(32.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayPage(vm: UsageViewModel, p: PagesData, open: (String) -> Unit) {
    val nowHour = java.time.Instant.ofEpochMilli(p.now).atZone(p.zone).hour
    var picked by remember { mutableStateOf<Int?>(null) }
    Text(dur(p.todayMs), fontFamily = Serif, fontSize = 44.sp, lineHeight = 48.sp, color = TextMain)
    p.usualByNowMs?.let { Text("Usual by now: ${dur(it)}", fontSize = 13.sp, color = TextMuted) }
    Spacer(Modifier.height(12.dp))
    ReadingCard(vm, "today", PageFacts.today(p))
    ULabel("By the hour")
    val busiest = p.hoursToday.indices.maxByOrNull { p.hoursToday[it] } ?: 0
    UCard {
        HourStrip(p.hoursToday, nowHour, describe = "Today by hour. Busiest at ${ChartMath.clock(busiest)}, ${min(p.hoursToday[busiest])} minutes.", onPick = { picked = it })
        Spacer(Modifier.height(6.dp))
        Text(picked?.let { "${ChartMath.clock(it)}: ${min(p.hoursToday[it])} min" } ?: "Press a bar for the hour. Shaded hours are late night.", fontSize = 12.sp, color = TextMuted)
    }
    ULabel("Today")
    val t = p.today
    UCard {
        Text("${t.opens} opens, ${t.checks} quick checks", fontSize = 14.sp, color = TextMain)
        p.longestToday?.let { Text("Longest session: ${it.label}, ${min(it.ms)} min", fontSize = 14.sp, color = TextMain, modifier = Modifier.padding(top = 4.dp)) }
        if (t.pickups > 0) Text("Phone pickups: about ${t.pickups}", fontSize = 14.sp, color = TextMain, modifier = Modifier.padding(top = 4.dp))
    }
    ULabel("Top apps")
    UCard {
        if (p.topToday.isEmpty()) Text("Nothing yet today.", fontSize = 14.sp, color = TextMuted)
        p.topToday.take(8).forEach { AppRow(it, p.todayMs) { open(it.pkg) } }
    }
}

@Composable
private fun WeekPage(vm: UsageViewModel, p: PagesData, open: (String) -> Unit) {
    var sel by remember { mutableIntStateOf(p.days.lastIndex) }
    Text(dur(p.weekMs), fontFamily = Serif, fontSize = 44.sp, lineHeight = 48.sp, color = TextMain)
    Text("About ${dur(p.weekMs / 7)} a day", fontSize = 13.sp, color = TextMuted)
    Spacer(Modifier.height(12.dp))
    ReadingCard(vm, "week", PageFacts.week(p))
    ULabel("Last 7 days")
    val vals = p.days.map { it.ms }
    UCard {
        DayBars(vals, sel, p.weekMs / 7, describe = "Seven days. Today ${dur(p.todayMs)}. Average ${dur(p.weekMs / 7)}.", onSelect = { sel = it })
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            p.days.forEach { Text(it.day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), fontFamily = Mono, fontSize = 12.sp, color = TextMuted, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
        Spacer(Modifier.height(10.dp))
        val day = p.days[sel]
        Text("${day.day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}: ${dur(day.ms)}", fontSize = 14.sp, color = TextMain)
        p.dayTop[day.day].orEmpty().forEach { Text("${it.label}  ${min(it.ms)} min", fontSize = 13.sp, color = TextMuted, modifier = Modifier.padding(top = 2.dp)) }
    }
    ULabel("Against the week before")
    UCard {
        val prev = p.prevWeekMs
        if (prev == null) Text("Fills in after a week.", fontSize = 14.sp, color = TextMuted)
        else Text("Last week ${dur(prev)}. This week ${dur(p.weekMs)}.", fontSize = 14.sp, color = TextMain)
    }
    ULabel("Top apps this week")
    UCard {
        p.topWeek.take(8).forEach { AppRow(it, p.weekMs) { open(it.pkg) } }
    }
}

@Composable
private fun PatternsPage(vm: UsageViewModel, p: PagesData) {
    ReadingCard(vm, "patterns", PageFacts.patterns(p))
    // Your patterns: the top habits from the same sessions, with real numbers and no advice.
    val habits = remember(p) { com.ajstudio.pomodecklauncher.domain.Predict.habits(p.sessions, System.currentTimeMillis(), p.zone, p.label) }
    if (habits.isNotEmpty()) {
        ULabel("Your patterns")
        UCard {
            habits.forEachIndexed { i, h ->
                if (i > 0) Spacer(Modifier.height(12.dp))
                Text(h.label, fontSize = 12.sp, color = TextMuted)
                Text(h.value, fontSize = 15.sp, color = TextMain, fontWeight = FontWeight.Medium)
                Text(h.detail, fontSize = 12.sp, color = TextMuted)
            }
        }
    }
    ULabel("Late night")
    UCard {
        DayBars(p.nights.map { it * 60_000L }, p.nights.lastIndex, null, describe = "Minutes after 11 pm, last ${p.nights.size} nights. Latest ${p.nights.lastOrNull() ?: 0} minutes.", height = 80.dp)
        Text("Minutes between 11 pm and 5 am, last ${p.nights.size} nights", fontSize = 12.sp, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
    }
    ULabel("Repeat opens")
    UCard {
        if (p.bursts.isEmpty()) Text("No app was opened 4 times in 10 minutes this week.", fontSize = 14.sp, color = TextMuted)
        p.bursts.forEach { b ->
            val at = java.time.Instant.ofEpochMilli(b.startMs).atZone(p.zone)
            Text("${b.label}: ${if (b.opens == 1) "1 open" else "${b.opens} opens"} in ${b.spanMin} min, ${at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} %02d:%02d".format(at.hour, at.minute), fontSize = 14.sp, color = TextMain, modifier = Modifier.padding(vertical = 3.dp))
        }
        Spacer(Modifier.height(10.dp))
        DayBars(p.days.map { it.opens.toLong() }, p.days.lastIndex, null, describe = "Opens per day, last 7 days. Today ${p.today.opens}.", height = 70.dp)
        Text("Opens per day", fontSize = 12.sp, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
    }
    ULabel("Long sessions")
    UCard {
        if (p.longSessions.isEmpty()) Text("Nothing yet.", fontSize = 14.sp, color = TextMuted)
        val top = p.longSessions.firstOrNull()?.ms ?: 1L
        p.longSessions.forEach { s ->
            val at = java.time.Instant.ofEpochMilli(s.startMs).atZone(p.zone)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.label, fontSize = 14.sp, color = TextMain, modifier = Modifier.weight(1f))
                Text("${min(s.ms)} min", fontFamily = Mono, fontSize = 12.sp, color = TextMain)
            }
            ShareBar(s.ms.toFloat() / top)
            Text("${at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} %02d:%02d".format(at.hour, at.minute), fontSize = 12.sp, color = TextMuted, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        }
    }
    ULabel("Pickups")
    UCard {
        val have = p.days.count { it.pickups > 0 }
        if (have < 3) Text("Not enough yet.", fontSize = 14.sp, color = TextMuted)
        else {
            DayBars(p.days.map { it.pickups.toLong() }, p.days.lastIndex, p.days.sumOf { it.pickups } / 7L, describe = "Phone pickups per day, about. Today about ${p.today.pickups}.", height = 80.dp)
            Text("About ${p.today.pickups} today. This is an estimate.", fontSize = 12.sp, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun AppPage(vm: UsageViewModel, limits: LimitsViewModel, p: PagesData, pkg: String, isHaunted: (String) -> Boolean, onHaunt: (String, Boolean) -> Unit) {
    val d: AppDetail = remember(p, pkg) { p.app(pkg) }
    val lui by limits.ui.collectAsStateWithLifecycle()
    var asking by remember { mutableStateOf(false) }
    var minutes by remember { mutableIntStateOf(30) }
    var haunted by remember(pkg) { mutableStateOf(isHaunted(pkg)) }
    val current = lui.limits.firstOrNull { it.pkg == pkg }
    Text(d.label, fontFamily = Serif, fontSize = 36.sp, lineHeight = 40.sp, color = TextMain)
    Text("Today ${dur(d.todayMs)}, this week ${dur(d.weekMs)}", fontSize = 13.sp, color = TextMuted)
    Spacer(Modifier.height(12.dp))
    ReadingCard(vm, "app:$pkg", PageFacts.app(d), pkg)
    ULabel("Today by hour")
    UCard { HourStrip(d.hoursToday, java.time.Instant.ofEpochMilli(p.now).atZone(p.zone).hour, describe = "${d.label} today by hour, ${dur(d.todayMs)} in all.") }
    ULabel("Last 7 days")
    UCard { DayBars(d.days, d.days.lastIndex, d.weekMs / 7, describe = "${d.label}, seven days. Today ${dur(d.todayMs)}.", height = 80.dp) }
    ULabel("Numbers")
    UCard {
        Text("Opens today: ${d.opensToday}, quick checks: ${d.checksToday}", fontSize = 14.sp, color = TextMain)
        Text("Longest session today: ${min(d.longestTodayMs)} min", fontSize = 14.sp, color = TextMain, modifier = Modifier.padding(top = 4.dp))
        Text("Average session this week: ${min(d.avgSessionWeekMs)} min", fontSize = 14.sp, color = TextMain, modifier = Modifier.padding(top = 4.dp))
    }
    ULabel("Limit")
    UCard {
        if (asking) {
            Text(LimitCopy.title(d.label, minutes), fontSize = 15.sp, color = TextMain)
            Text(LimitCopy.DETAIL, fontSize = 13.sp, color = TextMuted)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UPill("-5", false) { minutes = (minutes - 5).coerceAtLeast(5) }
                UPill("+5", false) { minutes = (minutes + 5).coerceAtMost(720) }
                UPill("Set limit") { limits.confirmLimit(pkg, minutes); asking = false }
                UPill("Cancel", false) { asking = false }
            }
        } else {
            current?.let { Text("${it.minutes} min a day", fontFamily = Mono, fontSize = 13.sp, color = TextMuted); Spacer(Modifier.height(8.dp)) }
            UPill(if (current != null) "Change limit" else "Set a limit", false) {
                minutes = current?.minutes ?: ((min(d.todayMs).coerceAtLeast(10) / 5) * 5).coerceIn(5, 120); asking = true
            }
        }
        Spacer(Modifier.height(10.dp))
        UPill(if (haunted) "Stop haunting" else "Haunt it", false) { haunted = !haunted; onHaunt(pkg, haunted) }
    }
}
