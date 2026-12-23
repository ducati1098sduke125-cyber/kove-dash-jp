package com.kovedash.app.project

internal class ParkingGate {
    private var since: Long? = null
    private var previous: Long? = null

    fun ready(now: Long, speed: Double?, fixTime: Long?, blocked: Boolean): Boolean {
        if (blocked || speed != 0.0 || fixTime == null || now - fixTime !in 0L..3000L) {
            since = null
            return false
        }
        if (previous?.let { now - it > 3000 } == true) since = null
        previous = now
        val start = since ?: now.also { since = it }
        return now - start >= 5000
    }
}

internal fun captureAspect(width: Int, height: Int): Float =
    if (width > 0 && height > 0) width.toFloat() / height else 0f
