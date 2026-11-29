package com.ajstudio.pomodecklauncher.domain

enum class IconStyle { ONE_COLOUR, ORIGINAL }
enum class GhostMode { FADE, LEAVE }
enum class Side { RIGHT, LEFT }

/** How the home screen looks. Saved in the phone's own database (meta table), applied live. */
data class LookPrefs(
    val icons: IconStyle = IconStyle.ONE_COLOUR,
    val columns: Int = 4,
    val side: Side = Side.RIGHT,
    val ghosts: GhostMode = GhostMode.FADE,
    /** Ghost apps drift and show an outline. Off keeps them plain and still. */
    val halloween: Boolean = true,
) {
    fun toMap(): Map<String, String> = mapOf(
        "look.icons" to icons.name, "look.columns" to columns.toString(), "look.side" to side.name,
        "look.ghosts" to ghosts.name, "look.halloween" to if (halloween) "1" else "0",
    )

    /** One tap to calm everything: no ghosts, no spooky style. Haunted apps are cleared by the caller. */
    fun hauntingOff() = copy(ghosts = GhostMode.LEAVE, halloween = false)

    companion object {
        val KEYS = listOf("look.icons", "look.columns", "look.side", "look.ghosts", "look.halloween")

        fun from(get: (String) -> String?): LookPrefs {
            val d = LookPrefs()
            return LookPrefs(
                icons = runCatching { IconStyle.valueOf(get("look.icons")!!) }.getOrDefault(d.icons),
                columns = if (get("look.columns") == "5") 5 else 4,
                side = runCatching { Side.valueOf(get("look.side")!!) }.getOrDefault(d.side),
                ghosts = runCatching { GhostMode.valueOf(get("look.ghosts")!!) }.getOrDefault(d.ghosts),
                halloween = get("look.halloween")?.let { it == "1" } ?: d.halloween,
            )
        }
    }
}
