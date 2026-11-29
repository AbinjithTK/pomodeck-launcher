package com.ajstudio.pomodecklauncher.ai

import com.ajstudio.pomodecklauncher.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.ondevice.FirebaseAIOnDevice
import com.google.firebase.ai.ondevice.OnDeviceModelStatus
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI

/** Where an answer came from. Shown on the chip; never guessed. */
enum class Source { ON_DEVICE, CLOUD, LOCAL, NONE }

data class AiReply(val text: String, val source: Source, val error: String? = null)

/**
 * One place for all model calls. Every call is single-turn and short, so it can run on
 * Gemini Nano when the phone has it, and falls back to cloud Gemini when it doesn't.
 */
@OptIn(PublicPreviewAPI::class)
object HybridAi {
    @Volatile var configured = false

    private val model: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = BuildConfig.CLOUD_MODEL,
                onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE),
            )
    }

    /** Human-readable on-device status for the settings / debug line. */
    suspend fun onDeviceStatus(): String = try {
        when (FirebaseAIOnDevice.checkStatus()) {
            OnDeviceModelStatus.AVAILABLE -> "Gemini Nano ready"
            OnDeviceModelStatus.DOWNLOADABLE -> "Gemini Nano can be downloaded"
            OnDeviceModelStatus.DOWNLOADING -> "Gemini Nano downloading"
            OnDeviceModelStatus.UNAVAILABLE -> "No on-device model on this phone, using cloud"
            else -> "On-device status unknown"
        }
    } catch (e: Exception) {
        "On-device check failed: ${e.message}"
    }

    /** ONLY_ON_DEVICE: used for anything built from usage data, which must not leave the phone. */
    private val deviceOnly: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = BuildConfig.CLOUD_MODEL,
                onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE),
            )
    }

    /** Cloud only, for big thinks. The prompt holds goal text and nothing else (see TaskPrompts.big). */
    private val cloudOnly: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = BuildConfig.CLOUD_MODEL,
                onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
            )
    }

    suspend fun askCloud(prompt: String): AiReply {
        if (!configured) return AiReply("", Source.NONE, "AI is not set up yet (add Firebase keys to local.properties).")
        return try { AiReply(cloudOnly.generateContent(prompt).text?.trim().orEmpty(), Source.CLOUD) }
        catch (e: Exception) { AiReply("", Source.NONE, e.message ?: "Something went wrong") }
    }

    /** Rewords an insight in Pomo's voice on the phone. Null if there is no on-device model. */
    suspend fun phraseOnDevice(fact: String, remembered: String = ""): String? {
        if (!configured) return null
        return try {
            val r = deviceOnly.generateContent(Pomo.rephrasePrompt(fact, remembered))
            if (r.inferenceSource.toString() != "ON_DEVICE") null else r.text?.trim()?.takeIf { it.length in 8..220 }
        } catch (e: Exception) { null }
    }

    suspend fun ask(prompt: String): AiReply {
        if (!configured) return AiReply("", Source.NONE, "AI is not set up yet (add Firebase keys to local.properties).")
        return try {
            val response = model.generateContent(prompt)
            val source = when (response.inferenceSource.toString()) {
                "ON_DEVICE" -> Source.ON_DEVICE
                else -> Source.CLOUD
            }
            AiReply(response.text?.trim().orEmpty(), source)
        } catch (e: Exception) {
            AiReply("", Source.NONE, e.message ?: "Something went wrong")
        }
    }
}
