package com.kovedash.app.net

internal fun vehicleSsid(ssid: String?, prefix: String): String? =
    ssid?.takeIf { prefix.isNotBlank() && it.startsWith(prefix) }

internal fun needsMobileFallback(vehicle: Boolean, wifi: Boolean, notVpn: Boolean, validated: Boolean) =
    vehicle && wifi && notVpn && !validated
