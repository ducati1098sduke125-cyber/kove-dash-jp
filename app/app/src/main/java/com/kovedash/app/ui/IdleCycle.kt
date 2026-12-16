package com.kovedash.app.ui

internal class IdleCycle {
    private var last: String? = null
    private var pool = emptySet<String>()
    private val bag = mutableListOf<String>()
    private var previousTick: Long? = null
    private var since: Long? = null
    private var playing: String? = null

    fun tick(now: Long, speed: Double?, age: Long, blocked: Boolean, enabled: Set<String>): String? {
        // A suspended projection cannot establish continuous standstill.
        if (previousTick?.let { now - it > 3000 } == true) stop()
        previousTick = now
        if (pool != enabled) {
            bag.retainAll(enabled)
            bag.addAll(enabled - pool)
            bag.shuffle()
            pool = enabled
            stop()
        }
        if (blocked || speed != 0.0 || age !in 0L..3000L || pool.isEmpty()) {
            stop()
            return null
        }
        playing?.let { return it }
        val start = since ?: now.also { since = it }
        if (now - start < 5000) return null
        if (bag.isEmpty()) bag.addAll(pool.shuffled())
        val index = bag.indexOfFirst { it != last }
        if (index < 0) {
            if (pool.size == 1) return null
            // An edit can leave only the previous clip in the bag.
            bag.clear()
            bag.addAll(pool.shuffled())
            return tick(now, speed, age, false, pool)
        }
        return bag.removeAt(index).also { playing = it; last = it }
    }

    fun stop() {
        since = null
        playing = null
    }
}
