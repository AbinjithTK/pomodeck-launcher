package com.ajstudio.pomodecklauncher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ajstudio.pomodecklauncher.HomeViewModel
import com.ajstudio.pomodecklauncher.actions.LocalParser
import com.ajstudio.pomodecklauncher.ai.HybridAi
import com.ajstudio.pomodecklauncher.ai.LiveAi
import com.ajstudio.pomodecklauncher.ai.Pomo
import com.ajstudio.pomodecklauncher.data.Ghosts
import com.ajstudio.pomodecklauncher.data.HomeRole
import com.ajstudio.pomodecklauncher.data.ObGate
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.data.TaskNotifier
import com.ajstudio.pomodecklauncher.domain.CheckItem
import com.ajstudio.pomodecklauncher.domain.ChecklistState
import com.ajstudio.pomodecklauncher.domain.LineKind
import com.ajstudio.pomodecklauncher.domain.Mood
import com.ajstudio.pomodecklauncher.domain.ObLine
import com.ajstudio.pomodecklauncher.domain.ObStep
import com.ajstudio.pomodecklauncher.domain.Onboarding
import com.ajstudio.pomodecklauncher.domain.OnboardingCopy
import com.ajstudio.pomodecklauncher.domain.OnboardingLine
import com.ajstudio.pomodecklauncher.domain.OnboardingPrompt
import com.ajstudio.pomodecklauncher.domain.Primer
import com.ajstudio.pomodecklauncher.label
import com.ajstudio.pomodecklauncher.ai.Source
import com.ajstudio.pomodecklauncher.overlay.OverlayControl
import com.ajstudio.pomodecklauncher.overlay.OverlayState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** What a tapped chip on screen 6 produced. [consentFor] is set while "Send just this question?" waits for the person. */
data class ObAnswer(val text: String? = null, val chip: String? = null, val busy: Boolean = false, val consentFor: OnboardingCopy.Chip? = null)

enum class RowState { PENDING, DONE, SKIPPED }
data class ObRow(val text: String, val state: RowState)

data class ObUi(
    val decided: Boolean = false,
    val visible: Boolean = false,
    val replay: Boolean = false,
    val step: ObStep = ObStep.HELLO,
    val reached: ObStep = ObStep.HELLO,
    val steps: List<ObStep> = ObStep.values().toList(),
    val nameText: String = "",
    val nameReacted: Boolean = false,
    /** The line in Pomo's bubble on the current screen, and the chip that says who wrote it (null for a plain line). */
    val bubble: String? = null,
    val bubbleChip: String? = null,
    val bubbleBusy: Boolean = false,
    val goalTaps: List<String> = emptyList(),
    val goalLine: String? = null,
    val goalChip: String? = null,
    val favs: List<String>? = null,
    val favNote: String? = null,
    val answer: ObAnswer = ObAnswer(),
    val answered: Boolean = false,
    val chased: Boolean = false,
    val hauntLine: String? = null,
    val primers: List<Primer> = emptyList(),
    val primerIdx: Int = 0,
    val primerOk: Boolean = false,
    val awaiting: Boolean = false,
    val rows: List<ObRow> = emptyList(),
    val homeReady: Boolean = false,
    val homeChanged: Boolean = false,
    val homeLine: String? = null,
    val homeChip: String? = null,
    val homeFailed: Boolean = false,
    val skippedAny: Boolean = false,
) {
    val name: String get() = Onboarding.cleanName(nameText)
    val mood: Mood get() = Onboarding.moodFor(goalTaps)
}

/** The first-run flow. State survives rotation here and process death through the `ob.` keys. All lines are on the phone. */
class OnboardingViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val store = SqliteUsageStore.get(app)
    private val _ui = MutableStateFlow(ObUi())
    val ui: StateFlow<ObUi> = _ui
    private var home: HomeViewModel? = null

    private val _check = MutableStateFlow<List<CheckItem>?>(null)
    /** The checklist on the real home. Null while hidden, done or not yet read. */
    val checklist: StateFlow<List<CheckItem>?> = _check

    fun bind(h: HomeViewModel) {
        if (home != null) return
        home = h
        viewModelScope.launch {
            val pending = withContext(Dispatchers.IO) { ObGate.pending(store) }
            if (pending) load(replay = false)
            h.onboarding = pending
            _ui.value = _ui.value.copy(decided = true, visible = pending)
            if (pending) withContext(Dispatchers.IO) { if (store.meta(Onboarding.STARTED) == null) store.setMeta(Onboarding.STARTED, System.currentTimeMillis().toString()) }
        }
    }

    private suspend fun load(replay: Boolean) {
        val s = withContext(Dispatchers.IO) {
            listOf(store.meta(Onboarding.NAME), store.meta(Onboarding.GOALS), store.meta(Onboarding.FAV_PKGS), store.meta(Onboarding.REACHED), store.meta(Onboarding.STEP))
        }
        val goals = s[1]?.split(',')?.filter { g -> OnboardingCopy.GOALS.any { it.id == g } }.orEmpty()
        val name = s[0]?.takeIf { it != Onboarding.DEFAULT_NAME }.orEmpty()
        val favs = if (replay) null else s[2]?.split(',')?.filter { it.isNotBlank() }
        val reachedN = s[3]?.toIntOrNull()?.takeIf { it in 1..9 }?.let { ObStep.values()[it - 1] } ?: ObStep.HELLO
        val reached = if (replay) ObStep.HOME else reachedN
        _ui.value = _ui.value.copy(replay = replay, nameText = name, goalTaps = goals, favs = favs, reached = reached)
        val steps = computeSteps()
        val step = if (replay) ObStep.HELLO else Onboarding.resumeStep({ if (it == Onboarding.STEP) s[4] else null }, steps)
        _ui.value = _ui.value.copy(steps = steps, step = step, reached = Onboarding.reached(reached, step))
    }

    /** Deck: Replay intro. Clears only the done mark and the step; answers stay and fill the screens. */
    fun replay() {
        val h = home ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                store.clearMeta(Onboarding.DONE); store.clearMeta(Onboarding.STEP); store.clearMeta(Onboarding.CHECKLIST_HIDDEN)
                store.clearMeta(Onboarding.SKIP_PREFIX); store.clearMeta(Onboarding.FAV_SKIP)
            }
            _ui.value = ObUi(decided = true)
            load(replay = true)
            h.onboarding = true
            _ui.value = _ui.value.copy(visible = true, decided = true)
            _check.value = null
        }
    }

    // --- the real state a primer or a step depends on ---

    private fun skipped(): Set<String> = Primer.values().map { it.id }.filter { store.meta(Onboarding.SKIP_PREFIX + it) == "1" }.toSet()

    private fun hasOverlay() = OverlayControl.canDraw(ctx) && OverlayState.isOn(store::meta)

    private fun granted(p: Primer): Boolean = when (p) {
        Primer.HOME -> HomeRole.isHome(ctx)
        Primer.USAGE -> Ghosts.hasAccess(ctx)
        Primer.OVERLAY -> OverlayControl.canDraw(ctx)
        Primer.NOTIF -> TaskNotifier.granted(ctx)
        Primer.MIC -> home?.hasMic?.invoke() == true
    }

    private fun primersNow(goals: Set<String>) = Onboarding.primers(
        goals, HomeRole.isHome(ctx), Ghosts.hasAccess(ctx), hasOverlay(), TaskNotifier.granted(ctx),
        android.os.Build.VERSION.SDK_INT, home?.hasMic?.invoke() == true, skipped(),
    )

    private fun computeSteps(): List<ObStep> {
        val goals = _ui.value.goalTaps.toSet()
        val apps = home?.state?.value?.all?.size ?: 6
        return Onboarding.steps(goals, apps, if (_ui.value.replay) primersNow(goals) else primersNow(goals).ifEmpty { emptyList() })
    }

    // --- navigation ---

    private fun persist(step: ObStep, reached: ObStep) = viewModelScope.launch(Dispatchers.IO) {
        store.setMeta(Onboarding.STEP, (step.ordinal + 1).toString()); store.setMeta(Onboarding.REACHED, (reached.ordinal + 1).toString())
    }

    private fun moveTo(target: ObStep) {
        val steps = computeSteps()
        val to = if (target in steps) target else steps.firstOrNull { it.ordinal >= target.ordinal } ?: steps.last()
        val reached = Onboarding.reached(_ui.value.reached, to)
        _ui.value = _ui.value.copy(step = to, steps = steps, reached = reached, bubble = null, bubbleChip = null, bubbleBusy = false, favNote = null)
        persist(to, reached)
        when (to) {
            ObStep.APPS -> preselect()
            ObStep.ASK -> { val p = primersNow(_ui.value.goalTaps.toSet()); _ui.value = _ui.value.copy(primers = p, primerIdx = 0, primerOk = false, awaiting = false) }
            ObStep.HOME -> runHome()
            else -> {}
        }
    }

    /** The installed apps arrived or the goals changed: the set of dots follows. */
    fun refreshSteps() { if (_ui.value.visible) _ui.value = _ui.value.copy(steps = computeSteps()) }

    fun jump(to: ObStep) {
        val s = _ui.value
        if (Onboarding.canJump(to, s.reached, s.steps)) moveTo(to)
    }

    fun back(): Boolean {
        val s = _ui.value
        val p = Onboarding.prev(s.step, s.steps) ?: return false
        moveTo(p); return true
    }

    /** The main button of the current screen. */
    fun cont() {
        val s = _ui.value
        when (s.step) {
            ObStep.NAME -> onNameContinue()
            ObStep.HELP -> onHelpContinue()
            ObStep.APPS -> { val v = s.favs.orEmpty(); viewModelScope.launch(Dispatchers.IO) { store.setMeta(Onboarding.FAV_PKGS, v.joinToString(",")) }; next() }
            ObStep.HOME -> finish()
            else -> next()
        }
    }

    private fun next() { Onboarding.next(_ui.value.step, computeSteps())?.let(::moveTo) }

    // --- screen 1 ---

    fun useAsItIs() = finish()

    // --- screen 2 ---

    fun setNameText(t: String) { _ui.value = _ui.value.copy(nameText = t.filter { it.isLetter() || it == ' ' || it == '-' || it == '\'' || it == '\u2019' }.take(Onboarding.MAX_NAME), nameReacted = false, bubble = null, bubbleChip = null) }

    private fun onNameContinue() {
        val s = _ui.value
        val n = s.name
        viewModelScope.launch(Dispatchers.IO) { store.setMeta(Onboarding.NAME, n) }
        if (n == Onboarding.DEFAULT_NAME || s.nameReacted) { next(); return }
        _ui.value = s.copy(bubbleBusy = true, bubble = null, nameReacted = true)
        viewModelScope.launch {
            val p = line(ObLine.NAME)
            _ui.value = _ui.value.copy(bubble = p.text, bubbleChip = if (p.model) "on phone" else null, bubbleBusy = false)
        }
    }

    // --- screen 3 ---

    fun toggleGoal(id: String) {
        val s = _ui.value
        _ui.value = s.copy(goalTaps = if (id in s.goalTaps) s.goalTaps - id else s.goalTaps + id)
    }

    private fun onHelpContinue() {
        val goals = Onboarding.storeGoals(_ui.value.goalTaps)
        viewModelScope.launch(Dispatchers.IO) { store.setMeta(Onboarding.GOALS, goals.joinToString(",")) }
        _ui.value = _ui.value.copy(goalLine = null, goalChip = null)
        // The goal line is asked now and shown on the next screen, so this screen never waits.
        viewModelScope.launch {
            val p = line(ObLine.GOALS)
            _ui.value = _ui.value.copy(goalLine = p.text, goalChip = if (p.model) "on phone" else null)
        }
        next()
    }

    // --- screen 5 ---

    private fun preselect() {
        val h = home ?: return
        if (_ui.value.favs != null) return
        val st = h.state.value
        val dock = st.dock.map { it.component.packageName }.toSet()
        val list = (if (st.favMode) st.apps else st.apps.take(12)).filter { it.work == null }.map { it.component.packageName }.filter { it !in dock }
        _ui.value = _ui.value.copy(favs = list.distinct().take(Onboarding.MAX_HOME_APPS))
    }

    fun toggleApp(pkg: String) {
        val st = home?.state?.value ?: return
        if (st.dock.any { it.component.packageName == pkg }) return
        val cur = _ui.value.favs.orEmpty()
        if (pkg in cur) { _ui.value = _ui.value.copy(favs = cur - pkg, favNote = null); return }
        val next = Onboarding.pickLimit(cur, pkg)
        _ui.value = _ui.value.copy(favs = next, favNote = if (next == cur) OnboardingCopy.APPS_FULL else null)
    }

    fun clearApps() { _ui.value = _ui.value.copy(favs = emptyList(), favNote = null) }

    // --- screen 6 ---

    fun ask(chip: OnboardingCopy.Chip) {
        val s = _ui.value
        if (s.answer.busy) return
        _ui.value = s.copy(answer = ObAnswer(busy = true))
        viewModelScope.launch {
            val fb = Onboarding.fallbackLine(ObLine.ANSWER, s.name, chip.goal)
            val parsed = if (!chip.local && chip.goal != "focus") null else LocalParser.parse(chip.text, home?.state?.value?.all.orEmpty())
            when {
                chip === OnboardingCopy.CHIP_NONE -> answered(fb, null)
                parsed != null -> answered(if (parsed.detail.isBlank()) parsed.title else "${parsed.title}. ${parsed.detail}", Source.LOCAL.label())
                chip.goal == "time" -> {
                    val l = if (Ghosts.hasAccess(ctx)) LiveAi.line(ctx, LineKind.USAGE_REPLY, asked = true) else null
                    if (l != null) answered(l.text, l.lane.chip) else answered(OnboardingCopy.ANSWER_NO_ACCESS, null)
                }
                else -> {
                    val prompt = OnboardingPrompt.build(ObLine.ANSWER, s.name, s.goalTaps, chip.text).text
                    val r = withTimeoutOrNull(LINE_MS) { HybridAi.askOnDevice(prompt) }
                    when {
                        r != null && r.unavailable -> _ui.value = _ui.value.copy(answer = ObAnswer(consentFor = chip))
                        else -> {
                            val p = OnboardingLine.pick(r != null, r?.text, error = r?.error != null, timedOut = r == null, fallback = fb)
                            answered(p.text, if (p.model) Source.ON_DEVICE.label() else null)
                        }
                    }
                }
            }
        }
    }

    /** "Send just this question?" Send. The chip text is generic and holds no personal data. */
    fun sendOnce(chip: OnboardingCopy.Chip) {
        _ui.value = _ui.value.copy(answer = ObAnswer(busy = true))
        viewModelScope.launch {
            val r = withTimeoutOrNull(LINE_MS) { HybridAi.ask(Pomo.askPrompt(chip.text, "")) }
            val fb = Onboarding.fallbackLine(ObLine.ANSWER, _ui.value.name, chip.goal)
            val clean = if (r != null && r.error == null) Onboarding.cleanLine(r.text) else null
            answered(clean ?: fb, if (clean != null) r?.source?.label() else null)
        }
    }

    fun keepHere(chip: OnboardingCopy.Chip) {
        answered(Onboarding.fallbackLine(ObLine.ANSWER, _ui.value.name, chip.goal), null)
    }

    private fun answered(text: String, chip: String?) {
        _ui.value = _ui.value.copy(answer = ObAnswer(text = text, chip = chip?.ifBlank { null }), answered = true)
        viewModelScope.launch(Dispatchers.IO) { store.setMeta(Onboarding.ANSWERED, "1") }
    }

    // --- screen 7 ---

    fun chased() {
        if (_ui.value.chased) return
        _ui.value = _ui.value.copy(chased = true)
        viewModelScope.launch(Dispatchers.IO) { store.setMeta(Onboarding.HAUNT_SEEN, "1") }
        viewModelScope.launch {
            val p = line(ObLine.HAUNT)
            _ui.value = _ui.value.copy(hauntLine = p.text, bubbleChip = if (p.model) "on phone" else null)
        }
    }

    // --- screen 8 ---

    fun primerAction(p: Primer) {
        val h = home ?: return
        _ui.value = _ui.value.copy(awaiting = true)
        when (p) {
            Primer.HOME -> { viewModelScope.launch(Dispatchers.IO) { store.setMeta("home.asked", "1") }; h.requestHome() }
            Primer.USAGE -> h.openUsageAccess()
            Primer.OVERLAY -> h.setOverlay(true)
            Primer.NOTIF -> h.onRequestNotifications?.invoke() ?: advancePrimer(false)
            Primer.MIC -> h.onRequestMic?.invoke() ?: advancePrimer(false)
        }
    }

    fun primerNotNow(p: Primer) {
        viewModelScope.launch(Dispatchers.IO) {
            store.setMeta(Onboarding.SKIP_PREFIX + p.id, "1")
            if (p == Primer.NOTIF) store.setMeta(TaskNotifier.DECLINED, "1")
            if (p == Primer.HOME) store.setMeta("home.asked", "1")
        }
        advancePrimer(false)
    }

    /** The person came back from an Android screen or dialog. Whatever they answered, the real state decides. */
    fun onResumed() {
        val s = _ui.value
        if (!s.visible || !s.awaiting || s.step != ObStep.ASK) return
        val p = s.primers.getOrNull(s.primerIdx) ?: return
        _ui.value = s.copy(awaiting = false)
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { granted(p) }
            if (!ok) withContext(Dispatchers.IO) { store.setMeta(Onboarding.SKIP_PREFIX + p.id, "1") }
            advancePrimer(ok)
        }
    }

    private fun advancePrimer(ok: Boolean) {
        viewModelScope.launch {
            if (ok) { _ui.value = _ui.value.copy(primerOk = true); delay(if (animationsOn()) 400 else 0) }
            val s = _ui.value
            val i = s.primerIdx + 1
            if (i >= s.primers.size) { _ui.value = s.copy(primerOk = false); moveTo(ObStep.HOME) }
            else _ui.value = s.copy(primerIdx = i, primerOk = false, awaiting = false)
        }
    }

    private fun animationsOn() = android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

    // --- screen 9 ---

    private fun runHome() {
        val h = home ?: return
        val s0 = _ui.value
        val name = s0.name
        val favs = s0.favs.orEmpty()
        fun rows(vararg st: RowState, apps: String) = listOf(
            ObRow(apps, st[0]), ObRow("Applying your look", st[1]), ObRow("Writing $name's first line", st[2]), ObRow("Getting your checklist ready", st[3]),
        )
        val count = "Putting ${favs.size} ${if (favs.size == 1) "app" else "apps"} on your home"
        _ui.value = s0.copy(rows = rows(RowState.PENDING, RowState.DONE, RowState.PENDING, RowState.PENDING, apps = count), homeReady = false, homeChanged = false, homeFailed = false)
        viewModelScope.launch {
            var failed = false
            var changed = false
            var appsRow = count
            val skipFavs = withContext(Dispatchers.IO) { store.meta(Onboarding.FAV_SKIP) == "1" }
            var state1 = RowState.DONE
            if (!skipFavs) {
                try { changed = h.applyOnboardingHome(favs); if (!changed) appsRow = "Keeping your home apps" }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Throwable) { failed = true; state1 = RowState.SKIPPED; bumpErrors() }
            } else { state1 = RowState.SKIPPED; appsRow = "Leaving your home as it is" }
            _ui.value = _ui.value.copy(rows = rows(state1, RowState.DONE, RowState.PENDING, RowState.PENDING, apps = appsRow), homeChanged = changed, homeFailed = failed)
            // The first line: written by the on-phone model, a plain line only when none can run. A slow model is not waited for past 4 s.
            val fb = Onboarding.fallbackLine(ObLine.HOME, name)
            val p = withTimeoutOrNull(HOME_WAIT_MS) { line(ObLine.HOME) }
            val picked = p ?: com.ajstudio.pomodecklauncher.domain.Picked(fb, false)
            val lineRow = if (p != null) RowState.DONE else RowState.SKIPPED
            withContext(Dispatchers.IO) { store.clearMeta(Onboarding.CHECKLIST_HIDDEN) }
            _ui.value = _ui.value.copy(
                rows = rows(state1, RowState.DONE, lineRow, RowState.DONE, apps = appsRow),
                homeLine = if (failed) OnboardingCopy.HOME_FAILED else picked.text, homeChip = if (picked.model) "on phone" else null, homeReady = true,
            )
        }
    }

    private fun bumpErrors() = viewModelScope.launch(Dispatchers.IO) {
        store.setMeta(Onboarding.ERRORS, ((store.meta(Onboarding.ERRORS)?.toIntOrNull() ?: 0) + 1).toString())
    }

    /** "Open my home", or "Use it as it is". Marks setup done and hands the screen back. */
    fun finish() {
        val h = home ?: return
        val s = _ui.value
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                store.setMeta(Onboarding.DONE, System.currentTimeMillis().toString()); store.setMeta(Onboarding.VERSION_KEY, Onboarding.VERSION.toString())
                if (store.meta(Onboarding.NAME) == null) store.setMeta(Onboarding.NAME, s.name)
            }
            _ui.value = s.copy(visible = false)
            h.onboarding = false
            if (s.step == ObStep.HOME) h.onboardingHomeLine(s.homeLine, undo = s.homeChanged, chip = s.homeChip) else h.onboardingEnded()
            if (s.step == ObStep.HOME) h.onboardingEnded()
        }
    }

    // --- the checklist on the real home ---

    fun hideChecklist() {
        _check.value = null
        viewModelScope.launch(Dispatchers.IO) { store.setMeta(Onboarding.CHECKLIST_HIDDEN, "1") }
    }

    /** Reads the real state again. Called when home shows, after the Deck or chat closes, and when apps are haunted. */
    fun refreshChecklist(hauntedCount: Int) {
        val h = home ?: return
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                if (store.meta(Onboarding.DONE) == null || store.meta(Onboarding.CHECKLIST_HIDDEN) == "1") return@withContext null
                val st = ChecklistState(
                    nameSet = store.meta(Onboarding.NAME) != null, appsChosen = store.meta("layout.fav_seeded") == "1",
                    answered = store.meta(Onboarding.ANSWERED) == "1", hauntedCount = hauntedCount,
                    limitsCount = runCatching { store.limits().size }.getOrDefault(0),
                    homeSkipped = store.meta(Onboarding.SKIP_PREFIX + Primer.HOME.id) == "1" || !HomeRole.isHome(ctx) && store.meta("home.asked") == null,
                    homeHeld = HomeRole.isHome(ctx),
                )
                Onboarding.checklist(st)
            }
            val before = _check.value
            _check.value = items?.takeIf { l -> l.any { !it.done } }
            // When the last item ticks, Pomo says so once.
            if (items != null && items.all { it.done } && before != null) h.onboardingSay(OnboardingCopy.ALL_SET)
        }
    }

    // --- lines ---

    private suspend fun line(kind: ObLine): com.ajstudio.pomodecklauncher.domain.Picked {
        val s = _ui.value
        val fb = Onboarding.fallbackLine(kind, s.name)
        val prompt = OnboardingPrompt.build(kind, s.name, s.goalTaps).text
        val r = withTimeoutOrNull(LINE_MS) { HybridAi.askOnDevice(prompt) }
        return OnboardingLine.pick(modelAvailable = r != null && !r.unavailable, reply = r?.text, error = r?.error != null && !r.unavailable, timedOut = r == null, fallback = fb)
    }

    companion object {
        const val LINE_MS = 8_000L
        const val HOME_WAIT_MS = 4_000L
    }
}
