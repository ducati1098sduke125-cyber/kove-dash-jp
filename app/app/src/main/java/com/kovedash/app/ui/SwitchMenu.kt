package com.kovedash.app.ui

internal enum class SwitchKey(val label: String) { UP("▲"), DOWN("▼"), SET("SET"), BACK("BACK") }
internal enum class MenuAction(val label: String) {
    MAP("地図"), RALLY("ラリーメーター"), STYLE("地図表示を切替"), IN("地図を拡大"), OUT("地図を縮小"), HYBRID("ハイブリッド")
}

internal data class SwitchMenu(val selected: Int? = null) {
    fun press(key: SwitchKey, rally: Boolean, hybrid: Boolean = false): Pair<SwitchMenu, MenuAction?> {
        val index = selected ?: when {
            hybrid -> MenuAction.HYBRID.ordinal
            rally -> MenuAction.RALLY.ordinal
            else -> MenuAction.MAP.ordinal
        }
        val count = MenuAction.entries.size
        return when (key) {
            SwitchKey.BACK -> SwitchMenu() to null
            SwitchKey.SET -> if (selected == null) SwitchMenu(index) to null
                else SwitchMenu() to MenuAction.entries[index]
            SwitchKey.UP -> SwitchMenu((index + count - 1) % count) to null
            SwitchKey.DOWN -> SwitchMenu((index + 1) % count) to null
        }
    }
}

internal fun bindSwitch(old: Map<SwitchKey, String>, key: SwitchKey, signal: String) =
    old.filterValues { it != signal } + (key to signal)
