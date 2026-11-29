package com.ajstudio.pomodecklauncher.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.ajstudio.pomodecklauncher.domain.FaceSignal
import com.ajstudio.pomodecklauncher.domain.Visemes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** Plays mouth shapes for a piece of text onto [FaceSignal]. A new piece replaces the one still playing. */
class MouthDriver(private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)) {
    private var job: Job? = null

    fun say(text: String, stepMs: Long = 75, gapMs: Long = 40) {
        job?.cancel()
        job = scope.launch {
            FaceSignal.talking.value = false
            for (w in Visemes.words(text)) {
                for (v in Visemes.forWord(w)) { FaceSignal.mouth.value = v; delay(stepMs) }
                FaceSignal.mouth.value = Visemes.REST
                delay(gapMs)
            }
            FaceSignal.mouth.value = Visemes.REST
        }
    }

    /** Mouth closed and the file's own talking loop off. */
    fun stop() { job?.cancel(); FaceSignal.reset() }
}

/**
 * Reads Pomo's replies aloud with the phone's own voice. The text never leaves the phone.
 * Mouth shapes come from the word ranges the voice reports; if this voice reports none,
 * the face's own talking loop runs instead (contract: `talking`).
 */
class PomoSpeaker(context: Context) {
    private val driver = MouthDriver()
    private val texts = java.util.concurrent.ConcurrentHashMap<String, String>()
    @Volatile private var ready = false
    private var n = 0
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
        if (ready) runCatching { engine.language = Locale.getDefault() }
    }
    private val engine get() = tts

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { FaceSignal.talking.value = true }
            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                val t = texts[utteranceId] ?: return
                driver.say(t.substring(start.coerceIn(0, t.length), end.coerceIn(0, t.length)))
            }
            override fun onDone(utteranceId: String?) { finish(utteranceId) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { finish(utteranceId) }
            override fun onError(utteranceId: String?, errorCode: Int) { finish(utteranceId) }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { finish(utteranceId) }
        })
    }

    private fun finish(id: String?) { id?.let { texts.remove(it) }; driver.stop(); if (texts.isEmpty()) FaceSignal.voiceOn.value = false }

    fun speak(text: String) {
        if (!ready || text.isBlank()) return
        val id = "pomo-${n++}"
        texts[id] = text
        FaceSignal.voiceOn.value = true
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    fun stop() { runCatching { tts.stop() }; driver.stop(); FaceSignal.voiceOn.value = false }

    fun shutdown() { stop(); runCatching { tts.shutdown() } }
}
