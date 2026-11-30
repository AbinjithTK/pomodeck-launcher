package com.ajstudio.pomodecklauncher.data

/** Where the arrangement is kept: three small calls, so tests can use a map. */
interface LayoutStorage {
    fun layoutGet(k: String): String?
    fun layoutPut(k: String, v: String)
    fun layoutRemove(k: String)
}

/** The quick buttons on the home screen. Search and Deck can be moved but never hidden. */
data class Essential(val id: String, val shown: Boolean = true) {
    val locked get() = id == SEARCH || id == DECK

    companion object {
        const val SEARCH = "search"
        const val ASK = "ask"
        const val DECK = "deck"
        val all = listOf(SEARCH, ASK, DECK)

        /** Known ids only, once each, every id present, locked ones shown. */
        fun normalize(list: List<Essential>): List<Essential> {
            val seen = LinkedHashMap<String, Essential>()
            list.filter { it.id in all }.forEach { seen.putIfAbsent(it.id, it) }
            all.forEach { seen.putIfAbsent(it, Essential(it)) }
            return seen.values.map { if (it.locked) it.copy(shown = true) else it }
        }

        fun default() = normalize(emptyList())
        fun toggle(list: List<Essential>, id: String) =
            normalize(list.map { if (it.id == id && !it.locked) it.copy(shown = !it.shown) else it })
        /** Move one button [by] places (negative is earlier). */
        fun shift(list: List<Essential>, id: String, by: Int): List<Essential> {
            val i = list.indexOfFirst { it.id == id }
            if (i < 0) return list
            val j = (i + by).coerceIn(0, list.lastIndex)
            return list.toMutableList().also { it.add(j, it.removeAt(i)) }
        }
    }
}

/**
 * The person's arrangement. [grid] and [dock] hold component names (flattened).
 * [dock] is null until the person first edits it; then the phone's default dock is used.
 */
data class Layout(val grid: List<String>, val dock: List<String>?, val essentials: List<Essential>, val favs: Boolean = false) {
    fun encode(): String = buildList {
        add("g\t" + grid.joinToString("\t"))
        if (dock != null) add("d\t" + dock.joinToString("\t"))
        if (favs) add("f\t1")
        add("e\t" + essentials.joinToString("\t") { it.id + ":" + (if (it.shown) "1" else "0") })
    }.joinToString("\n")

    companion object {
        const val MAX_DOCK = 5

        fun decode(text: String?): Layout? {
            if (text.isNullOrBlank()) return null
            var grid: List<String>? = null
            var dock: List<String>? = null
            var ess = Essential.default()
            var favs = false
            for (line in text.lines()) {
                val parts = line.split("\t")
                val rest = parts.drop(1).filter { it.isNotEmpty() }
                when (parts[0]) {
                    "g" -> grid = rest
                    "d" -> dock = rest
                    "f" -> favs = rest.firstOrNull() == "1"
                    "e" -> ess = Essential.normalize(rest.mapNotNull {
                        val kv = it.split(":"); if (kv.size == 2) Essential(kv[0], kv[1] == "1") else null
                    })
                }
            }
            return Layout(grid ?: return null, dock, ess, favs)
        }
    }
}

/** What the screen shows after the saved arrangement meets the apps that are installed now. */
/** [favs] true: [grid] is only the favourites (home shows just these); false: the grid holds every app. */
data class Resolved<T>(val grid: List<T>, val dock: List<T>, val essentials: List<Essential>, val favs: Boolean = false)

/** [key] turns an app into its saved name (the flattened component). */
class LayoutStore<T>(private val storage: LayoutStorage, private val key: (T) -> String, private val now: () -> Long = System::currentTimeMillis) {

    fun load(): Layout? = Layout.decode(storage.layoutGet(CURRENT))

    /**
     * Saved order first (apps no longer installed drop out), then new apps in name order at the end.
     * Nothing is written, so an app that is only briefly missing keeps its place.
     * With no saved layout this is the plain sorted grid and the phone's default dock.
     */
    fun resolve(all: List<T>, defaultDock: List<T>): Resolved<T> {
        val saved = load() ?: return Resolved(all.filter { it !in defaultDock }, defaultDock, Essential.default())
        val byName = all.associateBy(key)
        val dock = (saved.dock?.mapNotNull { byName[it] } ?: defaultDock).distinct().take(Layout.MAX_DOCK)
        val placed = dock.toMutableSet()
        val grid = ArrayList<T>()
        saved.grid.mapNotNull { byName[it] }.forEach { if (placed.add(it)) grid.add(it) }
        // Favourites mode: an app that is not saved stays in search only. Nothing is added to home on its own.
        if (!saved.favs) all.filter { it !in placed }.forEach { grid.add(it) } // [all] is already sorted by name
        return Resolved(grid, dock, saved.essentials, saved.favs)
    }

    /** Save a new arrangement and keep the one it replaces for [UNDO_MS]. */
    fun commit(previous: Resolved<T>, next: Resolved<T>) {
        storage.layoutPut(UNDO, encode(previous))
        storage.layoutPut(UNDO_AT, now().toString())
        storage.layoutPut(CURRENT, encode(next))
    }

    /**
     * Save an arrangement the phone made for a haunted app. Unlike [commit] this leaves the person's own Undo
     * (their last edit and its 24 h clock) exactly as it was.
     */
    fun replace(next: Resolved<T>) { storage.layoutPut(CURRENT, encode(next)) }

    /** Apps the person hid. They stay out of home and search and are always listed in the Deck with Unhide. Not part of Undo. */
    fun hidden(): Set<String> = storage.layoutGet(HIDDEN)?.split("\n")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
    fun setHidden(keys: Set<String>) { if (keys.isEmpty()) storage.layoutRemove(HIDDEN) else storage.layoutPut(HIDDEN, keys.sorted().joinToString("\n")) }

    fun undoAvailable(): Boolean = undoAt()?.let { isFresh(it, now()) } == true && storage.layoutGet(UNDO) != null

    /** Put the previous arrangement back. One level: a second call does nothing. */
    fun undo(): Boolean {
        if (!undoAvailable()) return false
        val prev = storage.layoutGet(UNDO) ?: return false
        storage.layoutPut(CURRENT, prev)
        storage.layoutRemove(UNDO)
        storage.layoutRemove(UNDO_AT)
        return true
    }

    private fun undoAt() = storage.layoutGet(UNDO_AT)?.toLongOrNull()

    private fun encode(r: Resolved<T>) = Layout(r.grid.map(key), r.dock.map(key), r.essentials, r.favs).encode()

    companion object {
        const val CURRENT = "current"
        const val UNDO = "undo"
        const val UNDO_AT = "undo_at"
        const val HIDDEN = "hidden"
        const val UNDO_MS = 24L * 60 * 60 * 1000
        fun isFresh(at: Long, now: Long) = now - at in 0..UNDO_MS
    }
}
