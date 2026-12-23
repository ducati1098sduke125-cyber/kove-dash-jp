package com.kovedash.app.ui

internal enum class CompatResult { PLUS, MINUS, ASK, CANCEL, RESET, IGNORE }

internal class CompatSequence {
    private var asked: Long? = null
    fun clear() { asked = null }
    fun press(slot: Int, now: Long): CompatResult {
        val age = asked?.let { now - it }
        if (slot == 1) {
            if (age != null && age in 0..3000L) return CompatResult.IGNORE
            asked = now
            return CompatResult.ASK
        }
        clear()
        if (age != null && age in 0..3000L) {
            return if (slot == 0 && age >= 350) CompatResult.RESET else CompatResult.CANCEL
        }
        return when (slot) {
            0 -> CompatResult.PLUS
            2 -> CompatResult.MINUS
            else -> CompatResult.IGNORE
        }
    }
}

internal fun vehicleRemoteActive(enabled: Boolean, projecting: Boolean, rally: Boolean,
                                blocked: Boolean, foreground: Boolean, background: Boolean) =
    enabled && projecting && rally && !blocked && (foreground || background)
