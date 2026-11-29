package com.ajstudio.pomodecklauncher.domain

enum class MemKind { FACT, GOAL, NOTE, WORKS }
enum class MemSource { TOLD, LEARNED }

/** CLOUD_OK may be put in a prompt that can leave the phone. Only goal text is. */
enum class Sensitivity { CLOUD_OK, DEVICE_ONLY }

data class MemoryItem(
    val id: Long,
    val kind: MemKind,
    val text: String,
    val source: MemSource,
    val sensitivity: Sensitivity,
    val weight: Double,
    val created: Long,
    val updated: Long,
)

/** What Pomo remembers. Lives on the phone; there is no network method here on purpose. */
interface MemoryStore {
    fun all(): List<MemoryItem>
    /** Adds a told item (fact or note). Goals go through [setGoal]. */
    fun add(kind: MemKind, text: String, now: Long): Long
    /** One goal at a time: replaces any earlier goal. A blank text clears it. */
    fun setGoal(text: String, now: Long)
    /** Removes told items (not learned ones) whose text contains [query]; "goal" removes the goal. Returns how many. */
    fun forget(query: String): Int
    /** Adds [delta] to the learned weight of [text], creating it if needed; weight stays within [-LIMIT, LIMIT]. */
    fun bump(text: String, delta: Double, now: Long)
    /** Replaces the text of one told item (the user edited it). Learned items are never edited. */
    fun update(id: Long, text: String, now: Long)
    /** Removes one item by id, told or learned. */
    fun remove(id: Long)
    /** Removes everything, for "delete all". */
    fun clearAll()

    companion object { const val LIMIT = 5.0 }
}

fun sensitivityOf(kind: MemKind) = if (kind == MemKind.GOAL) Sensitivity.CLOUD_OK else Sensitivity.DEVICE_ONLY

/** The rule both stores use to decide what "forget ..." removes. */
fun forgets(item: MemoryItem, query: String): Boolean {
    if (item.source != MemSource.TOLD) return false
    val q = query.trim().lowercase().removePrefix("my ").trim()
    if (q.isEmpty()) return false
    if (item.kind == MemKind.GOAL && (q == "goal" || q == "goals")) return true
    return item.text.lowercase().contains(q)
}

fun MemoryStore.goal(): String = all().filter { it.kind == MemKind.GOAL }.maxByOrNull { it.updated }?.text.orEmpty()

class InMemoryMemoryStore : MemoryStore {
    private val items = ArrayList<MemoryItem>()
    private var next = 1L

    override fun all(): List<MemoryItem> = items.toList()

    override fun add(kind: MemKind, text: String, now: Long): Long {
        val id = next++
        items += MemoryItem(id, kind, text, MemSource.TOLD, sensitivityOf(kind), 1.0, now, now)
        return id
    }

    override fun setGoal(text: String, now: Long) {
        items.removeAll { it.kind == MemKind.GOAL }
        if (text.isNotBlank()) add(MemKind.GOAL, text.trim(), now)
    }

    override fun forget(query: String): Int {
        val gone = items.filter { forgets(it, query) }
        items.removeAll(gone.toSet())
        return gone.size
    }

    override fun bump(text: String, delta: Double, now: Long) {
        val i = items.indexOfFirst { it.kind == MemKind.WORKS && it.text == text }
        if (i < 0) {
            items += MemoryItem(next++, MemKind.WORKS, text, MemSource.LEARNED, Sensitivity.DEVICE_ONLY,
                delta.coerceIn(-MemoryStore.LIMIT, MemoryStore.LIMIT), now, now)
        } else {
            val o = items[i]
            items[i] = o.copy(weight = (o.weight + delta).coerceIn(-MemoryStore.LIMIT, MemoryStore.LIMIT), updated = now)
        }
    }

    override fun update(id: Long, text: String, now: Long) {
        val i = items.indexOfFirst { it.id == id && it.source == MemSource.TOLD }
        if (i >= 0 && text.isNotBlank()) items[i] = items[i].copy(text = text.trim(), updated = now)
    }

    override fun remove(id: Long) { items.removeAll { it.id == id } }

    override fun clearAll() { items.clear() }
}

/** One-time move of the old SharedPreferences goal and notes into the memory store. */
object MemoryMigration {
    fun import(store: MemoryStore, goal: String, notes: List<Pair<String, Long>>, now: Long) {
        if (goal.isNotBlank() && store.goal().isBlank()) store.setGoal(goal, now)
        for ((t, at) in notes) if (t.isNotBlank()) store.add(MemKind.NOTE, t.trim(), if (at > 0) at else now)
    }
}
