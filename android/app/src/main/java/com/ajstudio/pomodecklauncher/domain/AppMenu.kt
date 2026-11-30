package com.ajstudio.pomodecklauncher.domain

/** One app shortcut the app itself offers (a chat, a camera mode). */
data class ShortcutRef(val id: String, val label: String)

/**
 * What the "More" step of the long-press bubble offers for one app. Pure, so it can be tested.
 * Everything here is a plain request the person makes; nothing changes an app or the layout on its own.
 */
object AppMenu {
    const val MAX_SHORTCUTS = 3

    sealed class Item {
        data class Shortcut(val ref: ShortcutRef) : Item()
        object Info : Item()
        object Uninstall : Item()
    }

    /** Our own package never shows in our app list, search or Pomo's open-app tool. */
    fun <T> withoutOwn(apps: List<T>, ownPackage: String, pkg: (T) -> String): List<T> = apps.filter { pkg(it) != ownPackage }

    /**
     * Shortcuts first (blank names dropped, repeats dropped, at most [MAX_SHORTCUTS]), then App info.
     * Uninstall is offered only for apps the person installed: the system opens its own confirm screen.
     */
    fun items(isSystem: Boolean, shortcuts: List<ShortcutRef>): List<Item> =
        shortcuts.filter { it.label.isNotBlank() }.distinctBy { it.id }.take(MAX_SHORTCUTS).map { Item.Shortcut(it) } +
            Item.Info + (if (isSystem) emptyList() else listOf(Item.Uninstall))
}
