package com.ajstudio.pomodecklauncher.ai

import com.ajstudio.pomodecklauncher.chat.ChatPrompts
import com.ajstudio.pomodecklauncher.chat.ToolCall
import com.ajstudio.pomodecklauncher.chat.ToolRegistry
import com.ajstudio.pomodecklauncher.domain.CloudPrompt
import com.ajstudio.pomodecklauncher.domain.DevicePrompt
import com.ajstudio.pomodecklauncher.domain.Warm
import com.ajstudio.pomodecklauncher.widget.BuildCfg
import com.ajstudio.pomodecklauncher.widget.BuildFail
import com.ajstudio.pomodecklauncher.widget.FailKind
import com.ajstudio.pomodecklauncher.widget.ModelReply
import com.ajstudio.pomodecklauncher.widget.WidgetSchema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.withTimeout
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
        return CloudGuard.run(ASK_CALL_MS, { AiReply("", Source.NONE, Warm.CANT_REACH) }) {
            AiReply(cloudOnly.generateContent(prompt).text?.trim().orEmpty(), Source.CLOUD)
        }
    }

    /** Longest a typed ask waits for the cloud. shortcut: a constant, not Remote Config; add a key if it needs tuning in the field. */
    const val ASK_CALL_MS = 25_000L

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
        return CloudGuard.run(ASK_CALL_MS, { ToolReply(null, "", Source.NONE, Warm.CANT_REACH) }) {
            val r = cloudWithTools.generateContent(prompt)
            val fc = r.functionCalls.firstOrNull()
            if (fc != null) ToolReply(ToolCall(fc.name, fc.args.mapValues { it.value.toString().trim('"') }), "", Source.CLOUD)
            else ToolReply(null, r.text?.trim().orEmpty(), Source.CLOUD)
        }
    }

    /**
     * One live line on the phone. The only call that takes a [DevicePrompt], so a prompt with usage in it cannot reach the cloud.
     * Null when there is no on-device model, the prompt is too long for it, or the answer did not really come from the phone.
     * shortcut: no output token cap on the device model (the prompt asks for one short sentence and the reply is length-checked); add one if the SDK accepts it for ONLY_ON_DEVICE.
     */
    suspend fun lineDevice(p: DevicePrompt, maxTokens: Int): String? {
        if (!configured) return null
        if (!AiConfig.routing.fitsOnDevice(p.text)) return null
        return try {
            val r = deviceOnly.generateContent(p.text)
            if (sourceOf(r.inferenceSource) != Source.ON_DEVICE) null else r.text?.trim()
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null }
    }

    private val lineCloudModels = HashMap<Int, GenerativeModel>()

    /** One live line from the cloud. Takes a [CloudPrompt], which cannot hold usage. Null when the line job is off or the answer did not come from the cloud. */
    suspend fun lineCloud(p: CloudPrompt, maxTokens: Int): String? {
        if (!configured || !AiConfig.routing.allows(Job.LINE)) return null
        val m = synchronized(lineCloudModels) {
            lineCloudModels.getOrPut(maxTokens) {
                Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = AiConfig.routing.cloudModel,
                    generationConfig = generationConfig { maxOutputTokens = maxTokens },
                    onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
                )
            }
        }
        return try {
            val r = m.generateContent(p.text)
            if (sourceOf(r.inferenceSource) != Source.CLOUD) null else r.text?.trim()
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null }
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
        return CloudGuard.run(ASK_CALL_MS, { AiReply("", Source.NONE, Warm.CANT_REACH) }) {
            val response = model.generateContent(prompt)
            AiReply(response.text?.trim().orEmpty(), sourceOf(response.inferenceSource))
        }
    }

    // --- Widget builder (lane C): cloud only, one single-turn request per call, no tools, no chat session ---

    /** Remembers for this run of the app whether the server took the response shape; null until the first answer. */
    @Volatile private var schemaAccepted: Boolean? = null

    private fun widgetModel(cfg: BuildCfg, withSchema: Boolean): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI(), useLimitedUseAppCheckTokens = true).generativeModel(
            modelName = cfg.model,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                if (withSchema) responseSchema = WidgetSchema.firebase
                maxOutputTokens = cfg.maxOutputTokens
            },
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
        )

    const val WIDGET_CALL_MS = 45_000L

    /**
     * One build or repair request for [com.ajstudio.pomodecklauncher.widget.RepairLoop]. Only the text from WidgetPrompts goes.
     * The source comes from the SDK's own report. A rejected response shape is retried once without it.
     */
    suspend fun buildWidget(prompt: String, cfg: BuildCfg = AiConfig.build): ModelReply {
        if (!configured) return ModelReply("", BuildFail.NOT_SET_UP)
        if (!AiConfig.routing.allows(Job.WIDGET)) return ModelReply("", BuildFail.OFF)
        suspend fun once(withSchema: Boolean): ModelReply {
            val r = withTimeout(WIDGET_CALL_MS) { widgetModel(cfg, withSchema).generateContent(prompt) }
            return ModelReply(r.text.orEmpty(), null, sourceOf(r.inferenceSource))
        }
        return try {
            if (!cfg.useSchema || schemaAccepted == false) once(false) else once(true).also { schemaAccepted = true }
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (e is kotlinx.coroutines.TimeoutCancellationException) ModelReply("", BuildFail.TIMEOUT) else throw e
        } catch (e: Exception) {
            if (cfg.useSchema && schemaAccepted == null && FailKind.looksLikeSchemaProblem(e) && FailKind.of(e) != BuildFail.OFFLINE) {
                schemaAccepted = false
                try { once(false) } catch (e2: kotlinx.coroutines.CancellationException) {
                    if (e2 is kotlinx.coroutines.TimeoutCancellationException) ModelReply("", BuildFail.TIMEOUT) else throw e2
                } catch (e2: Exception) { ModelReply("", FailKind.of(e2)) }
            } else ModelReply("", FailKind.of(e))
        }
    }
}