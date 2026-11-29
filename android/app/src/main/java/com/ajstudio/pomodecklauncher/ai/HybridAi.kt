package com.ajstudio.pomodecklauncher.ai

import com.ajstudio.pomodecklauncher.BuildConfig
import com.ajstudio.pomodecklauncher.chat.ChatPrompts
import com.ajstudio.pomodecklauncher.chat.ToolCall
import com.ajstudio.pomodecklauncher.chat.ToolRegistry
import com.ajstudio.pomodecklauncher.domain.Warm
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool

/** Where an answer came from. Shown on the chip; never guessed. */
enum class Source { ON_DEVICE, CLOUD, LOCAL, NONE }

/**
 * [error] is always a short, warm line that is safe to show. Raw library text never leaves this file.
 * [unavailable] is true when the phone has no on-device model, so the caller can offer the cloud.
 */
data class AiReply(val text: String, val source: Source, val error: String? = null, val unavailable: Boolean = false)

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
        if (!configured) return AiReply("", Source.NONE, Warm.NOT_SET_UP)
        return try { AiReply(cloudOnly.generateContent(prompt).text?.trim().orEmpty(), Source.CLOUD) }
        catch (e: Exception) { AiReply("", Source.NONE, Warm.CANT_REACH) }
    }

    /** One cloud call that may name a tool. [call] is set when the model asked for one; [text] otherwise. */
    class ToolReply(val call: ToolCall?, val text: String, val source: Source, val error: String? = null)

    /** Cloud only, with the tool declarations (names, descriptions and argument names: static, no apps, no usage). */
    private val cloudWithTools: GenerativeModel by lazy {
        val decls = ChatPrompts.cloudDeclarations(ToolRegistry()).map { (name, desc, params) ->
            FunctionDeclaration(name, desc, params.associate { it.name to Schema.string(it.desc) }, params.filter { !it.required }.map { it.name })
        }
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = BuildConfig.CLOUD_MODEL,
                tools = listOf(Tool.functionDeclarations(decls)),
                onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
            )
    }

    /**
     * Chat lane 3. One request, no chat session, no automatic function loop, and no function result is ever sent
     * back: the call is read here and run on the phone. The prompt comes from ChatPrompts.cloud only.
     */
    suspend fun askCloudTool(prompt: String): ToolReply {
        if (!configured) return ToolReply(null, "", Source.NONE, Warm.NOT_SET_UP)
        return try {
            val r = cloudWithTools.generateContent(prompt)
            val fc = r.functionCalls.firstOrNull()
            if (fc != null) ToolReply(ToolCall(fc.name, fc.args.mapValues { it.value.toString().trim('"') }), "", Source.CLOUD)
            else ToolReply(null, r.text?.trim().orEmpty(), Source.CLOUD)
        } catch (e: Exception) { ToolReply(null, "", Source.NONE, Warm.CANT_REACH) }
    }

    /** Rewords an insight in Pomo's voice on the phone. Null if there is no on-device model. */
    suspend fun phraseOnDevice(fact: String, remembered: String = ""): String? {
        if (!configured) return null
        return try {
            val r = deviceOnly.generateContent(Pomo.rephrasePrompt(fact, remembered))
            if (r.inferenceSource.toString() != "ON_DEVICE") null else r.text?.trim()?.takeIf { it.length in 8..220 }
        } catch (e: Exception) { null }
    }

    /**
     * ONLY_ON_DEVICE for typed asks: the text never leaves the phone here. When the phone has no
     * on-device model the reply says so ([AiReply.unavailable]) and the caller asks the person first.
     */
    suspend fun askOnDevice(prompt: String): AiReply {
        if (!configured) return AiReply("", Source.NONE, Warm.NOT_SET_UP)
        return try {
            val r = deviceOnly.generateContent(prompt)
            val text = r.text?.trim().orEmpty()
            if (r.inferenceSource.toString() != "ON_DEVICE" || text.isBlank()) AiReply("", Source.NONE, Warm.CANT_REACH, unavailable = true)
            else AiReply(text, Source.ON_DEVICE)
        } catch (e: Exception) { AiReply("", Source.NONE, Warm.CANT_REACH, unavailable = true) }
    }

    suspend fun ask(prompt: String): AiReply {
        if (!configured) return AiReply("", Source.NONE, Warm.NOT_SET_UP)
        return try {
            val response = model.generateContent(prompt)
            val source = when (response.inferenceSource.toString()) {
                "ON_DEVICE" -> Source.ON_DEVICE
                else -> Source.CLOUD
            }
            AiReply(response.text?.trim().orEmpty(), source)
        } catch (e: Exception) {
            AiReply("", Source.NONE, Warm.CANT_REACH)
        }
    }
}
