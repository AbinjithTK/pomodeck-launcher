package com.ajstudio.pomodecklauncher.overlay

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ajstudio.pomodecklauncher.MainActivity
import com.ajstudio.pomodecklauncher.chat.CardJson
import com.ajstudio.pomodecklauncher.chat.Cards
import com.ajstudio.pomodecklauncher.chat.CardAction
import com.ajstudio.pomodecklauncher.chat.ChatViewModel
import com.ajstudio.pomodecklauncher.chat.PeekAnswer
import com.ajstudio.pomodecklauncher.chat.PeekCard
import com.ajstudio.pomodecklauncher.chat.PeekCards
import com.ajstudio.pomodecklauncher.chat.PeekFollow
import com.ajstudio.pomodecklauncher.chat.PeekKind
import com.ajstudio.pomodecklauncher.chat.PeekSettings
import com.ajstudio.pomodecklauncher.chat.PeekThreads
import com.ajstudio.pomodecklauncher.chat.PeekUi
import com.ajstudio.pomodecklauncher.data.Ghosts
import com.ajstudio.pomodecklauncher.data.LimitCheck
import com.ajstudio.pomodecklauncher.data.Memory
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.domain.StepState
import com.ajstudio.pomodecklauncher.domain.TaskState
import com.ajstudio.pomodecklauncher.ui.PeekPanel
import com.ajstudio.pomodecklauncher.ui.Sans
import com.ajstudio.pomodecklauncher.ui.reducedMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import android.os.Build

/**
 * The floating Pomo's side panel over another app. A translucent activity in its own task. It closes as soon as the
 * person leaves it (onStop), so every open is fresh. The face in the service hides while it is open.
 */
class PeekActivity : ComponentActivity() {
    private val chat: ChatViewModel by viewModels()
    private val glass: GlassViewModel by viewModels()
    private val store by lazy { SqliteUsageStore.get(this) }
    private var blurLive by mutableStateOf(false)
    private var blurListener: java.util.function.Consumer<Boolean>? = null

    private var ui by mutableStateOf(PeekUi())
    private var line by mutableStateOf("")
    private var epoch by mutableIntStateOf(0)
    private var todayMin: Int? = null
    private var goal: String? = null
    private var focusAsk = false
    private var rightSide = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        opened = SystemClock.elapsedRealtime()
        readIntent(intent)
        chat.panelMode = true
        setupBlur()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val chatUi by chat.ui.collectAsStateWithLifecycle()
            // An answer from the day's thread follows the thread, so a card button (Send, Keep it here) updates it.
            LaunchedEffect(chatUi.messages) {
                val id = ui.answer?.msgId ?: return@LaunchedEffect
                // A later Pomo line in the thread (the cloud answer after Send, the offline line) replaces the old one.
                val now = PeekFollow.newest(chatUi.messages.map { it.id to it.role }, id) ?: return@LaunchedEffect
                chatUi.messages.firstOrNull { it.id == now }?.let { m -> ui = ui.copy(answer = PeekAnswer(m.text, m.surface, now)) }
            }
            ProvideTextStyle(TextStyle(fontFamily = Sans)) {
                PeekPanel(
                    ui = ui, line = line, glass = glass, blurLive = blurLive, animations = !reducedMotion(), focusAsk = focusAsk, onAddHome = ::addToHome,
                    onCard = ::onCard, onAsk = ::ask, onAnswerAction = ::onAnswerAction,
                    onOpenChat = { openFullChat() }, onClose = { finishAndRemoveTask(); overridePendingTransition(0, 0) },
                )
            }
        }
        load()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        opened = SystemClock.elapsedRealtime()
        readIntent(intent)
        glass.reset()
        ui = PeekUi(); epoch++   // a second tap while open: start from fresh data, never show an old panel
        load()
    }

    private fun readIntent(i: Intent) {
        rightSide = i.getStringExtra(EXTRA_SIDE) != "L"
        focusAsk = i.getBooleanExtra(EXTRA_FOCUS_ASK, false)
    }

    override fun onStart() { super.onStart(); OverlayControl.setPanelOpen(true) }

    /** Leaving (Home, another app, the clock opening) ends the panel. */
    override fun onStop() {
        super.onStop()
        OverlayControl.setPanelOpen(false)
        ui = ui.leave()
        if (!isFinishing) finishAndRemoveTask()
    }

    /** Cards load off the main thread and fade in. The shell and ask line are already drawn. */
    private fun load() {
        val mine = epoch
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) {
                val task = store.tasks().filter { it.state == TaskState.ACTIVE }.maxByOrNull { it.updated }
                val g = task?.goal ?: Memory.goal(this@PeekActivity).takeIf { it.isNotBlank() }
                val next = task?.let { t -> store.steps(t.id).firstOrNull { it.state == StepState.PENDING }?.text }
                val min = if (Ghosts.hasAccess(this@PeekActivity)) (LimitCheck.todayMs(this@PeekActivity).filterKeys { it != packageName }.values.sum() / 60_000L).toInt() else null
                val today = PeekThreads.dayKey(System.currentTimeMillis(), ZoneId.systemDefault())
                val cards = PeekCards.pick(g, next, min, PeekSettings.dismissedToday(store::meta, today), PeekSettings.roundRunning(store::meta, System.currentTimeMillis()))
                Triple(g, min, cards)
            }
            if (mine != epoch) return@launch
            goal = r.first; todayMin = r.second
            liveHeader(r.third, r.second, mine)
            ui = ui.copy(cards = r.third)
        }
    }

    /** The header is Pomo's own line, written live on the phone. Nothing shows until it arrives; a late one is dropped. */
    private fun liveHeader(cards: List<PeekCard>, min: Int?, mine: Int) {
        lifecycleScope.launch {
            val l = com.ajstudio.pomodecklauncher.ai.LiveAi.line(
                this@PeekActivity, com.ajstudio.pomodecklauncher.domain.LineKind.PEEK, PeekCards.headerFacts(cards, min), valid = { mine == epoch },
            ) ?: return@launch
            if (mine == epoch) line = l.text
        }
    }
    private fun onCard(c: PeekCard, primary: Boolean) {
        if (!primary) { dismiss(c.kind); return }
        if (c.needsAccess) { runCatching { startActivity(Ghosts.accessIntent(this)) }; return }
        val g = goal ?: return
        ui = ui.copy(asking = true)
        chat.panelStep(PeekCards.startCall(g), "on phone") { text, card -> ui = ui.copy(asking = false, answer = PeekAnswer(text, CardJson.parse(card), null)) }
    }

    private fun dismiss(kind: PeekKind) {
        ui = ui.dismiss(kind)
        ui.cards?.let { line = ""; liveHeader(it, todayMin, epoch) }   // the header follows the cards that are left
        lifecycleScope.launch(Dispatchers.IO) {
            store.setMeta(PeekSettings.dismissKey(kind), PeekThreads.dayKey(System.currentTimeMillis(), ZoneId.systemDefault()))
        }
    }

    /**
     * Window blur behind the glass, on Android 12 and up while the system allows it (some phones and battery saver turn it off,
     * and it can change while the panel is open, so this listens). The panel reads [blurLive] to pick a tint that always reads.
     */
    private fun setupBlur() {
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT < 31) return
        val wm = windowManager
        fun apply(enabled: Boolean) {
            val live = GlassBlur.live(Build.VERSION.SDK_INT, enabled)
            blurLive = live
            window.setBackgroundBlurRadius(if (live) (GlassBlur.BLUR_DP * resources.displayMetrics.density).toInt() else 0)
        }
        val l = java.util.function.Consumer<Boolean> { apply(it) }
        blurListener = l
        wm.addCrossWindowBlurEnabledListener(mainExecutor, l)
        apply(wm.isCrossWindowBlurEnabled)
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= 31) blurListener?.let { windowManager.removeCrossWindowBlurEnabledListener(it) }
        super.onDestroy()
    }

    /** Add to home, or a card dragged to the edge: home comes to the front and the person drops the card on a free spot. */
    private fun addToHome() {
        val c = glass.dropCard() ?: return
        GlassHandoff.give(c)
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        runCatching { startActivity(i) }
        finishAndRemoveTask(); overridePendingTransition(0, 0)
    }

    private fun ask(raw: String) {
        // A widget ask or a change is the glass chat's own; anything else is a question for Pomo.
        val text = glass.route(raw) ?: run { ui = ui.copy(answer = null); return }
        askPomo(text)
    }

    private fun askPomo(text: String) {
        ui = ui.copy(asking = true, answer = null)
        chat.panelAsk(text) { _, last ->
            ui = ui.copy(asking = false, answer = last?.let { PeekAnswer(it.text, it.surface, it.id) } ?: PeekAnswer(ChatViewModel.HINT, null, null))
        }
    }

    private fun onAnswerAction(a: CardAction) {
        val ans = ui.answer ?: return
        if (ans.msgId != null) { chat.onCardAction(ans.msgId, a); return }   // thread answer: the chat's own handlers
        when (a.name) {
            Cards.CONFIRM_ACT -> chat.panelConfirm(a, "on phone") { t, c ->
                ui = ui.copy(answer = PeekAnswer(t, CardJson.parse(c), null))
                if (a.context["tool"] == "timer") lifecycleScope.launch(Dispatchers.IO) { store.setMeta(PeekSettings.ROUND, System.currentTimeMillis().toString()) }
            }
            else -> ui = ui.copy(answer = null)   // Cancel: back to the cards
        }
    }

    private fun openFullChat() {
        val i = Intent(this, MainActivity::class.java)
            .putExtra(ChatRoute.EXTRA_OPEN_CHAT, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (ui.answer?.msgId != null) chat.ui.value.threadId?.let { i.putExtra(ChatRoute.EXTRA_THREAD, it) }
        runCatching { startActivity(i) }
    }

    companion object {
        const val EXTRA_SIDE = "pomo_peek_side"
        const val EXTRA_FOCUS_ASK = "pomo_peek_focus_ask"
        /** elapsedRealtime of the last create or new intent. The service reads it to see whether the panel start was blocked. */
        @Volatile var opened = 0L
    }
}
