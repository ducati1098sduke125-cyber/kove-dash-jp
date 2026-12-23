package com.kovedash.app.ui

import com.kovedash.app.navshare.*
import org.junit.Assert.assertEquals
import org.junit.Test

class CompatSequenceTest {
    private val seq = CompatSequence()

    @Test fun singleAndConfirm() {
        assertEquals(CompatResult.PLUS, seq.press(0, 0))
        assertEquals(CompatResult.MINUS, seq.press(2, 200))
        assertEquals(CompatResult.ASK, seq.press(1, 500))
        assertEquals(CompatResult.IGNORE, seq.press(1, 900))
        assertEquals(CompatResult.RESET, seq.press(0, 1100))
        assertEquals(CompatResult.PLUS, seq.press(0, 1500))
    }

    @Test fun cancellationAndTimeout() {
        seq.press(1, 0)
        assertEquals(CompatResult.CANCEL, seq.press(2, 800))
        seq.press(1, 1500)
        assertEquals(CompatResult.CANCEL, seq.press(0, 1600))
        seq.press(1, 2000)
        assertEquals(CompatResult.PLUS, seq.press(0, 5001))
        seq.press(1, 6000)
        seq.clear()
        assertEquals(CompatResult.PLUS, seq.press(0, 7000))
    }
}

class VehicleRemoteTest {
    @Test fun backgroundOnlyForExplicitVehicleRally() {
        for (i in 0..63) {
            fun flag(bit: Int) = (i and bit) != 0
            val actual = vehicleRemoteActive(flag(1),flag(2),flag(4),flag(8),flag(16),flag(32))
            assertEquals(i in listOf(23,39,55), actual)
        }
    }
    @Test fun googleLabels() {
        assertEquals("← 左折  150 m  国道", NavUpdate(Maneuver.TURN_LEFT,"国道",150).turnLabel())
        assertEquals("案内", NavUpdate(Maneuver.UNKNOWN,"",-1).turnLabel())
        assertEquals("→ 右折  1.2 km", NavUpdate(Maneuver.TURN_RIGHT,"",1200).turnLabel())
    }
}
