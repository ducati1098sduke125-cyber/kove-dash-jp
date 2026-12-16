package com.kovedash.app.ui

import org.junit.Assert.*
import org.junit.Test

class IdleCycleTest {
    private val cycle = IdleCycle()
    private val pool = (1..8).map { it.toString() }.toSet()

    @Test fun shuffleAndGaps() {
        var last: String? = null
        var time = 0L
        repeat(100) {
            val seen = mutableSetOf<String>()
            repeat(8) {
                assertNull(cycle.tick(time, 0.0, 0, false, pool))
                assertNull(cycle.tick(time + 2500, 0.0, 0, false, pool))
                assertNull(cycle.tick(time + 4999, 0.0, 0, false, pool))
                val id = cycle.tick(time + 5000, 0.0, 0, false, pool)!!
                assertNotEquals(last, id)
                last = id
                seen.add(id)
                cycle.stop()
                time += 11000
            }
            assertEquals(pool, seen)
        }
    }

    @Test fun interrupts() {
        listOf(Triple(null, 0L, false), Triple(0.01, 0L, false), Triple(0.0, 3001L, false),
            Triple(0.0, -1L, false), Triple(0.0, 0L, true)).forEachIndexed { i, (speed, age, blocked) ->
            val t = i * 10000L
            assertNull(cycle.tick(t, 0.0, 0, false, pool))
            assertNull(cycle.tick(t + 2500, 0.0, 0, false, pool))
            assertNotNull(cycle.tick(t + 5000, 0.0, 0, false, pool))
            assertNull(cycle.tick(t + 5100, speed, age, blocked, pool))
        }
    }
}
