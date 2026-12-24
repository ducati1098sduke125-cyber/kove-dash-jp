package com.kovedash.app.service

/** Experimental profile, selected by the rider, not inferred from vehicle model name. */
enum class BikeProfile(val label: String, val width: Int, val height: Int, val mtu: Int) {
    RALLY_450("450 RALLY", 1280, 640, 247),
    RALLY_800("800X RALLY（試作）", 1024, 600, 512);

    val experimental get() = this == RALLY_800
    val densityDpi get() = width / 4
    fun credentialKey(key: String) = if (experimental) "800x_" + key else key
    val projectionHint get() = if (experimental)
        "車両のSET/ENTを長押しし、スマートフォン投影ナビを選択してください"
        else "メーターの「UP」ボタンを約2秒間押し続けてください"

    fun permitsAutoConnect() = !experimental
    fun scanName(prefix: String, exact: String?) =
        if (experimental) exact.orEmpty() else prefix

    fun echoControlHeartbeat(type: Int, sub: Int, length: Int) =
        experimental && type == 2 && sub == 1 && length == 0

    companion object {
        fun saved(name: String?) = entries.firstOrNull { it.name == name } ?: RALLY_450
    }
}
