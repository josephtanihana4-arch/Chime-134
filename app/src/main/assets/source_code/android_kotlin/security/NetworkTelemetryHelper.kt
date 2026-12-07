package com.example.security

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build

data class DeviceTelemetryInfo(
    val wifiState: String = "Disconnected",
    val networkType: String = "Offline",
    val isConnected: Boolean = false,
    val isMetered: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

object NetworkTelemetryHelper {

    fun getTelemetry(context: Context): DeviceTelemetryInfo {
        val appContext = context.applicationContext
        var wifiStatus = "Not on Wi-Fi"
        var netType = "Offline"
        var connected = false
        var metered = false

        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(network)
            if (caps != null) {
                connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                metered = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                } else {
                    false
                }
                when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                        netType = "Wi-Fi (High Speed)"
                        wifiStatus = "Connected (Wi-Fi Active)"
                    }
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                        netType = "Cellular Data (LTE/5G)"
                        wifiStatus = "Cellular Standby"
                    }
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> {
                        netType = "Ethernet"
                        wifiStatus = "Wired Ethernet"
                    }
                    else -> {
                        netType = "Connected"
                    }
                }
            }
        } catch (_: Exception) {
            netType = "Unavailable"
        }

        return DeviceTelemetryInfo(
            wifiState = wifiStatus,
            networkType = netType,
            isConnected = connected,
            isMetered = metered,
            timestampMillis = System.currentTimeMillis()
        )
    }
}
