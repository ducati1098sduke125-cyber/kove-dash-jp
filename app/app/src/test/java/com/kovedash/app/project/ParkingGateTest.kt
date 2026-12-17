package com.kovedash.app.project

import org.junit.Assert.*
import org.junit.Test

class ParkingGateTest {
    private fun parked(): ParkingGate {
        val gate = ParkingGate()
        repeat(5) {
            val t = it * 1000L
            assertFalse(gate.ready(t, 0.0, t, false))
        }
        assertTrue(gate.ready(5000, 0.0, 5000, false))
        return gate
    }

    @Test fun interrupts() {
        for (speed in listOf(0.01, 12.0, null, Double.NaN)) {
            val gate = parked()
            assertFalse(gate.ready(5010, speed, 5010, false))
            assertFalse(gate.ready(5100, 0.0, 5100, false))
        }
        assertFalse(parked().ready(5100, 0.0, 5100, true))
    }

    @Test fun invalidLocationOrPausedMonitor() {
        for (stamp in listOf(null, 2099L, 5200L)) {
            assertFalse(parked().ready(5100, 0.0, stamp, false))
        }
        assertFalse(parked().ready(9000, 0.0, 9000, false))
    }
}
