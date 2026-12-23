package com.kovedash.app.ui

internal data class MapTrack(val title: String, val artist: String, val playing: Boolean)

internal fun chooseTrack(items: List<MapTrack>): MapTrack? =
    items.firstOrNull { it.playing && it.title.isNotBlank() }
        ?: items.firstOrNull { it.title.isNotBlank() }

internal fun showMapTrack(enabled: Boolean, granted: Boolean, map: Boolean, mirroring: Boolean,
                          alert: Boolean, menu: Boolean) =
    enabled && granted && map && !mirroring && !alert && !menu
