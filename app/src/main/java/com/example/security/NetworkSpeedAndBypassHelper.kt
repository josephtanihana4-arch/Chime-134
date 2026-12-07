package com.example.security

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import com.example.blocker.DnsPacketCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet6Address
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

data class NetworkSpeedInfo(
    val activeTransport: String = "Checking...",
    val isWifiConnected: Boolean = false,
    val isCellularConnected: Boolean = false,
    val isValidatedInternet: Boolean = false,
    val isUnmetered: Boolean = false,
    val linkDownstreamMbps: Int = 0,
    val linkUpstreamMbps: Int = 0,
    val wifiLinkSpeedMbps: Int = 0,
    val wifiFrequencyBand: String = "N/A",
    val wifiRssiDbm: Int = 0,
    val activeIpv6Addresses: List<String> = emptyList(),
    val activeIpv6DnsServers: List<String> = emptyList(),
    val usesModernIpv6OrDoH: Boolean = true,
    val lastMeasuredDohLatencyMs: Long? = null,
    val lastMeasuredConnectMbps: Double? = null,
    val lastProbeSummary: String = "Tap 'Measure Real Speed' to run a live Encrypted DoH & IPv6 speed test.",
    val timestampMillis: Long = System.currentTimeMillis()
)

object NetworkSpeedAndBypassHelper {

    private fun pickPhysicalNetwork(cm: ConnectivityManager): Network? {
        @Suppress("DEPRECATION")
        val allNetworks = runCatching { cm.allNetworks.toList() }.getOrDefault(emptyList())
        val physicalNetworks = allNetworks.filter { network ->
            val caps = cm.getNetworkCapabilities(network)
            caps != null &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        return physicalNetworks.firstOrNull { net ->
            val caps = cm.getNetworkCapabilities(net)
            caps != null &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } ?: physicalNetworks.firstOrNull { net ->
            val caps = cm.getNetworkCapabilities(net)
            caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } ?: physicalNetworks.firstOrNull() ?: cm.activeNetwork
    }

    fun inspectNetworkSpeedState(
        context: Context,
        previous: NetworkSpeedInfo? = null
    ): NetworkSpeedInfo {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

        var isWifi = false
        var isCellular = false
        var isValidated = false
        var isUnmetered = false
        var downMbps = 0
        var upMbps = 0
        var transportLabel = "Offline"
        var ipv6Addresses: List<String> = emptyList()
        var ipv6DnsServers: List<String> = emptyList()

        if (cm != null) {
            val allNetworks = runCatching {
                @Suppress("DEPRECATION")
                cm.allNetworks.toList()
            }.getOrDefault(emptyList())

            for (net in allNetworks) {
                val c = cm.getNetworkCapabilities(net) ?: continue
                if (c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
                if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) isWifi = true
                if (c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) isCellular = true
            }

            val targetNet = pickPhysicalNetwork(cm)
            val caps = targetNet?.let { cm.getNetworkCapabilities(it) }
            if (caps != null) {
                isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                isUnmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                downMbps = (caps.linkDownstreamBandwidthKbps / 1000).coerceAtLeast(0)
                upMbps = (caps.linkUpstreamBandwidthKbps / 1000).coerceAtLeast(0)
                transportLabel = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && isCellular ->
                        "Wi-Fi + Cellular Standby"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ->
                        "Wi-Fi Broadband"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                        "Cellular Data (5G/LTE)"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                        "Ethernet"
                    else -> "Connected"
                }
            }

            val lp = targetNet?.let { cm.getLinkProperties(it) }
            if (lp != null) {
                ipv6Addresses = lp.linkAddresses
                    .map { it.address }
                    .filterIsInstance<Inet6Address>()
                    .filter { !it.isLinkLocalAddress && !it.isLoopbackAddress }
                    .mapNotNull { it.hostAddress?.substringBefore('%') }
                    .distinct()
                ipv6DnsServers = lp.dnsServers
                    .filterIsInstance<Inet6Address>()
                    .filter { !it.isLinkLocalAddress && !it.isLoopbackAddress }
                    .mapNotNull { it.hostAddress?.substringBefore('%') }
                    .distinct()
            }
        }

        var wifiLinkMbps = 0
        var wifiBand = "N/A"
        var wifiRssi = 0
        try {
            @Suppress("DEPRECATION")
            val info = wm?.connectionInfo
            if (info != null && info.networkId != -1) {
                wifiLinkMbps = info.linkSpeed.coerceAtLeast(0)
                wifiRssi = info.rssi
                val freq = info.frequency
                wifiBand = when {
                    freq >= 5925 -> "6 GHz (Wi-Fi 6E/7)"
                    freq >= 4900 -> "5 GHz (High Speed)"
                    freq >= 2400 -> "2.4 GHz"
                    else -> "N/A"
                }
            }
        } catch (_: Exception) {
        }

        val hasModernTransport = ipv6Addresses.isNotEmpty() || ipv6DnsServers.isNotEmpty() ||
            SecurityPrefs(appContext).getDnsTransportMode() == DnsTransportMode.IPV6_DOH_ONLY

        return NetworkSpeedInfo(
            activeTransport = transportLabel,
            isWifiConnected = isWifi,
            isCellularConnected = isCellular,
            isValidatedInternet = isValidated,
            isUnmetered = isUnmetered,
            linkDownstreamMbps = downMbps,
            linkUpstreamMbps = upMbps,
            wifiLinkSpeedMbps = wifiLinkMbps,
            wifiFrequencyBand = wifiBand,
            wifiRssiDbm = wifiRssi,
            activeIpv6Addresses = ipv6Addresses,
            activeIpv6DnsServers = ipv6DnsServers,
            usesModernIpv6OrDoH = hasModernTransport,
            lastMeasuredDohLatencyMs = previous?.lastMeasuredDohLatencyMs,
            lastMeasuredConnectMbps = previous?.lastMeasuredConnectMbps,
            lastProbeSummary = previous?.lastProbeSummary
                ?: "Tap 'Measure Real Speed' to run a live Encrypted DoH & IPv6 speed test.",
            timestampMillis = System.currentTimeMillis()
        )
    }

    suspend fun measureRealNetworkSpeed(
        context: Context,
        previous: NetworkSpeedInfo? = null
    ): NetworkSpeedInfo = withContext(Dispatchers.IO) {
        val snapshot = inspectNetworkSpeedState(context, previous)
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val targetNet = cm?.let { pickPhysicalNetwork(it) }

        if (targetNet == null && !snapshot.isWifiConnected && !snapshot.isCellularConnected) {
            return@withContext snapshot.copy(
                lastMeasuredDohLatencyMs = null,
                lastMeasuredConnectMbps = null,
                lastProbeSummary = "Offline: Connect Wi-Fi or Cellular Data using Fast Connect buttons below.",
                timestampMillis = System.currentTimeMillis()
            )
        }

        // 1. Live Encrypted RFC 8484 DoH DNS RTT Measurement (real HTTPS POST DNS packet)
        val dnsWireQuery = DnsPacketCodec.buildRawDnsQueryPayload(
            domain = "example.com",
            transactionId = 0x5A1E,
            qType = DnsPacketCodec.QTYPE_AAAA
        )
        var dohRttMs: Long? = null
        var dohHostUsed = ""
        for (endpoint in listOf("https://cloudflare-dns.com/dns-query", "https://dns.google/dns-query")) {
            var conn: HttpsURLConnection? = null
            val startNs = System.nanoTime()
            try {
                val url = URL(endpoint)
                conn = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && targetNet != null) {
                    targetNet.openConnection(url)
                } else {
                    url.openConnection()
                }) as? HttpsURLConnection ?: continue
                conn.requestMethod = "POST"
                conn.connectTimeout = 4_000
                conn.readTimeout = 4_000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/dns-message")
                conn.setRequestProperty("Accept", "application/dns-message")
                conn.setFixedLengthStreamingMode(dnsWireQuery.size)
                conn.outputStream.use { out ->
                    out.write(dnsWireQuery)
                    out.flush()
                }
                if (conn.responseCode == HttpsURLConnection.HTTP_OK) {
                    val reply = conn.inputStream.use { it.readBytes() }
                    if (reply.size >= 12) {
                        dohRttMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                        dohHostUsed = url.host
                        break
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { conn?.disconnect() }
            }
        }

        // 2. Live HTTPS payload connect & throughput measurement (zero simulation)
        var measuredMbps: Double? = null
        var connectNote = ""
        var probeConn: HttpsURLConnection? = null
        try {
            val probeUrl = URL("https://cloudflare.com/cdn-cgi/trace")
            val tStart = System.nanoTime()
            probeConn = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && targetNet != null) {
                targetNet.openConnection(probeUrl)
            } else {
                probeUrl.openConnection()
            }) as? HttpsURLConnection
            if (probeConn != null) {
                probeConn.requestMethod = "GET"
                probeConn.connectTimeout = 4_000
                probeConn.readTimeout = 4_000
                val code = probeConn.responseCode
                val body = probeConn.inputStream.use { it.readBytes() }
                val elapsedNs = (System.nanoTime() - tStart).coerceAtLeast(1_000_000L)
                val bits = body.size.toDouble() * 8.0
                val seconds = elapsedNs.toDouble() / 1_000_000_000.0
                measuredMbps = (bits / seconds) / 1_000_000.0
                val traceText = String(body, Charsets.UTF_8)
                val clientIpLine = traceText.lineSequence().firstOrNull { it.startsWith("ip=") }
                val ipLabel = clientIpLine?.removePrefix("ip=")?.trim().orEmpty()
                connectNote = "HTTP $code • ${body.size}B" +
                    if (ipLabel.isNotBlank()) " ($ipLabel)" else ""
            }
        } catch (e: Exception) {
            connectNote = "Probe unreachable (${e.javaClass.simpleName})"
        } finally {
            runCatching { probeConn?.disconnect() }
        }

        val summary = buildString {
            if (dohRttMs != null) {
                append("DoH RTT: ${dohRttMs}ms ($dohHostUsed)")
            } else {
                append("DoH unreachable on current link")
            }
            if (snapshot.linkDownstreamMbps > 0) {
                append(" • Link Capacity: ${snapshot.linkDownstreamMbps} Mbps")
            } else if (measuredMbps != null) {
                append(String.format(Locale.US, " • Socket: %.2f Mbps", measuredMbps))
            }
            if (connectNote.isNotBlank()) {
                append(" • $connectNote")
            }
        }

        snapshot.copy(
            lastMeasuredDohLatencyMs = dohRttMs,
            lastMeasuredConnectMbps = measuredMbps ?: snapshot.linkDownstreamMbps.takeIf { it > 0 }?.toDouble(),
            lastProbeSummary = summary,
            timestampMillis = System.currentTimeMillis()
        )
    }
}
