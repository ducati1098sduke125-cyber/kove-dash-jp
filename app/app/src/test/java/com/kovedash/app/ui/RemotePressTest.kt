package com.kovedash.app.ui

import org.junit.Assert.*
import org.junit.Test

class RemotePressTest {
    private val press = RemotePress(0, 100, true, 0, 1)

    @Test fun thresholdAndCancellation() {
        assertEquals(0, press.finish(699, false, true))
        assertEquals(1, press.finish(700, false, true))
        assertNull(press.finish(1000, true, true))
        assertNull(press.finish(1000, false, false))
        assertNull(press.finish(99, false, true))
        assertEquals(0, press.copy(long = -1).finish(2000, false, true))
    }

    @Test fun twoButtonsNavigateConfirmAndReturn() {
        val menu = testMenu(SwitchMenu(), 1).first
        assertEquals(0, menu.selected)
        val rally = testMenu(menu, 2).first
        assertEquals(MenuAction.RALLY, testMenu(rally, 1).second)
        assertNull(testMenu(rally, 3).first.selected)
        assertEquals(0, testMenu(rally, 0).first.selected)
    }

    @Test fun directShortcuts() {
        MenuAction.entries.forEachIndexed { i, item ->
            assertEquals(SwitchMenu() to item, testMenu(SwitchMenu(1), 4 + i))
        }
    }
}
