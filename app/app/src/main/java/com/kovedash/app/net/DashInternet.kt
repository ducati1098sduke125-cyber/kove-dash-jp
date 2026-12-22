package com.kovedash.app.net

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow

/** Watch only during a dash session. Never change the process default or saved networks. */
internal class DashInternet(private val cm: ConnectivityManager) {
    private var watch: ConnectivityManager.NetworkCallback? = null
    private var mobile: ConnectivityManager.NetworkCallback? = null
    private var reported: Network? = null

    @Synchronized fun start(isVehicle: (Network) -> Boolean) {
        if (watch != null) return
        val observer = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                synchronized(this@DashInternet) {
                    if (watch !== this || cm.activeNetwork != network) return
                    val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    val cellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                    val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    val fallback = needsMobileFallback(wifi && isVehicle(network), wifi,
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN), validated)
                    status.value = when {
                        fallback -> "車両Wi-Fiが優先中・ネット未確認。端末のWi-Fi設定から車両を切断し、モバイル通信復帰後にアプリから再接続してください。"
                        !validated -> "インターネット未確認"
                        cellular -> "インターネット接続済み（モバイル通信）"
                        wifi -> "インターネット接続済み（Wi-Fi）"
                        else -> "インターネット接続済み"
                    }
                    if (fallback && reported != network) {
                        reported = network
                        if (mobile == null) requestMobile()
                        runCatching { cm.reportNetworkConnectivity(network, false) }
                    } else if (!fallback && !cellular) {
                        releaseMobile()
                    }
                }
            }
            override fun onLost(network: Network) {
                synchronized(this@DashInternet) {
                    if (watch === this && cm.activeNetwork == null) status.value = "インターネット接続待ち"
                }
            }
        }
        watch = observer
        runCatching { cm.registerDefaultNetworkCallback(observer) }.onFailure {
            watch = null
            Log.w("KoveDash", "Internet monitoring unavailable", it)
        }
    }

    private fun requestMobile() {
        val callback = object : ConnectivityManager.NetworkCallback() {}
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
        runCatching { cm.requestNetwork(request, callback) }
            .onSuccess { mobile = callback }
            .onFailure { Log.w("KoveDash", "Mobile fallback unavailable", it) }
    }

    private fun releaseMobile() {
        mobile?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        mobile = null
        reported = null
    }

    @Synchronized fun stop() {
        watch?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        watch = null
        releaseMobile()
        status.value = ""
    }

    companion object { val status = MutableStateFlow("") }
}
