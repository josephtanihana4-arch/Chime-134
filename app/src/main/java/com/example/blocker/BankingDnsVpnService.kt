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
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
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
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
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
 *   - Safe general internet domains are forwarded asynchronously over a `protect()`ed UDP socket
 *     to the active Wi-Fi/Cellular upstream DNS servers discovered via `ConnectivityManager`.
 */
class BankingDnsVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: VaultRepository

    private var vpnInterface: ParcelFileDescriptor? = null
    private var tunThread: Thread? = null
    private var forwardPool: ExecutorService? = null
    private var rulesCollectorJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val tunWriteLock = Any()
    private val handledCounter = AtomicLong(0L)
    private val blockedCounter = AtomicLong(0L)
    private val recentEventByDomain = ConcurrentHashMap<String, Long>()

    @Volatile
    private var cachedConfig: VaultSecurityConfig = VaultSecurityConfig()

    @Volatile
    private var cachedForbiddenRules: Set<String> = emptySet()

    @Volatile
    private var cachedHostsEntries: Set<String> = emptySet()

    @Volatile
    private var activeUpstreamDnsIps: List<String> = DEFAULT_UPSTREAM_DNS

    @Volatile
    private var lastNotificationUpdateMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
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
        val combined = forbiddenRules + cfg.customBlockedUrls + cfg.learnedBankPortals
        val includeCalAble = cfg.isCalAbleGovSavingsBlockerEnabled || cfg.hasActiveCalAbleThreeMonthLock
        cachedHostsEntries = BankingHostsBlockerEngine.buildAllBankingHostEntries(
            extraRules = combined,
            includeAiDomains = cfg.isAiStudioWebBlockerEnabled,
            includeCalAbleGovSavings = includeCalAble
        ).toSet()
    }

    private fun registerNetworkDnsObserver() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                refreshUpstreamDnsServers()
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                extractUpstreamIpv4Dns(linkProperties)?.let { resolved ->
                    activeUpstreamDnsIps = resolved
                }
            }

            override fun onLost(network: Network) {
                refreshUpstreamDnsServers()
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        } catch (_: Exception) {
        }
    }

    private fun refreshUpstreamDnsServers() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val activeNetwork = cm.activeNetwork
        val lp = activeNetwork?.let { cm.getLinkProperties(it) }
        val resolved = lp?.let { extractUpstreamIpv4Dns(it) }
        if (!resolved.isNullOrEmpty()) {
            activeUpstreamDnsIps = resolved
        }
    }

    private fun extractUpstreamIpv4Dns(lp: LinkProperties): List<String>? {
        val servers = lp.dnsServers
            .filterIsInstance<Inet4Address>()
            .mapNotNull { it.hostAddress }
            .filter { ip -> ip.isNotBlank() && ip != VPN_DNS_SERVER_IP && ip != VPN_CLIENT_IP }
            .distinct()
        return if (servers.isNotEmpty()) {
            (servers + DEFAULT_UPSTREAM_DNS).distinct()
        } else {
            null
        }
    }

    private fun startVpnTunnelIfNeeded() {
        if (vpnInterface != null && isRunning) return

        val builder = Builder()
            .setSession("VaultLock 24/7 DNS Shield")
            .setMtu(VPN_MTU)
            .addAddress(VPN_CLIENT_IP, 32)
            .addDnsServer(VPN_DNS_SERVER_IP)
            // CRITICAL: Route ONLY 10.111.222.2/32 DNS packets through TUN.
            // Do NOT add 0.0.0.0/0 so cellular mobile data & Wi-Fi traffic stays 100% native speed.
            .addRoute(VPN_DNS_SERVER_IP, 32)
            .allowBypass()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }
        // Disallow VaultLock itself (prevents DNS loop) AND all RCS, SMS, MMS, and Carrier IMS packages
        // so they bypass the VPN tunnel completely and connect directly over carrier mobile data & Wi-Fi.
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
        forwardPool = Executors.newFixedThreadPool(DNS_FORWARD_THREADS)
        isRunning = true

        val thread = Thread({
            runTunPacketLoop(tunFd)
        }, "VaultLock-DnsVpn-Loop")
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

                val parsedPacket = DnsPacketCodec.parseIpv4UdpDnsPacket(buffer, bytesRead) ?: continue
                val question = DnsPacketCodec.parseDnsQuery(parsedPacket.dnsPayload) ?: continue

                val cfg = cachedConfig
                val calAbleBlocked = cfg.isCalAbleGovSavingsBlockerEnabled || cfg.hasActiveCalAbleThreeMonthLock
                val totalHandled = handledCounter.incrementAndGet()
                val shouldBlock = BankingHostsBlockerEngine.is24x7BlockingActiveForHour() &&
                    cfg.isVpnDnsBlockerEnabled &&
                    DnsPacketCodec.shouldBlockDnsDomain(
                        domain = question.qName,
                        blockAiStudio = cfg.isAiStudioWebBlockerEnabled,
                        blockOnlineAndPrepaidBanks = cfg.isOnlineBankingWebBlockerEnabled,
                        customAndForbiddenRules = cachedForbiddenRules + cfg.customBlockedUrls + cfg.learnedBankPortals,
                        hostsEntries = cachedHostsEntries,
                        learnedHabitTerms = cfg.learnedHabitTerms,
                        blockCalAbleGovSavings = calAbleBlocked
                    )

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
                        repository.securityPrefs.recordDnsStats(
                            handledCount = totalHandled,
                            blockedCount = blockedCounter.get()
                        )
                    }
                    val pool = forwardPool
                    if (pool != null && !pool.isShutdown) {
                        pool.execute {
                            forwardDnsToUpstreamAndReply(parsedPacket, output)
                        }
                    }
                }
            }
        } finally {
            repository.securityPrefs.recordDnsStats(
                handledCount = handledCounter.get(),
                blockedCount = blockedCounter.get()
            )
            isRunning = false
        }
    }

    private fun forwardDnsToUpstreamAndReply(
        queryPacket: ParsedUdpDnsPacket,
        output: FileOutputStream
    ) {
        val upstreams = activeUpstreamDnsIps
        val receiveBuffer = ByteArray(MAX_UPSTREAM_DNS_REPLY)
        var upstreamResponse: ByteArray? = null

        for (upstreamIp in upstreams.take(2)) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket()
                if (!protect(socket)) {
                    socket.close()
                    continue
                }
                socket.soTimeout = UPSTREAM_TIMEOUT_MS
                val address = InetAddress.getByName(upstreamIp)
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
                // Fall through to secondary upstream DNS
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
        repository.securityPrefs.recordDnsStats(
            handledCount = handledCount,
            blockedCount = blockedCount,
            lastBlockedDomain = domain,
            lastBlockedAtMillis = now
        )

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
        val body = "DNS-only /32 tunnel active (0% Wi-Fi & data slowdown) • $blockedCount bank & AI Studio/builder DNS -> 127.0.0.1"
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
        const val VPN_CLIENT_IP = "10.111.222.1"
        const val VPN_DNS_SERVER_IP = "10.111.222.2"
        const val VPN_ROUTE_PREFIX_LENGTH = 32
        const val FULL_SPEED_MODE_LABEL = "DNS-Only /32 Split-Tunnel (0% Cellular & Wi-Fi Slowdown)"

        private const val VPN_MTU = 1500
        private const val MAX_DNS_PACKET_BYTES = 4096
        private const val MAX_UPSTREAM_DNS_REPLY = 4096
        private const val DNS_FORWARD_THREADS = 16
        private const val UPSTREAM_TIMEOUT_MS = 2_500
        private const val HANDLED_PERSIST_BATCH = 20L
        private const val NOTIFICATION_UPDATE_DEBOUNCE_MS = 4_000L
        private const val EVENT_LOG_DEBOUNCE_MS = 10_000L

        private const val CHANNEL_ID = "vaultlock_dns_vpn_channel"
        private const val NOTIFICATION_ID = 4111
        private const val ACTION_STOP = "com.example.blocker.ACTION_STOP_DNS_VPN"

        val DEFAULT_UPSTREAM_DNS = listOf("1.1.1.1", "8.8.8.8", "9.9.9.9")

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
