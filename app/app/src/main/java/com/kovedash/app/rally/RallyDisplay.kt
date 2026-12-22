package com.kovedash.app.rally

import kotlin.math.abs
import kotlin.math.pow

// Display only. Never use these estimates for the odometer or media gates.
internal fun smoothReading(previous: Double?, sample: Double, ageMs: Long?, course: Boolean): Double {
    if (previous == null || ageMs == null || ageMs !in 0..3000L) return sample
    if (!course && sample == 0.0) return 0.0
    val delta = if (course) (sample - previous + 540.0) % 360.0 - 180.0 else sample - previous
    val scale = if (course) 20.0 else 2.0 // degrees or m/s
    val gain = 0.25 + 0.75 * (abs(delta) / scale).coerceAtMost(1.0)
    val alpha = 1.0 - (1.0 - gain).pow(ageMs.coerceAtLeast(100) / 1000.0)
    val result = previous + alpha * delta
    return if (course) (result + 360.0) % 360.0 else result
}
