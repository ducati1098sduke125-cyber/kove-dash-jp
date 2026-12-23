package com.kovedash.app

private const val NAV = "mapbox://styles/mapbox/navigation-day-v1"
const val GSI_CATALOG = "https://maps.gsi.go.jp/development/ichiran.html"

enum class GsiTiles(val path: String, suffix: String, val minLevel: Long, val title: String) {
    STANDARD("std", "png", 9, "標準地図"),
    PALE("pale", "png", 9, "淡色地図"),
    PHOTO("seamlessphoto", "jpg", 14, "航空写真");

    val url = "https://cyberjapandata.gsi.go.jp/xyz/$path/{z}/{x}/{y}.$suffix"
    // Mapbox camera zoom uses 512px tiles, GSI uses 256px XYZ tiles.
    val minCameraZoom = minLevel - 1.0
}

enum class DashView(val styleUri: String, val pitch: Double, val label: String, val tiles: GsiTiles? = null) {
    NAV_3D(NAV, 55.0, "NAV 3D"),
    TRAIL_3D("mapbox://styles/mapbox/outdoors-v12", 55.0, "TRAIL 3D"),
    NAV_2D(NAV, 0.0, "NAV 2D"),
    STANDARD(NAV, 0.0, "標準", GsiTiles.STANDARD),
    PALE(NAV, 0.0, "淡色", GsiTiles.PALE),
    PHOTO(NAV, 0.0, "写真", GsiTiles.PHOTO);

    fun next() = entries[(ordinal + 1) % entries.size]
    companion object {
        fun saved(name: String?) = entries.firstOrNull { it.name == name } ?: TRAIL_3D
    }
}
