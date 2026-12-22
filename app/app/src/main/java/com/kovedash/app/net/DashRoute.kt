package com.kovedash.app.net

internal fun vehicleSsid(ssid: String?, prefix: String): String? =
    ssid?.takeIf { prefix.isNotBlank() && it.startsWith(prefix) }

internal fun needsMobileFallback(vehicle: Boolean, wifi: Boolean, notVpn: Boolean, validated: Boolean) =
    vehicle && wifi && notVpn && !validated

// A home router can use the same subnet. A visible SSID takes priority.
internal fun onVehicleWifi(ssid: String?, prefix: String, exact: String?, requested: Boolean,
                           dashSubnet: Boolean): Boolean {
    if (requested) return true
    if (ssid == null) return dashSubnet && vehicleSsid(exact, prefix) == null
    return vehicleSsid(exact, prefix)?.let { it == ssid } ?: (vehicleSsid(ssid, prefix) != null)
}
