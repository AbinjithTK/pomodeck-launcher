package com.ajstudio.pomodecklauncher.domain

/** Where a prompt may end up. */
enum class Route { CLOUD_POSSIBLE, ON_DEVICE_ONLY }

/**
 * Picks the few memories worth putting in a prompt. Capped by characters, because the
 * on-device prompt budget is small. Prompts that can reach the cloud get goal text only.
 */
object Recall {
    const val CAP = 600
    private const val HEADER = "What Pomo remembers:"
    private const val MAX_LINE = 120

    fun pick(all: List<MemoryItem>, prompt: String, route: Route, cap: Int = CAP, maxItems: Int = 8): String {
        val allowed = all.filter {
            when (route) {
                Route.CLOUD_POSSIBLE -> it.kind == MemKind.GOAL && it.sensitivity == Sensitivity.CLOUD_OK
                Route.ON_DEVICE_ONLY -> it.kind != MemKind.WORKS
            }
        }
        if (allowed.isEmpty()) return ""
        val words = prompt.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 2 }.toSet()
        fun score(m: MemoryItem): Double {
            val hits = words.count { m.text.lowercase().contains(it) }
            val base = when (m.kind) { MemKind.GOAL -> 3.0; MemKind.FACT -> 1.0; else -> 0.5 }
            return base + hits * 2 + m.weight * 0.1
        }
        val out = StringBuilder(HEADER)
        var n = 0
        for (m in allowed.sortedWith(compareByDescending<MemoryItem> { score(it) }.thenByDescending { it.updated })) {
            if (n == maxItems) break
            val line = "\n- " + m.text.replace('\n', ' ').trim().take(MAX_LINE)
            if (out.length + line.length > cap) continue
            out.append(line); n++
        }
        return if (n == 0) "" else out.toString()
    }
}

/** Turns accepted and dismissed suggestions into "works" memories, and reads them back. */
object Learning {
    private const val ACCEPT = 1.0
    private const val DISMISS = -1.0

    fun insightKey(kind: InsightKind) = "insight:" + kind.name
    const val HAUNT_OFFER = "offer:haunt"

    fun record(store: MemoryStore, key: String, accepted: Boolean, now: Long) =
        store.bump(key, if (accepted) ACCEPT else DISMISS, now)

    fun weights(store: MemoryStore?): (InsightKind) -> Double {
        val w = store?.all()?.filter { it.kind == MemKind.WORKS }?.associate { it.text to it.weight }.orEmpty()
        return { k -> w[insightKey(k)] ?: 0.0 }
    }
}
