package com.kovedash.app.ui

internal const val HOLD_MS = 600L

internal data class RemotePress(
    val slot: Int, val down: Long, val testing: Boolean, val short: Int, val long: Int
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
