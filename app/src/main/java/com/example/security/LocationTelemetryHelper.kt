package com.example.security

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat

data class DeviceTelemetryInfo(
    val hasFineLocationPermission: Boolean = false,
    val hasBackgroundLocationPermission: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val altitude: Double = 0.0,
    val speed: Float = 0f,
    val gpsProvider: String = "None",
    val wifiSsid: String = "Unknown / Disconnected",
    val networkType: String = "Disconnected",
    val isConnected: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

object LocationTelemetryHelper {

    fun hasLocationPermissions(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun getTelemetry(context: Context): DeviceTelemetryInfo {
        val appContext = context.applicationContext
        val hasFine = hasLocationPermissions(appContext)
        val hasBg = hasBackgroundLocationPermission(appContext)

        var lat = 0.0
        var lon = 0.0
        var alt = 0.0
        var spd = 0f
        var providerName = "Unavailable"

        if (hasFine) {
            try {
                val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                val providers = lm?.getProviders(true).orEmpty()
                var bestLocation: Location? = null
                for (p in providers) {
                    val loc = lm?.getLastKnownLocation(p) ?: continue
                    if (bestLocation == null || loc.time > bestLocation.time) {
                        bestLocation = loc
                        providerName = p
                    }
                }
                if (bestLocation != null) {
                    lat = bestLocation.latitude
                    lon = bestLocation.longitude
                    alt = bestLocation.altitude
                    spd = bestLocation.speed
                }
            } catch (_: Exception) {
                providerName = "Error reading GPS"
            }
        } else {
            providerName = "Permission Required"
        }

        // Wi-Fi SSID
        var wifiName = "Restricted by OS"
        try {
            val wm = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val wifiInfo = wm?.connectionInfo
            val ssid = wifiInfo?.ssid
            if (!ssid.isNullOrBlank() && ssid != "<unknown ssid>") {
                wifiName = ssid.removePrefix("\"").removeSuffix("\"")
            } else {
                wifiName = "Connected Wi-Fi"
            }
        } catch (_: Exception) {
            wifiName = "Wi-Fi unavailable"
        }

        // Network Type & Connectivity
        var netType = "Offline"
        var connected = false
        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(network)
            if (caps != null) {
                connected = true
                netType = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi (High Speed)"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular Data (LTE/5G)"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    else -> "Connected"
                }
            }
        } catch (_: Exception) {
            netType = "Unknown"
        }

        return DeviceTelemetryInfo(
            hasFineLocationPermission = hasFine,
            hasBackgroundLocationPermission = hasBg,
            latitude = lat,
            longitude = lon,
            altitude = alt,
            speed = spd,
            gpsProvider = providerName,
            wifiSsid = wifiName,
            networkType = netType,
            isConnected = connected,
            timestampMillis = System.currentTimeMillis()
        )
    }
}
