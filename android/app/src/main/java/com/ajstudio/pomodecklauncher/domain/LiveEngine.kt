package com.ajstudio.pomodecklauncher.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

/** Which lane wrote a line. The chip is taken from this: nothing is shown as "on phone" unless the on-phone model wrote it. */
enum class Lane(val chip: String) { DEVICE("on phone"), CLOUD("cloud"), FACTS("facts") }

data class LiveLine(val text: String, val lane: Lane)

/** The two model calls. A real implementation reports null for "no model", "failed" and "answered from the wrong place". */
interface LiveModel {
    suspend fun device(p: DevicePrompt, maxTokens: Int): String?
    suspend fun cloud(p: CloudPrompt, maxTokens: Int): String?
}

/** Limits that come from Remote Config, with defaults in code. [hauntCloud] is off until the owner says yes. */
data class LiveCfg(
    val on: Boolean = true, val deviceDailyCap: Int = 60, val cloudDailyCap: Int = 20,
    val deviceTimeoutMs: Long = 8_000, val cloudTimeoutMs: Long = 8_000, val hauntCloud: Boolean = false,
    val cacheMs: Long = 20 * 60_000L,
) {
    companion object {
        const val KEY_ON = "live_on"
        const val KEY_DEVICE_CAP = "live_device_daily_cap"
        const val KEY_CLOUD_CAP = "live_cloud_daily_cap"
        const val KEY_DEVICE_MS = "live_device_timeout_ms"
        const val KEY_CLOUD_MS = "live_cloud_timeout_ms"
        const val KEY_HAUNT_CLOUD = "live_haunt_cloud"

        /** Remote Config values, each pulled back into a safe range. A bad value gives the default. */
        fun of(on: Boolean, deviceCap: Long, cloudCap: Long, deviceMs: Long, cloudMs: Long, hauntCloud: Boolean): LiveCfg {
            val d = LiveCfg()
            return LiveCfg(
                on = on,
                deviceDailyCap = if (deviceCap in 0..500) deviceCap.toInt() else d.deviceDailyCap,
                cloudDailyCap = if (cloudCap in 0..200) cloudCap.toInt() else d.cloudDailyCap,
                deviceTimeoutMs = if (deviceMs in 1_000..30_000) deviceMs else d.deviceTimeoutMs,
                cloudTimeoutMs = if (cloudMs in 1_000..30_000) cloudMs else d.cloudTimeoutMs,
                hauntCloud = hauntCloud,
            )
        }
    }
}

class LiveRequest(
    val kind: LineKind,
    val partOfDay: String,
    val dayType: String,
    /** Digest text and event facts. They go to the on-phone model and to the fact line, nothing else. */
    val digestText: String = "",
    val facts: Map<String, String> = emptyMap(),
    /** Recall text for the on-phone prompt (notes and facts allowed), and goal text only for the cloud prompt. */
    val remembered: String = "",
    val cloudGoal: String = "",
    val tapWord: String = "",
    val allowedLabels: Set<String> = emptySet(),
    val knownLabels: Set<String> = emptySet(),
    /** What {app} and {min} become on the phone. */
    val fills: Map<String, String> = emptyMap(),
    /** The app this is about, for the cache key. */
    val target: String = "",
    /** The person asked for this, so power saving does not stop it. */
    val asked: Boolean = false,
    /** What the person named Pomo in setup (empty for the default). It goes only into the on-phone prompt. */
    val pomoName: String = "",
    /** The routing setting for the line job (Remote Config). */
    val cloudAllowed: Boolean = true,
    /** The person's opt-in usage summary. Null while the switch is off. It is the only usage that can reach the cloud lane. */
    val shareUsage: CloudUsage? = null,
    /** False once the line is no longer wanted (the bubble was dismissed, home was left). */
    val valid: () -> Boolean = { true },
)

/**
 * Chooses the lane, enforces the limits and checks the reply. Pure Kotlin: the model, the clock, the stored counters and power saving are passed in.
 * Order: the on-phone model with the digest; then a fact line (usage kinds) or the cloud lane with no usage data (greeting, haunt kinds); else nothing.
 */
class LiveEngine(
    private val model: LiveModel,
    private val meta: (String) -> String?,
    private val setMeta: (String, String) -> Unit,
    private val clock: () -> Long,
    private val dayKey: () -> String,
    private val cfg: () -> LiveCfg = { LiveCfg() },
    private val powerSave: () -> Boolean = { false },
) {
    private data class Cached(val line: LiveLine, val at: Long)

    private val lock = Mutex()
    private val gen = HashMap<LineKind, Int>()
    private val cache = HashMap<String, Cached>()

    fun recent(): List<String> = meta(KEY_RECENT)?.lines()?.filter { it.isNotBlank() }.orEmpty()

    fun clearCache() { cache.clear() }

    private fun count(lane: Lane) = meta("live.n.${dayKey()}.${lane.name[0]}")?.toIntOrNull() ?: 0
    private fun bump(lane: Lane) = setMeta("live.n.${dayKey()}.${lane.name[0]}", (count(lane) + 1).toString())

    private fun remember(text: String) =
        setMeta(KEY_RECENT, (recent() + text.replace('\n', ' ')).takeLast(MAX_RECENT).joinToString("\n"))

    private fun cacheKey(r: LiveRequest): String {
        val rounded = (r.digestText + "|" + r.facts.toSortedMap()).replace(Regex("\\d+")) { ((it.value.toLongOrNull() ?: 0L) / 5 * 5).toString() }
        return "${r.kind}|${r.target}|${rounded.hashCode()}"
    }

    private fun fact(r: LiveRequest): LiveLine? =
        if (r.kind.fact) FactLines.of(r.kind, r.facts)?.let { LiveLine(it, Lane.FACTS) } else null

    suspend fun request(r: LiveRequest): LiveLine? {
        val c = cfg()
        if (!c.on) return fact(r)
        val key = cacheKey(r)
        if (r.kind.cache) cache[key]?.let { if (clock() - it.at < c.cacheMs) return it.line }
        val mine = synchronized(gen) { (gen[r.kind] ?: 0) + 1 }.also { synchronized(gen) { gen[r.kind] = it } }
        fun current() = synchronized(gen) { gen[r.kind] } == mine && r.valid()

        val line = lock.withLock {
            if (!current()) return@withLock null
            deviceLane(r, c, ::current) ?: if (r.kind.fact) (cloudLane(r, c, ::current) ?: fact(r)) else cloudLane(r, c, ::current)
        }
        if (line == null || !current()) return null
        if (line.lane != Lane.FACTS) remember(line.text)
        if (r.kind.cache) cache[key] = Cached(line, clock())
        return line
    }

    private suspend fun deviceLane(r: LiveRequest, c: LiveCfg, current: () -> Boolean): LiveLine? {
        if (count(Lane.DEVICE) >= c.deviceDailyCap) return null
        if (powerSave() && !r.asked) return null
        val prompt = DevicePromptBuilder.build(r.kind, r.partOfDay, r.dayType, r.digestText, factsText(r), r.remembered, recent(), r.pomoName)
        val out = ask(c.deviceTimeoutMs, current) { model.device(prompt, r.kind.outTokens) }.also { bump(Lane.DEVICE) } ?: return null
        val allowed = LineChecks.numbersIn(r.digestText + " " + r.facts.values.joinToString(" "))
        val ok = LineChecks.accept(out, allowed, r.allowedLabels, r.knownLabels, maxChars = if (r.kind == LineKind.PAGE_READING) 320 else 160)
        return ok?.let { LiveLine(it, Lane.DEVICE) }
    }

    private suspend fun cloudLane(r: LiveRequest, c: LiveCfg, current: () -> Boolean): LiveLine? {
        // The summary is taken only for kinds that may carry it, and only when the person's switch gave one.
        val usage = r.shareUsage?.takeIf { r.kind.takesUsage }
        when (r.kind.cloud) {
            CloudMode.NEVER -> if (usage == null) return null
            CloudMode.FLAG -> if (!c.hauntCloud) return null
            CloudMode.ALWAYS -> {}
        }
        if (!r.cloudAllowed || count(Lane.CLOUD) >= c.cloudDailyCap) return null
        val ctx = CloudContext(r.kind, r.partOfDay, r.dayType, r.cloudGoal, r.tapWord)
        val prompt = if (usage != null) CloudPromptBuilder.withUsage(ctx, usage) else CloudPromptBuilder.build(ctx)
        val out = ask(c.cloudTimeoutMs, current) { model.cloud(prompt, r.kind.outTokens) }.also { bump(Lane.CLOUD) } ?: return null
        // Numbers and app names in the reply must come from what was actually sent: the goal text and, if shared, the summary.
        val numbers = LineChecks.numbersIn(r.cloudGoal) + (usage?.let { LineChecks.numbersIn(it.text) } ?: emptySet())
        val ok = LineChecks.accept(out, numbers, usage?.labels ?: emptySet(), r.knownLabels, if (usage == null) CloudPromptBuilder.PLACEHOLDERS else emptySet()) ?: return null
        return LineChecks.fill(ok, r.fills)?.let { LiveLine(it, Lane.CLOUD) }
    }

    private fun factsText(r: LiveRequest) = r.facts.entries.joinToString("\n") { "${it.key}=${it.value}" }

    /** Runs [f] with a timeout, and stops it early when a newer request of the same kind (or a dismissal) makes it pointless. */
    private suspend fun ask(timeoutMs: Long, current: () -> Boolean, f: suspend () -> String?): String? =
        try {
            withTimeout(timeoutMs) {
                coroutineScope {
                    val d = async { f() }
                    val watcher = launch { while (true) { delay(100); if (!current()) { d.cancel(); break } } }
                    try { d.await() } catch (e: CancellationException) { if (!currentCoroutineContext().isActive) throw e else null } finally { watcher.cancel() }
                }
            }?.takeIf { it.isNotBlank() }
        } catch (e: TimeoutCancellationException) { null }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { null }

    companion object {
        const val KEY_RECENT = "live.recent"
        const val MAX_RECENT = 10
    }
}
