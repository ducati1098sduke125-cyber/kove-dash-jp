package com.kovedash.app.ui

import org.junit.Assert.*
import org.junit.Test

class RemotePressTest {
    @Test fun defaultMapButtonsAndMenu() {
        val closed = SwitchMenu()
        assertEquals(MenuAction.IN, testMenu(closed, defaultRemoteAction(0)).second)
        assertEquals(MenuAction.OUT, testMenu(closed, defaultRemoteAction(2)).second)
        val opened = testMenu(closed, defaultRemoteAction(1)).first
        assertEquals(0, opened.selected)
        assertEquals(1, testMenu(opened, defaultRemoteAction(2, menuOpen = true)).first.selected)
        assertEquals(5, testMenu(opened, defaultRemoteAction(0, menuOpen = true)).first.selected)
        for (slot in 0..2) assertEquals(slot, defaultRemoteAction(slot, map = false))
    }

    @Test fun zoomLimitsAndFractionalLevels() {
        assertEquals(17.5, zoomStep(16.5, MenuAction.IN), 0.0)
        assertEquals(15.5, zoomStep(16.5, MenuAction.OUT), 0.0)
        assertEquals(1.0, zoomStep(1.0, MenuAction.OUT), 0.0)
        assertEquals(20.0, zoomStep(19.8, MenuAction.IN), 0.0)
    }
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

    @Test fun rallyControlsOnlyWhileModeIsStable() {
        fun press(slot: Int, open: Boolean = false) = RemotePress(slot, 0, false, slot, -1, true, open)
        assertEquals(RallyCommand.PLUS, press(0).rallyCommand(100,false,false,true,false))
        assertEquals(RallyCommand.MINUS, press(2).rallyCommand(100,false,false,true,false))
        assertEquals(RallyCommand.SET, press(1).rallyCommand(100,false,false,true,false))
        assertNull(press(1).rallyCommand(1999,false,false,true,false))
        assertEquals(RallyCommand.RESET, press(1).rallyCommand(2000,false,false,true,false))
        assertEquals(RallyCommand.BACK, press(1,true).rallyCommand(2500,false,false,true,true))
        assertNull(press(1,true).rallyCommand(2500,false,false,true,false))
        assertNull(press(1).rallyCommand(2500,true,false,true,false))
        assertNull(press(1).rallyCommand(2500,false,false,false,false))
        assertNull(press(1).rallyCommand(2500,false,true,true,false))
    }

    @Test fun standaloneRallyDoesNotNeedVehicleOrChangeProjectionRules() {
        assertTrue(rallySourceAllowed(true, false, false, false, true))
        assertTrue(rallySourceAllowed(true, false, false, true, false))
        assertFalse(rallySourceAllowed(true, true, false, true, false))
        assertFalse(rallySourceAllowed(true, false, true, true, false))
        assertFalse(rallySourceAllowed(false, false, false, true, false))
        assertTrue(rallySourceAllowed(false, false, true, true, false))
        assertFalse(rallySourceAllowed(false, false, true, false, false))
        assertFalse(rallySourceAllowed(false, false, true, true, true))
    }
}

class HybridControlsTest {
    @Test fun doubleConfirmStaysHybrid() {
        val first = SwitchMenu().press(SwitchKey.SET, rally = false, hybrid = true).first
        assertEquals(MenuAction.HYBRID.ordinal, first.selected)
        assertEquals(MenuAction.HYBRID, first.press(SwitchKey.SET, false, true).second)
        val moved = first.press(SwitchKey.DOWN, false, true).first
        assertEquals(MenuAction.MAP, moved.press(SwitchKey.SET, false, true).second)
    }
    @Test fun intercomAndUnknownPlayback() {
        assertTrue(isIntercom("Sena 50S"))
        assertFalse(isIntercom("BT13"))
        assertFalse(isIntercom(null))
        for (open in listOf(false,true)) {
            assertNull(mapMediaAction(1,false,open))
            assertEquals(MenuAction.IN, testMenu(SwitchMenu(),mapMediaAction(0,false,open)!!).second)
            assertEquals(MenuAction.OUT, testMenu(SwitchMenu(),mapMediaAction(2,false,open)!!).second)
        }
    }
    @Test fun identifiedRemote() {
        assertEquals(defaultRemoteAction(0),mapMediaAction(0,true,false))
        assertEquals(defaultRemoteAction(2),mapMediaAction(2,true,false))
        for (slot in 0..2) assertEquals(slot,mapMediaAction(slot,true,true))
    }
}

class GenericRemoteTest {
    @Test fun extraSlotsHaveNoDefaultAction() {
        for (slot in 3..5) {
            assertEquals(noRemoteAction(), defaultRemoteAction(slot))
            assertEquals(noRemoteAction(), defaultRemoteAction(slot, false))
            val menu = SwitchMenu(1)
            assertEquals(menu to null, testMenu(menu, noRemoteAction()))
        }
    }
    @Test fun anonymousIsExplicitAndNeverConfirms() {
        assertFalse(allowMediaInput(false, 0, false))
        assertTrue(allowMediaInput(false, 0, true))
        assertTrue(allowMediaInput(false, 2, true))
        assertFalse(allowMediaInput(false, 1, true))
        assertTrue(allowMediaInput(true, 1, false))
        assertTrue(isIntercom("CARDO PACKTALK"))
        assertTrue(isIntercom("B+COM 7X"))
    }
}
