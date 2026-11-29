package com.ajstudio.pomodecklauncher.domain

/** What agents may read and write. The Android implementation is SQLite on the phone;
 *  tests use [InMemoryStore]. There is no network method here on purpose. */
interface UsageStore {
    fun events(from: Long, to: Long): List<UsageEvent>
    fun addEvents(events: List<UsageEvent>)
    fun dodges(from: Long, to: Long): List<Dodge>
    fun addDodge(d: Dodge)
    fun haunted(): Set<String>
    fun setHaunted(pkg: String, on: Boolean)
    /** Last time an insight with this key was saved, or null. */
    fun lastInsightAt(key: String): Long?
    fun saveInsights(insights: List<Insight>, at: Long)
    fun latestInsights(limit: Int): List<Insight>
    fun meta(key: String): String?
    fun setMeta(key: String, value: String)
    /** Delete every meta key that starts with [prefix]. */
    fun clearMeta(prefix: String)
    /** Drop raw events older than [before]. */
    fun prune(before: Long)
    /** Delete all usage events, dodges, haunted apps and insights. Settings (meta) stay. */
    fun wipe()
}

class InMemoryStore : UsageStore {
    val ev = ArrayList<UsageEvent>()
    val dg = ArrayList<Dodge>()
    private val haunt = HashSet<String>()
    private val insights = ArrayList<Pair<Long, Insight>>()
    private val metaMap = HashMap<String, String>()

    override fun events(from: Long, to: Long) = ev.filter { it.ts in from until to }
    override fun addEvents(events: List<UsageEvent>) { ev += events.filter { it !in ev } }
    override fun dodges(from: Long, to: Long) = dg.filter { it.ts in from until to }
    override fun addDodge(d: Dodge) { dg += d }
    override fun haunted(): Set<String> = haunt.toSet()
    override fun setHaunted(pkg: String, on: Boolean) { if (on) haunt += pkg else haunt -= pkg }
    override fun lastInsightAt(key: String) = insights.filter { it.second.key == key }.maxOfOrNull { it.first }
    override fun saveInsights(insights: List<Insight>, at: Long) { this.insights += insights.map { at to it } }
    override fun latestInsights(limit: Int) = insights.sortedByDescending { it.first }.take(limit).map { it.second }
    override fun meta(key: String) = metaMap[key]
    override fun setMeta(key: String, value: String) { metaMap[key] = value }
    override fun clearMeta(prefix: String) { metaMap.keys.removeAll { it.startsWith(prefix) } }
    override fun prune(before: Long) { ev.removeAll { it.ts < before } }
    override fun wipe() { ev.clear(); dg.clear(); haunt.clear(); insights.clear() }
}
