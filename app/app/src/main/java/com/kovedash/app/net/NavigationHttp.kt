package com.kovedash.app.net

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** Called on Dispatchers.IO. Keep the dash socket and the process default network untouched. */
internal object NavigationHttp {
    @Volatile var connectivity: ConnectivityManager? = null

    fun <T> use(url: URL, block: (HttpURLConnection) -> T): T {
        val cm = connectivity
        val active = cm?.getNetworkCapabilities(cm.activeNetwork)
        var callback: ConnectivityManager.NetworkCallback? = null
        try {
            // Only request mobile data when Android chose a Wi-Fi link without Internet.
            // Never route around an active VPN.
            val mobile = if (cm != null && active != null &&
                active.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                active.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) &&
                !active.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            ) {
                val ready = CompletableFuture<Network?>()
                val cb = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) { ready.complete(network) }
                    override fun onUnavailable() { ready.complete(null) }
                }
                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                runCatching {
                    cm.requestNetwork(request, cb, 4000)
                    callback = cb
                    ready.get(5, TimeUnit.SECONDS)
                }.getOrNull()
            } else null
            val connection = (mobile?.openConnection(url) ?: url.openConnection()) as HttpURLConnection
            return try {
                block(connection)
            } finally {
                connection.disconnect()
            }
        } finally {
            callback?.let { runCatching { cm?.unregisterNetworkCallback(it) } }
        }
    }
}
