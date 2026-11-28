package com.example.security

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat

data class RealTimeLocationTelemetry(
    val hasFineLocationPermission: Boolean = false,
    val hasCoarseLocationPermission: Boolean = false,
    val hasBackgroundLocationPermission: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val altitude: Double = 0.0,
    val accuracyMeters: Float = 0f,
    val provider: String = "Unknown",
    val locationTimestampMillis: Long = 0L,
    val activeConnectionType: String = "Disconnected",
    val wifiSsid: String = "Unknown",
    val isWifiConnected: Boolean = false,
    val isCellularDataConnected: Boolean = false,
    val isMetered: Boolean = false,
    val telemetryCapturedAtMillis: Long = System.currentTimeMillis()
)

object LocationSecurityMonitor {

    fun captureTelemetry(context: Context): RealTimeLocationTelemetry {
        val appContext = context.applicationContext
        val fineGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val backgroundGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            fineGranted || coarseGranted
        }

        var lat = 0.0
        var lon = 0.0
        var alt = 0.0
        var acc = 0f
        var prov = "None"
        var locTime = 0L

        if (fineGranted || coarseGranted) {
            try {
                val locManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                if (locManager != null) {
                    val providers = locManager.getProviders(true)
                    var bestLocation: Location? = null
                    for (p in providers) {
                        val l = locManager.getLastKnownLocation(p) ?: continue
                        if (bestLocation == null || l.accuracy < bestLocation.accuracy) {
                            bestLocation = l
                            prov = p
                        }
                    }
                    if (bestLocation != null) {
                        lat = bestLocation.latitude
                        lon = bestLocation.longitude
                        alt = bestLocation.altitude
                        acc = bestLocation.accuracy
                        locTime = bestLocation.time
                    }
                }
            } catch (_: Exception) {
            }
        }

        var connType = "Offline"
        var wifiName = "Not Connected"
        var wifiConnected = false
        var cellularConnected = false
        var metered = false

        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null) {
                val activeNetwork = cm.activeNetwork
                val caps = cm.getNetworkCapabilities(activeNetwork)
                if (caps != null) {
                    metered = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        !caps.hasCapability(11)
                    } else {
                        false
                    }
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        connType = "Wi-Fi Broadband"
                        wifiConnected = true
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        connType = "Cellular Data"
                        cellularConnected = true
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                        connType = "Ethernet"
                    }
                }

                if (wifiConnected) {
                    val wm = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    if (wm != null) {
                        try {
                            val info = wm.connectionInfo
                            val ssid = info?.ssid?.removePrefix("\"")?.removeSuffix("\"")
                            if (!ssid.isNullOrBlank() && ssid != "<unknown ssid>") {
                                wifiName = ssid
                            } else {
                                wifiName = "Connected Wi-Fi"
                            }
                        } catch (_: Exception) {
                            wifiName = "Secured Wi-Fi"
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        return RealTimeLocationTelemetry(
            hasFineLocationPermission = fineGranted,
            hasCoarseLocationPermission = coarseGranted,
            hasBackgroundLocationPermission = backgroundGranted,
            latitude = lat,
            longitude = lon,
            altitude = alt,
            accuracyMeters = acc,
            provider = prov,
            locationTimestampMillis = locTime,
            activeConnectionType = connType,
            wifiSsid = wifiName,
            isWifiConnected = wifiConnected,
            isCellularDataConnected = cellularConnected,
            isMetered = metered,
            telemetryCapturedAtMillis = System.currentTimeMillis()
        )
    }
}
