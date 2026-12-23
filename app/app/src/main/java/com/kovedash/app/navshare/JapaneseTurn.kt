package com.kovedash.app.navshare

private val heading = Regex("[東西南北]{1,2}(?:方向)?に進")
internal fun japaneseTurn(value: String?): Maneuver? {
    val s = value.orEmpty()
    return when {
        "目的地に到着" in s -> Maneuver.ARRIVE
        "Uターン" in s || "Ｕターン" in s -> Maneuver.UTURN
        "斜め左" in s || "左方向" in s -> Maneuver.SLIGHT_LEFT
        "斜め右" in s || "右方向" in s -> Maneuver.SLIGHT_RIGHT
        "左折" in s || "左に曲が" in s -> Maneuver.TURN_LEFT
        "右折" in s || "右に曲が" in s -> Maneuver.TURN_RIGHT
        "直進" in s || heading.containsMatchIn(s) -> Maneuver.CONTINUE
        else -> null
    }
}
