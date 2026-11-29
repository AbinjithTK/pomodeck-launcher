package com.ajstudio.pomodecklauncher.ai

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
data class AiReply(
    val text: String, val source: Source, val error: String? = null, val unavailable: Boolean = false,
    /** Set when an on-device call failed: why, so the line can say "getting ready" or "busy" honestly. */
    val device: OnDevice? = null,
)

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
                modelName = AiConfig.routing.cloudModel,
                onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE),
            )
    }

    /** ONLY_ON_DEVICE: used for anything built from usage data, which must not leave the phone. */
    private val deviceOnly: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = AiConfig.routing.cloudModel,
                onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE),
            )
    }

    /** Cloud only, for big thinks. The prompt holds goal text and nothing else (see TaskPrompts.big). */
    private val cloudOnly: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = AiConfig.routing.cloudModel,
                onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
            )
    }

    suspend fun askCloud(prompt: String, job: Job = Job.TASK): AiReply {
        if (!configured) return AiReply("", Source.NONE, Warm.NOT_SET_UP)
        if (!AiConfig.routing.allows(job)) return AiReply("", Source.NONE, Warm.CLOUD_PAUSED)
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
                modelName = AiConfig.routing.cloudModel,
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
        if (!AiConfig.routing.allows(Job.CHAT)) return ToolReply(null, "", Source.NONE, Warm.CLOUD_PAUSED)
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
            if (sourceOf(r.inferenceSource) != Source.ON_DEVICE) null else r.text?.trim()?.takeIf { it.length in 8..220 }
        } catch (e: Exception) { null }
    }

    /**
     * ONLY_ON_DEVICE for typed asks: the text never leaves the phone here. When the phone has no
     * on-device model the reply says so ([AiReply.unavailable]) and the caller asks the person first.
     */
    suspend fun askOnDevice(prompt: String): AiReply {
        if (!configured) return AiReply("", Source.NONE, Warm.NOT_SET_UP)
        // Too long for the small model: treat like "no model" so the person is asked before anything is sent.
        if (!AiConfig.routing.fitsOnDevice(prompt)) return AiReply("", Source.NONE, Warm.CANT_REACH, unavailable = true, device = OnDevice.Unsupported)
        return try {
            val r = deviceOnly.generateContent(prompt)
            val text = r.text?.trim().orEmpty()
            if (sourceOf(r.inferenceSource) != Source.ON_DEVICE || text.isBlank()) deviceReply(OnDevice.Unsupported)
            else AiReply(text, Source.ON_DEVICE)
        } catch (e: Exception) {
            var state = OnDevice.fromError(e)
            // The call failed for a reason that may be temporary: ask the SDK what the model is doing right now.
            if (state == OnDevice.Unsupported || state == OnDevice.Error) {
                val s = runCatching { deviceOnly.onDeviceExtension?.checkStatus()?.let { OnDevice.fromStatus(it) } }.getOrNull()
                if (s == OnDevice.Downloading) state = s
            }
            deviceReply(state)
        }
    }

    private fun deviceReply(state: OnDevice) =
        AiReply("", Source.NONE, state.line ?: Warm.CANT_REACH, unavailable = state.needsCloudOffer, device = state)

    suspend fun ask(prompt: String, job: Job = Job.ASK): AiReply {
        if (!configured) return AiReply("", Source.NONE, Warm.NOT_SET_UP)
        // This job may not use the cloud (Remote Config): answer on the phone only.
        if (!AiConfig.routing.allows(job)) return askOnDevice(prompt)
        return try {
            val response = model.generateContent(prompt)
            AiReply(response.text?.trim().orEmpty(), sourceOf(response.inferenceSource))
        } catch (e: Exception) {
            AiReply("", Source.NONE, Warm.CANT_REACH)
        }
    }
}
