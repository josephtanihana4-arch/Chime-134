package com.example.blocker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.catalog.DomainListRegistry
import com.example.data.repository.VaultRepository
import com.example.security.VaultSecurityConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Zero-Slowdown DNS-Only Local VPN Service (`android.net.VpnService`).
 *
 * Architecture:
 * - Assigns TUN address `10.111.222.1/32` and DNS server `10.111.222.2`.
 * - Adds ONLY the `/32` host route (`10.111.222.2/32`) — NEVER `0.0.0.0/0` — so 100% of
 *   cellular mobile data and Wi-Fi TCP/UDP/QUIC/video traffic bypasses the TUN directly over
 *   the Linux kernel network stack with zero throughput slowdown.
 * - Parses real RFC 1035 DNS packets on UDP/53:
 *   - Banking domains matching VaultLock's 24/7 hosts blocklist, FDIC/Wikidata forbidden sites,
 *     learned portals, and habit filters receive an instant local `127.0.0.1` (`A`) / `::1` (`AAAA`)
 *     / NODATA (`HTTPS`/`SVCB`) DNS response in microseconds.
 *   - Safe general internet domains are resolved via TTL cache or forwarded asynchronously over
 *     a `protect()`ed dual-stack (IPv4 + IPv6) UDP socket to the active Wi-Fi/5G upstream DNS servers.
 */
class BankingDnsVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: VaultRepository

    private var vpnInterface: ParcelFileDescriptor? = null
    private var tunThread: Thread? = null
    private var forwardPool: ExecutorService? = null
    private var rulesCollectorJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private data class CachedDnsEntry(
        val responsePayload: ByteArray,
        val expiresAtMillis: Long
    )

    private val tunWriteLock = Any()
    private val handledCounter = AtomicLong(0L)
    private val blockedCounter = AtomicLong(0L)
    private val dnsCacheHits = AtomicLong(0L)
    private val dnsForwardedCounter = AtomicLong(0L)
    private val totalDnsMicros = AtomicLong(0L)
    private val lastDnsMicros = AtomicLong(0L)
    private val dnsCache = ConcurrentHashMap<String, CachedDnsEntry>(512)
    private val domainBlockVerdictCache = ConcurrentHashMap<String, Boolean>(1024)
    private val recentEventByDomain = ConcurrentHashMap<String, Long>()

    @Volatile
    private var cachedConfig: VaultSecurityConfig = VaultSecurityConfig()

    @Volatile
    private var cachedForbiddenRules: Set<String> = emptySet()

    @Volatile
    private var cachedCombinedCustomRules: Set<String> = emptySet()

    @Volatile
    private var cachedHostsEntries: Set<String> = emptySet()

    @Volatile
    private var activeUpstreamDnsAddresses: List<InetAddress> = DEFAULT_UPSTREAM_ADDRESSES

    @Volatile
    private var activeUpstreamDnsIps: List<String> = DEFAULT_UPSTREAM_DNS

    @Volatile
    private var activeUnderlyingTransportLabel: String = "System Default"

    @Volatile
    private var lastUnderlyingNetworkHandle: Long = -1L

    @Volatile
    private var lastTelemetryPublishMs: Long = 0L

    @Volatile
    private var lastNotificationUpdateMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        DomainListRegistry.ensureLoaded(this)
        repository = VaultRepository.getInstance(this)
        ensureNotificationChannel()
        registerNetworkDnsObserver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val cfg = repository.securityPrefs.getConfig()
        val hasAnyLock = cfg.hasActiveThreeMonthLock || cfg.hasActiveCalAbleThreeMonthLock
        if (action == ACTION_STOP && !hasAnyLock) {
            stopVpnAndSelf()
            return START_NOT_STICKY
        }

        if (!cfg.isVpnDnsBlockerEnabled && !hasAnyLock) {
            stopVpnAndSelf()
            return START_NOT_STICKY
        }

        if (prepare(this) != null) {
            // Android VPN consent hasn't been granted by the user yet.
            stopSelf()
            return START_NOT_STICKY
        }

        handledCounter.set(cfg.vpnDnsQueriesHandled)
        blockedCounter.set(cfg.vpnDnsQueriesBlocked)
        cachedConfig = cfg

        startAsForeground(buildNotification(blockedCount = blockedCounter.get()))
        startRulesObserver()
        refreshUpstreamDnsServers()
        startVpnTunnelIfNeeded()

        return START_STICKY
    }

    override fun onRevoke() {
        // User disconnected VPN from Android Settings; update running state cleanly
        stopVpnAndSelf()
        super.onRevoke()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val cfg = repository.securityPrefs.getConfig()
        if ((cfg.isProtectionActive || cfg.hasActiveThreeMonthLock || cfg.hasActiveCalAbleThreeMonthLock) &&
            cfg.isVpnDnsBlockerEnabled &&
            prepare(this) == null
        ) {
            WatchdogScheduler.scheduleImmediateRestartAlarm(applicationContext)
            WatchdogScheduler.ensure24x7WatchdogScheduled(applicationContext)
        }
    }

    private fun startAsForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startRulesObserver() {
        if (rulesCollectorJob?.isActive == true) return
        rulesCollectorJob = serviceScope.launch {
            repository.ensureSeeded()
            cachedForbiddenRules = repository.getAllForbiddenSiteRules()
            rebuildHostsSnapshot(repository.securityPrefs.getConfig(), cachedForbiddenRules)

            launch {
                repository.forbiddenSiteRules.collect { rules ->
                    cachedForbiddenRules = rules.toSet()
                    rebuildHostsSnapshot(cachedConfig, cachedForbiddenRules)
                }
            }
            launch {
                repository.securityConfig.collect { cfg ->
                    cachedConfig = cfg
                    rebuildHostsSnapshot(cfg, cachedForbiddenRules)
                }
            }
        }
    }

    private fun rebuildHostsSnapshot(cfg: VaultSecurityConfig, forbiddenRules: Set<String>) {
        val combined = HashSet<String>(
            forbiddenRules.size + cfg.customBlockedUrls.size + cfg.learnedBankPortals.size
        ).apply {
            addAll(forbiddenRules)
            addAll(cfg.customBlockedUrls)
            addAll(cfg.learnedBankPortals)
        }
        val includeCalAble = cfg.isCalAbleGovSavingsBlockerEnabled || cfg.hasActiveCalAbleThreeMonthLock
        val hosts = BankingHostsBlockerEngine.buildAllBankingHostEntries(
            extraRules = combined,
            includeAiDomains = cfg.isAiStudioWebBlockerEnabled,
            includeCalAbleGovSavings = includeCalAble
        ).toHashSet()
        cachedCombinedCustomRules = combined
        cachedHostsEntries = hosts
        domainBlockVerdictCache.clear()
    }

    private fun registerNetworkDnsObserver() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                refreshUpstreamDnsServers(cm, clearCacheIfSwitched = true)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (!networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    val handle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) network.networkHandle else network.hashCode().toLong()
                    // Only rebind if underlying physical network actually switched; ignore routine RSSI/bandwidth ticks
                    if (handle != lastUnderlyingNetworkHandle) {
                        refreshUpstreamDnsServers(cm, clearCacheIfSwitched = true)
                    }
                }
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                val caps = runCatching { cm.getNetworkCapabilities(network) }.getOrNull()
                if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    updateUpstreamDnsFromLinkProperties(linkProperties)
                    syncUnderlyingPhysicalNetwork(cm, forceUpdate = false)
                }
            }

            override fun onLost(network: Network) {
                refreshUpstreamDnsServers(cm, clearCacheIfSwitched = true)
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        } catch (_: Exception) {
        }
    }

    private fun findBestPhysicalNetwork(cm: ConnectivityManager): Network? {
        @Suppress("DEPRECATION")
        val all = runCatching { cm.allNetworks }.getOrNull().orEmpty()
        var bestWifi: Network? = null
        var bestCellular: Network? = null
        var bestOther: Network? = null
        for (net in all) {
            val caps = runCatching { cm.getNetworkCapabilities(net) }.getOrNull() ?: continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> bestWifi = net
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> if (bestOther == null) bestOther = net
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> if (bestCellular == null) bestCellular = net
                else -> if (bestOther == null) bestOther = net
            }
        }
        return bestWifi ?: bestCellular ?: bestOther
    }

    private fun syncUnderlyingPhysicalNetwork(cm: ConnectivityManager, forceUpdate: Boolean = false) {
        val physicalNet = findBestPhysicalNetwork(cm)
        val physicalHandle = physicalNet?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) it.networkHandle else it.hashCode().toLong()
        } ?: -1L
        val caps = physicalNet?.let { runCatching { cm.getNetworkCapabilities(it) }.getOrNull() }
        val newLabel = when {
            caps == null -> "System Default"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Direct Bypass"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G / LTE Cellular Direct Bypass"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet Direct Bypass"
            else -> "Native Direct Bypass"
        }

        val changed = forceUpdate ||
            physicalHandle != lastUnderlyingNetworkHandle ||
            newLabel != activeUnderlyingTransportLabel

        if (!changed) return

        lastUnderlyingNetworkHandle = physicalHandle
        activeUnderlyingTransportLabel = newLabel
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            try {
                setUnderlyingNetworks(physicalNet?.let { arrayOf(it) })
            } catch (_: Exception) {
            }
        }
        publishDnsTelemetrySnapshot(force = true)
    }

    private fun refreshUpstreamDnsServers(
        cm: ConnectivityManager? = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager,
        clearCacheIfSwitched: Boolean = false
    ) {
        if (cm == null) return
        val physicalNet = findBestPhysicalNetwork(cm)
        val newHandle = physicalNet?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) it.networkHandle else it.hashCode().toLong()
        } ?: -1L
        if (clearCacheIfSwitched && newHandle != lastUnderlyingNetworkHandle) {
            dnsCache.clear()
        }
        val targetNet = physicalNet ?: cm.activeNetwork
        val lp = targetNet?.let { runCatching { cm.getLinkProperties(it) }.getOrNull() }
        if (lp != null) {
            updateUpstreamDnsFromLinkProperties(lp)
        } else {
            activeUpstreamDnsAddresses = DEFAULT_UPSTREAM_ADDRESSES
            activeUpstreamDnsIps = DEFAULT_UPSTREAM_DNS
        }
        syncUnderlyingPhysicalNetwork(cm, forceUpdate = false)
    }

    private fun updateUpstreamDnsFromLinkProperties(lp: LinkProperties) {
        val resolved = extractUpstreamDnsAddresses(lp)
        if (resolved.isNotEmpty()) {
            val ips = resolved.mapNotNull { it.hostAddress }.distinct()
            if (ips != activeUpstreamDnsIps) {
                activeUpstreamDnsAddresses = resolved
                activeUpstreamDnsIps = ips
            }
        }
    }

    private fun extractUpstreamDnsAddresses(lp: LinkProperties): List<InetAddress> {
        val v4Servers = ArrayList<InetAddress>(4)
        val v6Servers = ArrayList<InetAddress>(4)
        for (addr in lp.dnsServers) {
            val ip = addr.hostAddress ?: continue
            if (ip.isBlank() || ip == VPN_DNS_SERVER_IP || ip == VPN_CLIENT_IP) continue
            when (addr) {
                is Inet4Address -> v4Servers.add(addr)
                is Inet6Address -> if (!addr.isLinkLocalAddress && !addr.isLoopbackAddress) {
                    v6Servers.add(addr)
                }
            }
        }
        val combined = ArrayList<InetAddress>(8)
        combined.addAll(v4Servers)
        combined.addAll(v6Servers)
        for (fallback in DEFAULT_UPSTREAM_ADDRESSES) {
            if (combined.none { it.hostAddress == fallback.hostAddress }) {
                combined.add(fallback)
            }
        }
        return combined
    }

    private fun startVpnTunnelIfNeeded() {
        if (vpnInterface != null && isRunning) return

        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val physicalNet = cm?.let { findBestPhysicalNetwork(it) }
        val physicalCaps = physicalNet?.let { runCatching { cm.getNetworkCapabilities(it) }.getOrNull() }

        val builder = Builder()
            .setSession("VaultLock 24/7 DNS Shield")
            .setMtu(VPN_MTU)
            .addAddress(VPN_CLIENT_IP, 32)
            .addDnsServer(VPN_DNS_SERVER_IP)
            // CRITICAL: Route ONLY 10.111.222.2/32 DNS packets through TUN.
            // Do NOT add 0.0.0.0/0 so cellular 5G/LTE mobile data & Wi-Fi traffic stays 100% native speed.
            .addRoute(VPN_DNS_SERVER_IP, 32)
            .allowBypass()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val isPhysicalUnmetered = physicalCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ?: true
            builder.setMetered(!isPhysicalUnmetered)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 && physicalNet != null) {
            builder.setUnderlyingNetworks(arrayOf(physicalNet))
        }
        // Disallow VaultLock itself (prevents DNS loop) AND all RCS, SMS, MMS, and Carrier IMS packages
        // so they bypass the VPN tunnel completely and connect directly over carrier 5G mobile data & Wi-Fi.
        val disallowedPackages = getDisallowedPackages(this)
        for (pkg in disallowedPackages) {
            try {
                builder.addDisallowedApplication(pkg)
            } catch (_: Exception) {
                // Throws PackageManager.NameNotFoundException if package is not installed on this specific device
            }
        }

        val tunFd = try {
            builder.establish()
        } catch (_: Exception) {
            null
        }

        if (tunFd == null) {
            stopVpnAndSelf()
            return
        }

        vpnInterface = tunFd
        forwardPool = ThreadPoolExecutor(
            4,
            DNS_FORWARD_THREADS,
            30L,
            TimeUnit.SECONDS,
            SynchronousQueue(),
            ThreadPoolExecutor.CallerRunsPolicy()
        )
        isRunning = true

        val thread = Thread({
            runTunPacketLoop(tunFd)
        }, "VaultLock-DnsVpn-Loop").apply {
            priority = Thread.NORM_PRIORITY + 1
        }
        tunThread = thread
        thread.start()
    }

    private fun runTunPacketLoop(tunFd: ParcelFileDescriptor) {
        val input = FileInputStream(tunFd.fileDescriptor)
        val output = FileOutputStream(tunFd.fileDescriptor)
        val buffer = ByteArray(MAX_DNS_PACKET_BYTES)

        try {
            while (!Thread.currentThread().isInterrupted && isRunning) {
                val bytesRead = try {
                    input.read(buffer)
                } catch (_: Exception) {
                    break
                }
                if (bytesRead < 0) break
                if (bytesRead == 0) continue

                val parsedPacket = DnsPacketCodec.parseIpv4UdpDnsPacket(buffer, bytesRead)
                if (parsedPacket == null) {
                    // Fast-reject TCP/53 DNS fallback attempts with immediate RST instead of letting client stall
                    val tcpRst = DnsPacketCodec.buildTcpIpv4RstIfApplicable(buffer, bytesRead)
                    if (tcpRst != null) {
                        writeTunPacketSafe(output, tcpRst)
                    }
                    continue
                }
                val question = DnsPacketCodec.parseDnsQuery(parsedPacket.dnsPayload) ?: continue

                val cfg = cachedConfig
                val calAbleBlocked = cfg.isCalAbleGovSavingsBlockerEnabled || cfg.hasActiveCalAbleThreeMonthLock
                val totalHandled = handledCounter.incrementAndGet()
                val dnsBlockingEnabled = cfg.isVpnDnsBlockerEnabled && BankingHostsBlockerEngine.is24x7BlockingActiveForHour()

                val shouldBlock = if (!dnsBlockingEnabled) {
                    false
                } else {
                    domainBlockVerdictCache[question.qName] ?: run {
                        val decision = DnsPacketCodec.shouldBlockDnsDomain(
                            domain = question.qName,
                            blockAiStudio = cfg.isAiStudioWebBlockerEnabled,
                            blockOnlineAndPrepaidBanks = cfg.isOnlineBankingWebBlockerEnabled,
                            customAndForbiddenRules = cachedCombinedCustomRules,
                            hostsEntries = cachedHostsEntries,
                            learnedHabitTerms = cfg.learnedHabitTerms,
                            blockCalAbleGovSavings = calAbleBlocked
                        )
                        if (domainBlockVerdictCache.size >= MAX_VERDICT_CACHE_ENTRIES) {
                            domainBlockVerdictCache.clear()
                        }
                        domainBlockVerdictCache[question.qName] = decision
                        decision
                    }
                }

                if (shouldBlock) {
                    val blockedDnsPayload = DnsPacketCodec.buildBlockedDnsResponse(
                        dnsPayload = parsedPacket.dnsPayload,
                        question = question
                    )
                    val responsePacket = DnsPacketCodec.wrapUdpIpv4Response(
                        srcIp = parsedPacket.dstIp,
                        dstIp = parsedPacket.srcIp,
                        srcPort = parsedPacket.dstPort,
                        dstPort = parsedPacket.srcPort,
                        udpPayload = blockedDnsPayload
                    )
                    writeTunPacketSafe(output, responsePacket)

                    val totalBlocked = blockedCounter.incrementAndGet()
                    recordBlockedDnsHitAsync(
                        domain = question.qName,
                        handledCount = totalHandled,
                        blockedCount = totalBlocked
                    )
                } else {
                    if (totalHandled % HANDLED_PERSIST_BATCH == 0L) {
                        val snapshotBlocked = blockedCounter.get()
                        serviceScope.launch {
                            repository.securityPrefs.recordDnsStats(
                                handledCount = totalHandled,
                                blockedCount = snapshotBlocked
                            )
                        }
                    }
                    val cacheKey = "${question.qName}|${question.qType}|${question.qClass}"
                    val cached = dnsCache[cacheKey]
                    val nowMs = System.currentTimeMillis()
                    if (cached != null && nowMs < cached.expiresAtMillis) {
                        val startedNano = System.nanoTime()
                        val replyPayload = DnsPacketCodec.rewriteDnsTransactionId(
                            cachedResponse = cached.responsePayload,
                            transactionId = question.transactionId
                        )
                        val wrappedPacket = DnsPacketCodec.wrapUdpIpv4Response(
                            srcIp = parsedPacket.dstIp,
                            dstIp = parsedPacket.srcIp,
                            srcPort = parsedPacket.dstPort,
                            dstPort = parsedPacket.srcPort,
                            udpPayload = replyPayload
                        )
                        writeTunPacketSafe(output, wrappedPacket)
                        val elapsedMicros = ((System.nanoTime() - startedNano) / 1_000L).coerceAtLeast(1L)
                        lastDnsMicros.set(elapsedMicros)
                        totalDnsMicros.addAndGet(elapsedMicros)
                        dnsCacheHits.incrementAndGet()
                        publishDnsTelemetrySnapshot(force = false)
                    } else {
                        if (cached != null) {
                            dnsCache.remove(cacheKey)
                        }
                        val pool = forwardPool
                        if (pool != null && !pool.isShutdown) {
                            pool.execute {
                                forwardDnsToUpstreamAndReply(parsedPacket, question, cacheKey, output)
                            }
                        }
                    }
                }
            }
        } finally {
            val finalHandled = handledCounter.get()
            val finalBlocked = blockedCounter.get()
            serviceScope.launch {
                repository.securityPrefs.recordDnsStats(
                    handledCount = finalHandled,
                    blockedCount = finalBlocked
                )
            }
            isRunning = false
            publishDnsTelemetrySnapshot(force = true)
        }
    }

    private fun forwardDnsToUpstreamAndReply(
        queryPacket: ParsedUdpDnsPacket,
        question: ParsedDnsQuestion,
        cacheKey: String,
        output: FileOutputStream
    ) {
        val startedNano = System.nanoTime()
        val upstreams = activeUpstreamDnsAddresses
        val receiveBuffer = ByteArray(MAX_UPSTREAM_DNS_REPLY)
        var upstreamResponse: ByteArray? = null

        val maxCandidates = minOf(3, upstreams.size)
        for (idx in 0 until maxCandidates) {
            val address = upstreams[idx]
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket()
                if (!protect(socket)) {
                    socket.close()
                    continue
                }
                socket.soTimeout = if (idx == 0) UPSTREAM_PRIMARY_TIMEOUT_MS else UPSTREAM_SECONDARY_TIMEOUT_MS
                val outPacket = DatagramPacket(
                    queryPacket.dnsPayload,
                    queryPacket.dnsPayload.size,
                    address,
                    53
                )
                socket.send(outPacket)

                val inPacket = DatagramPacket(receiveBuffer, receiveBuffer.size)
                socket.receive(inPacket)
                if (inPacket.length >= 12) {
                    upstreamResponse = receiveBuffer.copyOf(inPacket.length)
                    break
                }
            } catch (_: Exception) {
                // Fast failover to secondary carrier/Wi-Fi or fallback upstream DNS
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {
                }
            }
        }

        val replyPayload = upstreamResponse ?: return
        val wrappedPacket = DnsPacketCodec.wrapUdpIpv4Response(
            srcIp = queryPacket.dstIp,
            dstIp = queryPacket.srcIp,
            srcPort = queryPacket.dstPort,
            dstPort = queryPacket.srcPort,
            udpPayload = replyPayload
        )
        writeTunPacketSafe(output, wrappedPacket)

        val elapsedMicros = ((System.nanoTime() - startedNano) / 1_000L).coerceAtLeast(1L)
        lastDnsMicros.set(elapsedMicros)
        totalDnsMicros.addAndGet(elapsedMicros)
        dnsForwardedCounter.incrementAndGet()

        val ttlSeconds = DnsPacketCodec.extractMinDnsTtlSeconds(replyPayload)
        if (ttlSeconds > 0 && question.qName.isNotBlank()) {
            val nowMs = System.currentTimeMillis()
            if (dnsCache.size >= MAX_DNS_CACHE_ENTRIES) {
                pruneDnsCache(nowMs)
            }
            dnsCache[cacheKey] = CachedDnsEntry(
                responsePayload = replyPayload,
                expiresAtMillis = nowMs + (ttlSeconds * 1_000L)
            )
        }
        publishDnsTelemetrySnapshot(force = false)
    }

    private fun pruneDnsCache(nowMs: Long) {
        val iter = dnsCache.entries.iterator()
        while (iter.hasNext()) {
            if (iter.next().value.expiresAtMillis <= nowMs) {
                iter.remove()
            }
        }
        if (dnsCache.size >= MAX_DNS_CACHE_ENTRIES) {
            var removed = 0
            val targetRemove = MAX_DNS_CACHE_ENTRIES / 4
            val trimIter = dnsCache.keys.iterator()
            while (trimIter.hasNext() && removed < targetRemove) {
                trimIter.next()
                trimIter.remove()
                removed++
            }
        }
    }

    private fun publishDnsTelemetrySnapshot(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastTelemetryPublishMs < TELEMETRY_PUBLISH_INTERVAL_MS) return
        lastTelemetryPublishMs = now
        val hits = dnsCacheHits.get()
        val forwarded = dnsForwardedCounter.get()
        val totalResolved = hits + forwarded
        val avgMicros = if (totalResolved > 0L) totalDnsMicros.get() / totalResolved else 0L
        speedTelemetry = DnsVpnSpeedTelemetry(
            cacheHits = hits,
            forwardedQueries = forwarded,
            cacheEntryCount = dnsCache.size,
            lastResolveMicros = lastDnsMicros.get(),
            avgResolveMicros = avgMicros,
            activeUpstreamDns = activeUpstreamDnsIps.firstOrNull().orEmpty(),
            underlyingTransport = activeUnderlyingTransportLabel
        )
    }

    private fun writeTunPacketSafe(output: FileOutputStream, packet: ByteArray) {
        synchronized(tunWriteLock) {
            try {
                output.write(packet)
            } catch (_: Exception) {
            }
        }
    }

    private fun recordBlockedDnsHitAsync(
        domain: String,
        handledCount: Long,
        blockedCount: Long
    ) {
        val now = System.currentTimeMillis()
        serviceScope.launch {
            repository.securityPrefs.recordDnsStats(
                handledCount = handledCount,
                blockedCount = blockedCount,
                lastBlockedDomain = domain,
                lastBlockedAtMillis = now
            )
        }

        if (now - lastNotificationUpdateMs >= NOTIFICATION_UPDATE_DEBOUNCE_MS) {
            lastNotificationUpdateMs = now
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(NOTIFICATION_ID, buildNotification(blockedCount))
        }

        val prevLogged = recentEventByDomain[domain] ?: 0L
        if (now - prevLogged >= EVENT_LOG_DEBOUNCE_MS) {
            recentEventByDomain[domain] = now
            serviceScope.launch {
                repository.incrementForbiddenSiteBlockedCount(domain)
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_WEB_BLOCKED,
                    title = "VPN DNS -> 127.0.0.1: $domain",
                    detail = "Zero-slowdown 24/7 Banking DNS resolved $domain to 127.0.0.1 while Wi-Fi and mobile data traffic flowed at native speed.",
                    packageName = domain
                )
            }
        }
    }

    private fun stopVpnAndSelf() {
        isRunning = false
        try {
            tunThread?.interrupt()
        } catch (_: Exception) {
        }
        tunThread = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
        try {
            forwardPool?.shutdownNow()
        } catch (_: Exception) {
        }
        forwardPool = null
        rulesCollectorJob?.cancel()
        rulesCollectorJob = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun buildNotification(blockedCount: Long): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = "DNS-only /32 (0% Wi-Fi & 5G slowdown) • 20,000+ banks blocked • 20,000 AI resume sites open • $blockedCount DNS -> 127.0.0.1"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("VaultLock 24/7 Banking DNS Shield")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VaultLock 24/7 DNS Shield",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Runs a zero-slowdown DNS-only VPN for 24/7 all-banking website blocking."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        isRunning = false
        networkCallback?.let { cb ->
            try {
                val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                cm?.unregisterNetworkCallback(cb)
            } catch (_: Exception) {
            }
            networkCallback = null
        }
        try {
            tunThread?.interrupt()
        } catch (_: Exception) {
        }
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
        try {
            forwardPool?.shutdownNow()
        } catch (_: Exception) {
        }
        forwardPool = null
        rulesCollectorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        data class DnsVpnSpeedTelemetry(
            val cacheHits: Long = 0L,
            val forwardedQueries: Long = 0L,
            val cacheEntryCount: Int = 0,
            val lastResolveMicros: Long = 0L,
            val avgResolveMicros: Long = 0L,
            val activeUpstreamDns: String = "",
            val underlyingTransport: String = "System Default"
        )

        @Volatile
        var speedTelemetry: DnsVpnSpeedTelemetry = DnsVpnSpeedTelemetry()
            private set

        const val VPN_CLIENT_IP = "10.111.222.1"
        const val VPN_DNS_SERVER_IP = "10.111.222.2"
        const val VPN_ROUTE_PREFIX_LENGTH = 32
        const val FULL_SPEED_MODE_LABEL = "DNS-Only /32 Split-Tunnel (0% 5G Data & Wi-Fi Slowdown)"

        private const val VPN_MTU = 1500
        private const val MAX_DNS_PACKET_BYTES = 4096
        private const val MAX_UPSTREAM_DNS_REPLY = 4096
        private const val DNS_FORWARD_THREADS = 64
        private const val UPSTREAM_PRIMARY_TIMEOUT_MS = 450
        private const val UPSTREAM_SECONDARY_TIMEOUT_MS = 900
        private const val MAX_DNS_CACHE_ENTRIES = 2_048
        private const val MAX_VERDICT_CACHE_ENTRIES = 8_192
        private const val HANDLED_PERSIST_BATCH = 100L
        private const val TELEMETRY_PUBLISH_INTERVAL_MS = 1_000L
        private const val NOTIFICATION_UPDATE_DEBOUNCE_MS = 4_000L
        private const val EVENT_LOG_DEBOUNCE_MS = 10_000L

        private const val CHANNEL_ID = "vaultlock_dns_vpn_channel"
        private const val NOTIFICATION_ID = 4111
        private const val ACTION_STOP = "com.example.blocker.ACTION_STOP_DNS_VPN"

        val DEFAULT_UPSTREAM_DNS = listOf("1.1.1.1", "8.8.8.8", "9.9.9.9")

        private val DEFAULT_UPSTREAM_ADDRESSES: List<InetAddress> by lazy {
            listOfNotNull(
                runCatching { InetAddress.getByAddress(byteArrayOf(1, 1, 1, 1)) }.getOrNull(),
                runCatching { InetAddress.getByAddress(byteArrayOf(8, 8, 8, 8)) }.getOrNull(),
                runCatching {
                    InetAddress.getByAddress(
                        byteArrayOf(
                            0x26, 0x06, 0x47, 0x00, 0x47, 0x00, 0x00, 0x00,
                            0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x11, 0x11
                        )
                    )
                }.getOrNull()
            )
        }

        val RCS_AND_MESSAGING_PACKAGES: Set<String> = setOf(
            // Google Messages, Google Carrier Services, Google Jibe RCS & Telephony
            "com.google.android.apps.messaging",
            "com.google.android.ims",
            "com.google.android.dialer",
            "com.google.android.contacts",
            "com.google.android.apps.tycho",
            "com.google.android.talk",

            // Samsung Messages, Phone & Telephony Continuity
            "com.samsung.android.messaging",
            "com.samsung.android.app.telephonyui",
            "com.samsung.android.incallui",
            "com.samsung.android.dialer",
            "com.sec.android.app.voicenote",

            // AOSP & System Telephony / Messaging
            "com.android.mms",
            "com.android.mms.service",
            "com.android.phone",
            "com.android.providers.telephony",
            "com.android.server.telecom",
            "com.android.carrierconfig",
            "com.android.cellbroadcastreceiver",

            // Carrier-specific messaging & IMS services
            "com.verizon.messaging.vzmsgs",
            "com.att.iqi",
            "com.att.firstnet",
            "com.tmobile.mms.mbm",
            "com.tmobile.pr.mytmobile",
            "com.sprint.ms.smf",
            "com.motorola.messaging",
            "com.oneplus.mms",
            "com.asus.message",
            "com.sonyericsson.conversations",
            "com.miui.mms",
            "com.huawei.message",

            // Major messaging and chat apps
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.thoughtcrime.securesms",
            "org.telegram.messenger",
            "org.telegram.plus",
            "com.facebook.orca",
            "com.facebook.mlite",
            "com.discord",
            "com.viber.voip",
            "com.skype.raider",
            "com.wire",
            "im.vector.app"
        )

        fun getDisallowedMessagingPackages(context: Context): Set<String> {
            val result = mutableSetOf<String>()
            result.addAll(RCS_AND_MESSAGING_PACKAGES)

            val pm = context.packageManager

            // Dynamic 1: Default SMS package configured in Android OS
            try {
                val defaultSms = Telephony.Sms.getDefaultSmsPackage(context)
                if (!defaultSms.isNullOrBlank()) {
                    result.add(defaultSms)
                }
            } catch (_: Exception) {
            }

            // Dynamic 2: Query apps that handle SMS / MMS sendto intents
            val smsIntents = listOf(
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                Intent(Intent.ACTION_SENDTO, Uri.parse("sms:")),
                Intent(Intent.ACTION_SENDTO, Uri.parse("mms:")),
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
            )
            for (intent in smsIntents) {
                try {
                    val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryIntentActivities(
                            intent,
                            PackageManager.ResolveInfoFlags.of(0)
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(intent, 0)
                    }
                    for (info in resolveInfos) {
                        val pkg = info.activityInfo?.packageName
                        if (!pkg.isNullOrBlank() && pkg != context.packageName) {
                            result.add(pkg)
                        }
                    }
                } catch (_: Exception) {
                }
            }

            return result
        }

        fun getDisallowedPackages(context: Context): Set<String> {
            return (setOf(context.packageName) + getDisallowedMessagingPackages(context))
        }

        @Volatile
        var isRunning: Boolean = false
            private set

        fun isPrepared(context: Context): Boolean {
            return try {
                prepare(context) == null
            } catch (_: Exception) {
                false
            }
        }

        fun start(context: Context): Boolean {
            if (!isPrepared(context)) return false
            return try {
                val intent = Intent(context, BankingDnsVpnService::class.java)
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (_: Exception) {
                false
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, BankingDnsVpnService::class.java).apply {
                    action = ACTION_STOP
                }
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
