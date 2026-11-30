package com.ajstudio.pomodecklauncher.ai

import android.content.Context
import android.os.PowerManager
import com.ajstudio.pomodecklauncher.data.Apps
import com.ajstudio.pomodecklauncher.data.Ghosts
import com.ajstudio.pomodecklauncher.data.SqliteUsageStore
import com.ajstudio.pomodecklauncher.data.UsageIngestor
import com.ajstudio.pomodecklauncher.domain.CloudPrompt
import com.ajstudio.pomodecklauncher.domain.CloudSummary
import com.ajstudio.pomodecklauncher.domain.CloudUsage
import com.ajstudio.pomodecklauncher.domain.DevicePrompt
import com.ajstudio.pomodecklauncher.domain.DigestSnap
import com.ajstudio.pomodecklauncher.domain.FactLines
import com.ajstudio.pomodecklauncher.domain.LineKind
import com.ajstudio.pomodecklauncher.domain.Lane
import com.ajstudio.pomodecklauncher.domain.LiveEngine
import com.ajstudio.pomodecklauncher.domain.LiveLine
import com.ajstudio.pomodecklauncher.domain.LiveModel
import com.ajstudio.pomodecklauncher.domain.LiveRequest
import com.ajstudio.pomodecklauncher.domain.PagesData
import com.ajstudio.pomodecklauncher.domain.PartOfDay
import com.ajstudio.pomodecklauncher.domain.Recall
import com.ajstudio.pomodecklauncher.domain.Route
import com.ajstudio.pomodecklauncher.domain.Sessionizer
import com.ajstudio.pomodecklauncher.domain.UsageDigest
import com.ajstudio.pomodecklauncher.domain.UsagePages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/**
 * The phone side of live lines. It builds the real usage data on the phone (digest and pages), hands it to the pure
 * [LiveEngine], and keeps the model calls, the counters and the stored recent lines in one place.
 * Usage only ever goes to [HybridAi.lineDevice]. The cloud call gets a prompt made by CloudPromptBuilder and nothing else.
 */
object LiveAi {
    private object Model : LiveModel {
        override suspend fun device(p: DevicePrompt, maxTokens: Int) = HybridAi.lineDevice(p, maxTokens)
        override suspend fun cloud(p: CloudPrompt, maxTokens: Int) = HybridAi.lineCloud(p, maxTokens)
    }

    @Volatile private var engine: LiveEngine? = null

    private fun engine(c: Context): LiveEngine = engine ?: synchronized(this) {
        engine ?: SqliteUsageStore.get(c).let { store ->
            LiveEngine(
                Model, store::meta, store::setMeta, System::currentTimeMillis, { LocalDate.now().toString() }, { AiConfig.live },
                { runCatching { c.getSystemService(PowerManager::class.java).isPowerSaveMode }.getOrDefault(false) },
            ).also { engine = it }
        }
    }

    // --- The pages and the digest, built from this phone's own events, kept for a minute ---

    private class Built(val at: Long, val pages: PagesData, val labels: Set<String>)
    @Volatile private var built: Built? = null
    private const val KEEP_MS = 60_000L
    private const val LOOK_BACK_MS = 15L * 86_400_000L

    /** Null without Usage access. Build off the main thread. */
    suspend fun pages(c: Context, fresh: Boolean = false): PagesData? = withContext(Dispatchers.IO) {
        if (!Ghosts.hasAccess(c)) return@withContext null
        val now = System.currentTimeMillis()
        built?.takeIf { !fresh && now - it.at < KEEP_MS }?.let { return@withContext it.pages }
        val store = SqliteUsageStore.get(c)
        UsageIngestor.ingest(c, store, now)
        val labels = Apps.load(c).associate { it.component.packageName to it.label }
        val sessions = Sessionizer.build(store.events(now - LOOK_BACK_MS, now), now)
        val own = c.packageName
        // Only apps the person can open count, as on the old insight screen: system parts with no icon are left out.
        val p = UsagePages.build(sessions, now, ZoneId.systemDefault(), { labels[it] ?: it }, { it == own || it !in labels })
        built = Built(now, p, labels.values.toSet())
        p
    }

    /** Every app name on the phone, for the "no made-up app" check. */
    private fun knownLabels(c: Context): Set<String> = built?.labels ?: runCatching { Apps.load(c).map { it.label }.toSet() }.getOrDefault(emptySet())

    /** The summary for a chat or typed question that goes to the cloud. Null while the switch is off or without Usage access. */
    suspend fun cloudUsage(c: Context): CloudUsage? = withContext(Dispatchers.IO) {
        val store = SqliteUsageStore.get(c)
        if (!CloudSummary.isOn(store::meta)) return@withContext null
        CloudSummary.share(true, pages(c)?.let { UsageDigest.from(it) })
    }

    /** The exact text "See what is sent" shows. Built the same way as the real one, whatever the switch says. */
    suspend fun cloudPreview(c: Context): String = withContext(Dispatchers.IO) { CloudSummary.preview(pages(c, fresh = true)?.let { UsageDigest.from(it) }) }

    /** The switch changed: lines written under the old setting are not reused. */
    fun switchChanged() { engine?.clearCache() }

    /** Clears what live lines kept: recent lines, the snapshot, today's counters and the cache. Called by "Delete everything". */
    fun forget(c: Context) {
        SqliteUsageStore.get(c).clearMeta("live.")
        engine?.clearCache()
        built = null
    }

    /**
     * One live line. [facts] are the event's own facts (app name, minutes). The digest of real usage is added here.
     * Returns null when nothing should be said (no model, nothing to state, or the line is no longer wanted).
     */
    suspend fun line(
        c: Context, kind: LineKind, facts: Map<String, String> = emptyMap(), target: String = "", asked: Boolean = false,
        fills: Map<String, String> = emptyMap(), tapWord: String = "", withDigest: Boolean = true, pkg: String? = null, valid: () -> Boolean = { true },
    ): LiveLine? = withContext(Dispatchers.IO) {
        val store = SqliteUsageStore.get(c)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val hour = java.time.Instant.ofEpochMilli(now).atZone(zone).hour
        val prev = DigestSnap.decode(store.meta(DigestSnap.KEY))
        val digest = if (withDigest) pages(c)?.let { UsageDigest.from(it, prev) } else null
        val appFacts = if (pkg != null) pages(c)?.app(pkg)?.let {
            mapOf("app_today_min" to ((it.todayMs + 30_000) / 60_000).toString(), "app_opens_today" to it.opensToday.toString(),
                "week" to ((it.weekMs + 30_000) / 60_000).toString())
        }.orEmpty() else emptyMap()
        val allFacts = (if (digest != null && !digest.isEmpty) FactLines.digestFacts(digest) else emptyMap()) + appFacts + facts
        val allowed = buildSet {
            digest?.let { addAll(it.labels()) }
            facts["label"]?.let { add(it) }
            fills["{app}"]?.let { add(it) }
        }
        val r = LiveRequest(
            kind = kind, partOfDay = PartOfDay.of(hour), dayType = PartOfDay.dayType(now, zone),
            digestText = digest?.text().orEmpty(), facts = allFacts,
            remembered = Recall.pick(store.all(), kind.moment, Route.ON_DEVICE_ONLY),
            cloudGoal = Recall.pick(store.all(), PartOfDay.of(hour), Route.CLOUD_POSSIBLE),
            tapWord = tapWord, allowedLabels = allowed, knownLabels = knownLabels(c), fills = fills, target = target, asked = asked,
            cloudAllowed = AiConfig.routing.allows(Job.LINE), valid = valid,
            // Read from the switch on every call, so turning it off stops sending with the next request.
            shareUsage = CloudSummary.share(CloudSummary.isOn(store::meta), digest),
            pomoName = store.meta(com.ajstudio.pomodecklauncher.domain.Onboarding.NAME).orEmpty(),
        )
        // A failure here means no line, never a crash: the buttons and numbers around it already work without it.
        val line = try { engine(c).request(r) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) { null }
        if (line != null && line.lane == Lane.DEVICE && digest != null) store.setMeta(DigestSnap.KEY, digest.snap().encode())
        line
    }
}
