package com.kovedash.app.ui

import org.junit.Assert.*
import org.junit.Test

class SwitchMenuTest {
    @Test fun navigation() {
        val menu = SwitchMenu()
        val opened = menu.press(SwitchKey.SET, false)
        assertNull(opened.second)
        assertEquals(0, opened.first.selected)
        val next = opened.first.press(SwitchKey.DOWN, false).first
        assertEquals(1, next.selected)
        assertEquals(menu to MenuAction.RALLY, next.press(SwitchKey.SET, false))
        assertEquals(menu to null, next.press(SwitchKey.BACK, false))
        assertEquals(0, menu.press(SwitchKey.UP, true).first.selected)
        assertEquals(5, menu.press(SwitchKey.UP, false).first.selected)
        assertEquals(0, SwitchMenu(5).press(SwitchKey.DOWN, false).first.selected)
    }

    @Test fun duplicateBindingMoves() {
        val before = mapOf(SwitchKey.BACK to "1", SwitchKey.SET to "2")
        assertEquals(mapOf(SwitchKey.SET to "1"), bindSwitch(before, SwitchKey.SET, "1"))
    }
}
