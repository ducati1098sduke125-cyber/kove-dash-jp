package com.kovedash.app.ui

internal const val MAX_IDLE_KMH = 20
internal const val DEFAULT_IDLE_KMH = 10

internal fun withinIdleLimit(speed: Double?, limit: Int) =
    speed != null && speed in 0.0..(limit.coerceIn(0, MAX_IDLE_KMH) / 3.6)

internal class IdleCycle {
    private var last: String? = null
    private var pool = emptySet<String>()
    private val bag = mutableListOf<String>()
    private var previousTick: Long? = null
    private var since: Long? = null
    private var playing: String? = null

    fun tick(now: Long, speed: Double?, age: Long, blocked: Boolean, enabled: Set<String>, limit: Int = 0): String? {
        // A suspended projection cannot establish continuous low speed.
        if (previousTick?.let { now - it > 3000 } == true) stop()
        previousTick = now
        if (pool != enabled) {
            bag.retainAll(enabled)
            bag.addAll(enabled - pool)
            bag.shuffle()
            pool = enabled
            stop()
        }
        if (blocked || !withinIdleLimit(speed, limit) || age !in 0L..3000L || pool.isEmpty()) {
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
            return tick(now, speed, age, false, pool, limit)
        }
        return bag.removeAt(index).also { playing = it; last = it }
    }

    fun stop() {
        since = null
        playing = null
    }
}
