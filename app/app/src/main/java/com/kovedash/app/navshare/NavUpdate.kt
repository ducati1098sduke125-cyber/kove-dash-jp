package com.kovedash.app.navshare

/**
 * A single parsed turn-by-turn update ready to forward to the dash. Mirror of Gadgetbridge's
 * NavigationInfoSpec. Next-turn fields come from the notification title/text; the trip-level
 * fields (distance to destination + time remaining) come from the subText
 * ("13 min · 4.6 mi · 11:55 ETA").
 *
 * All distances are METERS and times are SECONDS (SI) — the dash labels them per the pushed
 * unit setting, which this build fixes to metric (km/m). -1 means "not parseable".
 *
 * @param distanceToTurnMeters meters to the next maneuver, or -1 if not yet parseable
 *        (Google Maps flickers empty / "0 m" for a moment at nav start).
 * @param distanceToDestinationMeters meters remaining to the destination (subText), or -1.
 * @param remainingTimeSec seconds remaining on the trip (subText), or -1.
 */
data class NavUpdate(
    val maneuver: Maneuver,
    val nextRoad: String,
    val distanceToTurnMeters: Int,
    val distanceToDestinationMeters: Int = -1,
    val remainingTimeSec: Int = -1,
    val rawTitle: String? = null,
    val rawText: String? = null,
    val rawSubText: String? = null,
) {
    /**
     * Coarse identity for de-duplication. Google Maps re-posts the ongoing notification
     * often; we only want to hit the wire when something meaningful changed. Distance is
     * bucketed so small ticks don't spam the dash: exact under 200 m (where precision
     * matters approaching the turn), 50 m buckets beyond.
     */
    fun dedupKey(): String {
        val d = distanceToTurnMeters
        val bucket = when {
            d < 0 -> -1
            d < 200 -> d
            else -> (d / 50) * 50
        }
        return "${maneuver.name}|$nextRoad|$bucket"
    }
}

internal fun NavUpdate.turnLabel(): String {
    val direction = when (maneuver) {
        Maneuver.TURN_LEFT -> "← 左折"
        Maneuver.TURN_RIGHT -> "→ 右折"
        Maneuver.SLIGHT_LEFT, Maneuver.FORK_LEFT, Maneuver.KEEP_LEFT -> "↖ 左方向"
        Maneuver.SLIGHT_RIGHT, Maneuver.FORK_RIGHT, Maneuver.KEEP_RIGHT -> "↗ 右方向"
        Maneuver.SHARP_LEFT -> "左へ急カーブ"
        Maneuver.SHARP_RIGHT -> "右へ急カーブ"
        Maneuver.CONTINUE -> "↑ 直進"
        Maneuver.UTURN -> "Uターン"
        Maneuver.MERGE -> "合流"
        Maneuver.OFF_RAMP -> "出口"
        Maneuver.ROUNDABOUT -> "環状交差点"
        Maneuver.ARRIVE -> "到着"
        Maneuver.UNKNOWN -> "案内"
    }
    val meters = distanceToTurnMeters
    val distance = when {
        meters < 0 -> ""
        meters < 1000 -> "$meters m"
        else -> java.lang.String.format(java.util.Locale.ROOT, "%.1f km", meters / 1000.0)
    }
    return listOf(direction, distance, nextRoad.trim()).filter { it.isNotEmpty() }.joinToString("  ")
}
