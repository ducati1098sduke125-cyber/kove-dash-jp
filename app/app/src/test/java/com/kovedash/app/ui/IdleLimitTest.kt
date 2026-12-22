package com.kovedash.app.ui

import org.junit.Assert.*
import org.junit.Test

class IdleLimitTest {
    @Test fun twentyKmh() {
        val c = IdleCycle()
        fun tick(t: Long, speed: Double) = c.tick(t, speed / 3.6, 0, false, setOf("a", "b"), 20)
        for (i in 0..4) assertNull(tick(i * 1000L, 20.0))
        assertNotNull(tick(5000, 20.0))
        assertNull(tick(5001, 20.01))
        assertFalse(withinIdleLimit(21 / 3.6, 30))
    }

    @Test fun fitsVisibleBand() {
        for (compact in listOf(false, true))
            for (aspect in listOf(.2f, 1f, 2f, 5f))
                for (size in 10..100 step 5)
                    for (x in listOf(0f, .5f, 1f)) for (y in listOf(0f, .5f, 1f)) {
                        val p = visibleIdle(1280, 640, aspect, size, x, y, compact)
                        assertTrue(p.left >= 40 && p.left + p.width <= 1240)
                        assertTrue(p.top >= 88 && p.top + p.height <= 520)
                        assertTrue(kotlin.math.abs(p.height * aspect - p.width) <= (1 + aspect) / 2 + .001)
                    }
    }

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
            val p = visibleIdle(1280, 640, aspect, 100, 0f, 0f, true)
            assertTrue(p.left > 1000 && p.top >= 430)
            assertTrue(p.left + p.width <= 1280 && p.top + p.height <= 520)
        }
    }
}
