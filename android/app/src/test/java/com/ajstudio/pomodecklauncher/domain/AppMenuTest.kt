package com.ajstudio.pomodecklauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AppMenuTest {
    private fun s(id: String, l: String = id) = ShortcutRef(id, l)

    @Test fun `user app gets shortcuts then info then uninstall`() {
        val r = AppMenu.items(false, listOf(s("a"), s("b")))
        assertEquals(listOf(AppMenu.Item.Shortcut(s("a")), AppMenu.Item.Shortcut(s("b")), AppMenu.Item.Info, AppMenu.Item.Uninstall), r)
    }

    @Test fun `system app has no uninstall`() {
        assertEquals(listOf<AppMenu.Item>(AppMenu.Item.Info), AppMenu.items(true, emptyList()))
    }

    @Test fun `shortcuts are capped and cleaned`() {
        val r = AppMenu.items(true, listOf(s("a"), s("a"), s("b", " "), s("c"), s("d"), s("e")))
        assertEquals(listOf("a", "c", "d"), r.filterIsInstance<AppMenu.Item.Shortcut>().map { it.ref.id })
    }

    @Test fun `own package is left out`() {
        assertEquals(listOf("x.y"), AppMenu.withoutOwn(listOf("a.b", "x.y"), "a.b") { it })
    }
}
