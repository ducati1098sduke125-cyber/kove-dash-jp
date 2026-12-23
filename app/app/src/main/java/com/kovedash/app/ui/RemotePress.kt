package com.kovedash.app.ui

internal const val HOLD_MS = 600L

internal data class RemotePress(
    val slot: Int, val down: Long, val testing: Boolean, val short: Int, val long: Int,
    val rally: Boolean = false, val menuOpen: Boolean = false
) {
    fun finish(up: Long, cancelled: Boolean, stillTesting: Boolean): Int? {
        if (cancelled || up < down || testing != stillTesting) return null
        return if (long >= 0 && up - down >= HOLD_MS) long else short
    }
}

internal val remoteSwitches = listOf(SwitchKey.UP, SwitchKey.SET, SwitchKey.DOWN, SwitchKey.BACK)

internal fun testMenu(menu: SwitchMenu, action: Int): Pair<SwitchMenu, MenuAction?> {
    val direct = MenuAction.entries.getOrNull(action - 4)
    if (direct != null) return SwitchMenu() to direct
    return menu.press(remoteSwitches[action], false)
}

internal enum class RallyCommand { PLUS, MINUS, UP, DOWN, SET, BACK, RESET }

internal fun RemotePress.rallyCommand(up: Long, cancelled: Boolean, stillTesting: Boolean,
                                     stillRally: Boolean, menuNow: Boolean): RallyCommand? {
    if (!rally || !stillRally || menuOpen != menuNow || finish(up, cancelled, stillTesting) == null) return null
    return when (slot) {
        0 -> if (menuOpen) RallyCommand.UP else RallyCommand.PLUS
        2 -> if (menuOpen) RallyCommand.DOWN else RallyCommand.MINUS
        1 -> when {
            up - down < HOLD_MS -> RallyCommand.SET
            menuOpen -> RallyCommand.BACK
            up - down >= 2000 -> RallyCommand.RESET
            else -> null // guard interval: a partial hold must not open a menu or erase distance
        }
        else -> null
    }
}

// An unavailable vehicle must not disable a locally displayed trip meter.
internal fun rallySourceAllowed(phone: Boolean, confirming: Boolean, projecting: Boolean,
                                rallySelected: Boolean, linkError: Boolean): Boolean =
    if (phone) !confirming && !projecting else projecting && rallySelected && !linkError
