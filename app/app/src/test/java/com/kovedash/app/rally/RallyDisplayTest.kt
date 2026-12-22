package com.kovedash.app.rally

import org.junit.Assert.*
import org.junit.Test

class RallyDisplayTest {
    @Test fun northAndTurns() {
        assertTrue(smoothReading(359.0, 1.0, 1000, true) > 359.0)
        assertTrue(smoothReading(1.0, 359.0, 1000, true) < 1.0)
        assertEquals(90.0, smoothReading(359.0, 90.0, 1000, true), 0.01)
    }

    @Test fun jitterAndFreshStart() {
        assertTrue(smoothReading(12.0, 12.3, 1000, false) in 12.01..12.2)
        assertEquals(0.0, smoothReading(0.4, 0.0, 1000, false), 0.0)
        assertEquals(12.3, smoothReading(12.0, 12.3, 5000, false), 0.0)
    }
}
