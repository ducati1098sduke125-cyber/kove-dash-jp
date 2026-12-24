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

internal fun noRemoteAction() = remoteSwitches.size + MenuAction.entries.size

// Stored action indices stay stable. Only unset short presses follow the display.
internal fun defaultRemoteAction(slot: Int, map: Boolean = true, menuOpen: Boolean = false): Int {
    if (slot !in 0..2) return noRemoteAction()
    if (!map || menuOpen) return slot
    return when (slot) {
        0 -> remoteSwitches.size + MenuAction.IN.ordinal
        2 -> remoteSwitches.size + MenuAction.OUT.ordinal
        else -> slot
    }
}

internal fun isIntercom(name: String?) = listOf("SENA", "B+COM", "BCOM", "CARDO", "MIDLAND",
    "RESO PILOT", "DAYTONA DT").any { name?.contains(it, ignoreCase = true) == true }

// Anonymous Android media events cannot be attributed to a remote. Require explicit opt-in
// for movement only and never allow an anonymous confirm/reset.
internal fun allowMediaInput(identified: Boolean, slot: Int, anonymousOptIn: Boolean) =
    slot in 0..2 && (identified || (anonymousOptIn && slot != 1))

// Android often removes the device identity from AVRCP. Such commands may zoom,
// but an anonymous play/pause must never open or confirm a screen change.
internal fun mapMediaAction(slot: Int, identified: Boolean, open: Boolean): Int? = when {
    slot == 1 && !identified -> null
    slot !in 0..2 -> null
    else -> defaultRemoteAction(slot, map = true, menuOpen = open && identified)
}

internal fun zoomStep(zoom: Double, action: MenuAction): Double =
    (zoom + when (action) {
        MenuAction.IN -> 1.0
        MenuAction.OUT -> -1.0
        else -> 0.0
    }).coerceIn(1.0, 20.0)

internal fun testMenu(menu: SwitchMenu, action: Int): Pair<SwitchMenu, MenuAction?> {
    if (action !in 0 until noRemoteAction()) return menu to null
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
