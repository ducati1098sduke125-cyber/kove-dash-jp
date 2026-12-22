package com.kovedash.app.ui

import org.junit.Assert.*
import org.junit.Test

class IdleLimitTest {
    @Test fun threshold() {
        val c = IdleCycle()
        fun tick(t: Long, speed: Double?) = c.tick(t, speed, 0, false, setOf("a", "b"), 10)
        for (i in 0..4) assertNull(tick(i * 1000L, 10 / 3.6))
        assertNotNull(tick(5000, 10 / 3.6))
        assertNull(tick(5001, 10.01 / 3.6))
        assertNull(tick(5002, 0.0))
        assertFalse(withinIdleLimit(null, 10))
        assertFalse(withinIdleLimit(Double.NaN, 10))
        assertFalse(withinIdleLimit(0.001, 0))
        assertTrue(withinIdleLimit(0.0, 0))
    }

    @Test fun keepClearOfSpeedAndCourse() {
        for (aspect in listOf(0.1f, 1f, 4f)) {
            val p = compactIdle(1280, 640, aspect, 100)
            assertTrue(p.left > 1000 && p.top >= 480)
            assertTrue(p.left + p.width <= 1280 && p.top + p.height <= 640)
        }
    }
}
