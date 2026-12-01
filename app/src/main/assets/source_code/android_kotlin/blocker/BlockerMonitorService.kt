package com.example.blocker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.catalog.BankingAppCatalog
import com.example.data.catalog.DeviceAppScanner
import com.example.data.catalog.GlobalBankDirectory
import com.example.data.repository.VaultRepository
import com.example.security.PermissionSetupTarget
import com.example.security.SystemPermissionsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BlockerMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private lateinit var repository: VaultRepository
    private lateinit var overlayShieldWindow: OverlayShieldWindow
    private var installReceiver: PackageInstallReceiver? = null

    @Volatile
    private var cachedBlockedPackages: Set<String> = emptySet()

    @Volatile
    private var cachedKnownPackages: Set<String> = emptySet()

    @Volatile
    private var cachedBrowserPackages: Set<String> = emptySet()

    @Volatile
    private var cachedForbiddenSiteRules: Set<String> = emptySet()

    private val lastClassByPackage = mutableMapOf<String, String>()
    private var lastHandledEventTimestamp: Long = 0L
    private var currentForegroundPkg: String? = null
    private var currentForegroundClass: String? = null
    private var lastPausedPkg: String? = null
    private var lastPausedTimestamp: Long = 0L
    private var lastLaunchMillis: Long = 0L
    private var lastLoggedLaunchMillis: Long = 0L
    private var lastLoggedUpdateMillis: Long = 0L
    private var lastBlockedLaunchPkg: String? = null
    private var lastClipboardText: String = ""
    private var clipboardBaselineCaptured: Boolean = false
    private var clipboardListener: ClipboardManager.OnPrimaryClipChangedListener? = null
    private var lastUsageStatsFallbackMillis: Long = 0L
    private var lastUsagePermCheckMillis: Long = 0L
    private var lastPeriodicHousekeepingMillis: Long = 0L
    @Volatile
    private var lastSyncedHostsSignature: String = ""

    override fun onCreate() {
        super.onCreate()
        repository = VaultRepository.getInstance(this)
        overlayShieldWindow = OverlayShieldWindow(this)
        ensureNotificationChannel()
        registerDynamicInstallReceiver()
        registerClipboardListener()
        WatchdogScheduler.ensure24x7WatchdogScheduled(this)
    }

    private fun registerClipboardListener() {
        if (clipboardListener != null) return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            val clipText = try {
                cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
            } catch (_: Exception) {
                ""
            }
            if (clipText.isNotBlank() && clipText != lastClipboardText) {
                lastClipboardText = clipText
                clipboardBaselineCaptured = true
                serviceScope.launch {
                    inspectClipboardAndBlockIfBankPortal(clipText)
                }
            }
        }
        try {
            cm.addPrimaryClipChangedListener(listener)
            clipboardListener = listener
        } catch (_: Exception) {
        }
    }

    private fun registerDynamicInstallReceiver() {
        if (installReceiver != null) return
        val receiver = PackageInstallReceiver()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            this,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        installReceiver = receiver
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = repository.securityPrefs
        val config = prefs.getConfig()
        val hasAnyActiveLock = config.hasActiveThreeMonthLock || config.hasActiveCalAbleThreeMonthLock
        if (hasAnyActiveLock && !config.isProtectionActive) {
            prefs.setProtectionActive(true)
        }

        if (intent?.action == ACTION_STOP && !hasAnyActiveLock) {
            stopMonitoringAndSelf()
            return START_NOT_STICKY
        }

        if (!config.isProtectionActive && !hasAnyActiveLock) {
            stopMonitoringAndSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_SHOW_TAMPER_SHIELD) {
            isRunning = true
            startAsForeground(buildNotification(isReady = SystemPermissionsHelper.hasUsageStatsPermission(this)))
            val shieldTitle = intent.getStringExtra(EXTRA_SHIELD_TITLE) ?: "VaultLock Uninstall Blocked"
            val shieldPkg = intent.getStringExtra(EXTRA_SHIELD_PACKAGE) ?: "com.android.settings"
            launchBlockShield(
                blockedPackage = shieldPkg,
                blockedAppName = shieldTitle,
                isTamperShield = true,
                isInstallGuard = false,
                isWebShield = false
            )
            startMonitoringLoop()
            return START_STICKY
        }

        isRunning = true
        WatchdogScheduler.ensure24x7WatchdogScheduled(this)
        startAsForeground(buildNotification(isReady = SystemPermissionsHelper.hasUsageStatsPermission(this)))

        startMonitoringLoop()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val config = repository.securityPrefs.getConfig()
        if (config.hasActiveThreeMonthLock || config.hasActiveCalAbleThreeMonthLock || config.isProtectionActive) {
            WatchdogScheduler.scheduleImmediateRestartAlarm(applicationContext)
            WatchdogScheduler.ensure24x7WatchdogScheduled(applicationContext)
            start(applicationContext)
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

    private suspend fun syncHostsIfRulesChanged(
        rules: Set<String>,
        config: com.example.security.VaultSecurityConfig,
        forceIfMissing: Boolean = false
    ) {
        val includeCalAble = config.isCalAbleGovSavingsBlockerEnabled || config.hasActiveCalAbleThreeMonthLock
        val mergedRules = rules + config.customBlockedUrls + config.learnedBankPortals
        val signature = "${config.isAiStudioWebBlockerEnabled}|$includeCalAble|${mergedRules.size}|${mergedRules.hashCode()}"
        val fileExists = BankingHostsBlockerEngine.getHostsFile(this@BlockerMonitorService).exists()
        if (signature == lastSyncedHostsSignature && (!forceIfMissing || fileExists)) {
            return
        }
        val syncStatus = BankingHostsBlockerEngine.syncHostsBlocklistFile(
            context = this@BlockerMonitorService,
            extraRules = mergedRules,
            includeAiDomains = config.isAiStudioWebBlockerEnabled,
            includeCalAbleGovSavings = includeCalAble
        )
        lastSyncedHostsSignature = signature
        repository.securityPrefs.recordHostsSyncStats(
            domainCount = syncStatus.uniqueDomainCount,
            entryCount = syncStatus.hostEntryCount,
            syncedAtMillis = syncStatus.lastSyncedMillis
        )
    }

    private fun startMonitoringLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            launch {
                repository.ensureSeeded()
                repository.syncBanksFromInternetIfNeeded()
            }
            launch {
                repository.blockedApps.collect { list ->
                    cachedKnownPackages = list.map { it.packageName }.toSet()
                    cachedBlockedPackages = list.filter { it.isBlocked }.map { it.packageName }.toSet()
                }
            }
            launch {
                repository.forbiddenSiteRules.collect { rules ->
                    cachedForbiddenSiteRules = rules.toSet()
                    syncHostsIfRulesChanged(
                        rules = cachedForbiddenSiteRules,
                        config = repository.securityPrefs.getConfig(),
                        forceIfMissing = true
                    )
                }
            }

            cachedBlockedPackages = repository.getActiveBlockedPackages()
            cachedForbiddenSiteRules = repository.getAllForbiddenSiteRules()
            val initialCfg = repository.securityPrefs.getConfig()
            syncHostsIfRulesChanged(
                rules = cachedForbiddenSiteRules,
                config = initialCfg,
                forceIfMissing = true
            )
            repository.securityPrefs.record24x7Heartbeat()

            var lastReadyState = SystemPermissionsHelper.hasUsageStatsPermission(this@BlockerMonitorService)

            while (isActive) {
                val now = System.currentTimeMillis()
                var config = repository.securityPrefs.getConfig()

                if (now - lastPeriodicHousekeepingMillis >= HOUSEKEEPING_INTERVAL_MS) {
                    lastPeriodicHousekeepingMillis = now

                    repository.securityPrefs.ensureThreeMonthCalAbleCycleInitializedIfArmed(now)
                    val rolledCycle = repository.securityPrefs.checkAndRolloverThreeMonthCycleIfNeeded(now)
                    if (rolledCycle != null) {
                        repository.logSecurityEvent(
                            eventType = VaultRepository.EVENT_LOCK_STARTED,
                            title = "Auto-Locked for 3-Month Cycle #$rolledCycle",
                            detail = "VaultLock automatically re-engaged its 3-month self-lock and issued a fresh cycle."
                        )
                    }
                    val rolledCalAbleCycle = repository.securityPrefs.checkAndRolloverCalAbleThreeMonthCycleIfNeeded(now)
                    if (rolledCalAbleCycle != null) {
                        repository.logSecurityEvent(
                            eventType = VaultRepository.EVENT_LOCK_STARTED,
                            title = "Auto-Locked CalABLE 3-Month Cycle #$rolledCalAbleCycle",
                            detail = "VaultLock automatically re-engaged its 3-month CalABLE & Government Savings unit lock."
                        )
                    }

                    revokeCompletedPermissionSetupGraceIfNeeded()
                    config = repository.securityPrefs.getConfig()

                    WatchdogScheduler.ensure24x7WatchdogScheduled(this@BlockerMonitorService)
                    repository.securityPrefs.record24x7Heartbeat()
                    if (config.isVpnDnsBlockerEnabled &&
                        BankingDnsVpnService.isPrepared(this@BlockerMonitorService) &&
                        !BankingDnsVpnService.isRunning
                    ) {
                        BankingDnsVpnService.start(this@BlockerMonitorService)
                    }
                    cachedBrowserPackages = DeviceAppScanner.getInstalledBrowserPackageSet(this@BlockerMonitorService)
                    if (BankingHostsBlockerEngine.is24x7BlockingActiveForHour() &&
                        !BankingHostsBlockerEngine.getHostsFile(this@BlockerMonitorService).exists()
                    ) {
                        syncHostsIfRulesChanged(
                            rules = cachedForbiddenSiteRules,
                            config = config,
                            forceIfMissing = true
                        )
                    }
                } else if (config.settingsGraceUntilMillis > now) {
                    revokeCompletedPermissionSetupGraceIfNeeded()
                    config = repository.securityPrefs.getConfig()
                }

                val hasAnyActiveLock = config.hasActiveThreeMonthLock || config.hasActiveCalAbleThreeMonthLock
                if (hasAnyActiveLock && !config.isProtectionActive) {
                    repository.securityPrefs.setProtectionActive(true)
                    config = repository.securityPrefs.getConfig()
                }
                if (!config.isProtectionActive && !hasAnyActiveLock) {
                    stopMonitoringAndSelf()
                    break
                }

                if (now - lastUsagePermCheckMillis >= USAGE_PERM_CHECK_INTERVAL_MS) {
                    lastUsagePermCheckMillis = now
                    val hasUsage = SystemPermissionsHelper.hasUsageStatsPermission(this@BlockerMonitorService)
                    if (hasUsage != lastReadyState) {
                        lastReadyState = hasUsage
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                        nm?.notify(NOTIFICATION_ID, buildNotification(isReady = hasUsage))
                    }
                }

                if (lastReadyState) {
                    checkForegroundUsageEvents(
                        isTamperGuardEnabled = config.isTamperGuardEnabled,
                        learnedHabitTerms = config.learnedHabitTerms
                    )
                }

                // Only poll clipboard if OnPrimaryClipChangedListener failed to register
                if (clipboardListener == null) {
                    try {
                        val clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clipText = clipboardManager?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                        if (!clipboardBaselineCaptured) {
                            lastClipboardText = clipText
                            clipboardBaselineCaptured = true
                        } else if (clipText.isNotBlank() && clipText != lastClipboardText) {
                            lastClipboardText = clipText
                            inspectClipboardAndBlockIfBankPortal(clipText)
                        }
                    } catch (_: Exception) {
                    }
                }

                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun inspectClipboardAndBlockIfBankPortal(clipText: String) {
        val config = repository.securityPrefs.getConfig()
        val calAbleEnabled = config.isCalAbleGovSavingsBlockerEnabled || config.hasActiveCalAbleThreeMonthLock
        val isShieldArmed = config.isProtectionActive || config.hasActiveThreeMonthLock || config.hasActiveCalAbleThreeMonthLock
        if (!isShieldArmed || (!config.isOnlineBankingWebBlockerEnabled && !config.isAiStudioWebBlockerEnabled && !calAbleEnabled)) return

        val extractedUrl = WebBlockFilter.extractFirstUrlFromText(clipText)
        val calAbleTargetInput = extractedUrl ?: clipText
        val calAbleHost = WebBlockFilter.extractHostFromUrl(calAbleTargetInput)
        val isCalAbleMatched = calAbleEnabled && (
            (extractedUrl != null && WebBlockFilter.isCalAbleOrGovSavingsUrl(extractedUrl)) ||
                WebBlockFilter.isForbiddenCalAbleQueryText(clipText) ||
                (calAbleHost.isNotBlank() && WebBlockFilter.isCalAbleOrGovSavingsHost(calAbleHost))
            )
        if (isCalAbleMatched) {
            val ruleOrHost = calAbleHost.ifBlank { "calable.ca.gov" }
            repository.incrementForbiddenSiteBlockedCount(calAbleTargetInput)
            repository.logSecurityEvent(
                eventType = VaultRepository.EVENT_WEB_BLOCKED,
                title = "Blocked Copied CalABLE / Gov Savings Portal: $ruleOrHost",
                detail = "VaultLock clipboard guard detected and blocked CalABLE or government ABLE savings access ($calAbleTargetInput) under the 3-month lock unit.",
                packageName = ruleOrHost
            )
            launchBlockShield(
                blockedPackage = ruleOrHost,
                blockedAppName = "CalABLE & Gov Savings ($ruleOrHost)",
                isTamperShield = false,
                isInstallGuard = false,
                isWebShield = true,
                isCalAbleShield = true
            )
            return
        }

        val aiTargetInput = extractedUrl ?: clipText
        val aiHost = WebBlockFilter.extractHostFromUrl(aiTargetInput)
        val isAiMatched = config.isAiStudioWebBlockerEnabled && (
            (extractedUrl != null && WebBlockFilter.isAiStudioOrAiBuilderUrl(extractedUrl)) ||
                WebBlockFilter.isForbiddenAiBuilderQueryText(clipText) ||
                (aiHost.isNotBlank() && WebBlockFilter.isAiStudioOrGoogleResearchHost(aiHost))
            )
        if (isAiMatched) {
            val ruleOrHost = aiHost.ifBlank { "aistudio.google.com" }
            repository.incrementForbiddenSiteBlockedCount(aiTargetInput)
            repository.logSecurityEvent(
                eventType = VaultRepository.EVENT_GOOGLE_RESEARCH_BLOCKED,
                title = "Blocked Copied AI Studio / AI Builder Link: $ruleOrHost",
                detail = "VaultLock clipboard guard detected and blocked Google AI Studio or an AI building app/website ($aiTargetInput).",
                packageName = ruleOrHost
            )
            launchBlockShield(
                blockedPackage = ruleOrHost,
                blockedAppName = "Blocked AI Studio & AI Builder ($ruleOrHost)",
                isTamperShield = false,
                isInstallGuard = false,
                isWebShield = true
            )
            return
        }

        if (!config.isOnlineBankingWebBlockerEnabled) return

        val allBlockedRules = (config.customBlockedUrls + config.learnedBankPortals + cachedForbiddenSiteRules)
            .filterNot { rule ->
                val rHost = WebBlockFilter.extractHostFromUrl(rule)
                val skipAi = !config.isAiStudioWebBlockerEnabled &&
                    rHost.isNotBlank() && WebBlockFilter.isAiStudioOrGoogleResearchHost(rHost)
                val skipCalAble = !calAbleEnabled &&
                    (WebBlockFilter.isCalAbleOrGovSavingsHost(rHost) || WebBlockFilter.isCalAbleOrGovSavingsUrl(rule))
                skipAi || skipCalAble
            }.toSet()
        val isKnownOrHeuristicBlocked = (extractedUrl != null && WebBlockFilter.isBlockedUrl(
            url = extractedUrl,
            blockAiStudio = config.isAiStudioWebBlockerEnabled,
            blockOnlineAndPrepaidBanks = true,
            customBlockedUrls = allBlockedRules,
            learnedHabitTerms = config.learnedHabitTerms,
            blockCalAbleGovSavings = calAbleEnabled
        )) ||
            WebBlockFilter.isBankingLoginUrl(clipText) ||
            WebBlockFilter.isForbiddenBankQueryText(clipText) ||
            WebBlockFilter.matchesLearnedHabitTerms(clipText, config.learnedHabitTerms)

        if (isKnownOrHeuristicBlocked) {
            val targetInput = extractedUrl ?: clipText
            val canonical = repository.learnAndBlockBankingPortal(
                url = targetInput,
                habitTermHint = clipText,
                sourceOverride = GlobalBankDirectory.SRC_CLIPBOARD_AUTO_LEARNED
            )
            if (canonical != null) {
                repository.incrementForbiddenSiteBlockedCount(canonical)
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_PORTAL_LEARNED,
                    title = "Auto-Learned & Blocked in Listen: $canonical",
                    detail = "VaultLock listener automatically detected and blocked a banking login link with zero manual pasting required.",
                    packageName = canonical
                )
                launchBlockShield(
                    blockedPackage = canonical,
                    blockedAppName = "Blocked Bank Portal ($canonical)",
                    isTamperShield = false,
                    isInstallGuard = false,
                    isWebShield = true
                )
            }
            return
        }

        // If an unfamiliar non-safe URL was copied, probe it live on the internet
        if (extractedUrl != null) {
            val host = WebBlockFilter.extractHostFromUrl(extractedUrl)
            if (host.isNotBlank() && !WebBlockFilter.isSafeCommonHost(host)) {
                val probed = repository.exploreAndBlockSingleUrlOnInternet(
                    url = extractedUrl,
                    sourceOverride = GlobalBankDirectory.SRC_CLIPBOARD_AUTO_LEARNED
                )
                if (probed != null) {
                    launchBlockShield(
                        blockedPackage = probed.rule,
                        blockedAppName = "Blocked Bank Portal (${probed.institutionName})",
                        isTamperShield = false,
                        isInstallGuard = false,
                        isWebShield = true
                    )
                }
            }
        }
    }

    private fun revokeCompletedPermissionSetupGraceIfNeeded() {
        val prefs = repository.securityPrefs
        val target = prefs.getSettingsGraceTarget() ?: return
        val completed = when (target) {
            PermissionSetupTarget.USAGE_ACCESS -> SystemPermissionsHelper.hasUsageStatsPermission(this)
            PermissionSetupTarget.OVERLAY -> SystemPermissionsHelper.hasOverlayPermission(this)
            PermissionSetupTarget.DEVICE_ADMIN -> SystemPermissionsHelper.isDeviceAdminActive(this)
            PermissionSetupTarget.BATTERY_OPTIMIZATION -> SystemPermissionsHelper.isIgnoringBatteryOptimizations(this)
            PermissionSetupTarget.DEFAULT_APPS -> SystemPermissionsHelper.isDefaultLinkGuard(this)
        }
        if (completed) {
            prefs.revokeSettingsGraceWindow()
        }
    }

    private fun isAllowedPermissionSetupGrace(
        targetPkg: String,
        activeClass: String?
    ): Boolean {
        if (!BankingAppCatalog.isProtectedSettingsPackage(targetPkg)) return false
        val prefs = repository.securityPrefs
        val target = prefs.getSettingsGraceTarget() ?: return false
        val cls = activeClass?.lowercase().orEmpty()

        // Never allow factory reset, app reset / clear data / force stop / uninstall,
        // Device Admin removal, date-time, VPN, developer options, or Settings homepage
        if (BankingAppCatalog.isSettingsRootOrDisallowedClass(cls) ||
            cls.contains("uninstall") ||
            cls.contains("masterclear") ||
            cls.contains("factoryreset") ||
            cls.contains("factorydatareset") ||
            cls.contains("reset") ||
            cls.contains("erase") ||
            cls.contains("wipe") ||
            cls.contains("recovery") ||
            cls.contains("forcestop") ||
            cls.contains("cleardata") ||
            cls.contains("clearstorage") ||
            cls.contains("clearcache") ||
            cls.contains("appstorage") ||
            cls.contains("installedapp") ||
            cls.contains("appdetails") ||
            cls.contains("appinfo") ||
            cls.contains("manageapplications") ||
            cls.contains("applicationdetails") ||
            cls.contains("applicationssettings") ||
            cls.contains("disableapp") ||
            cls.contains("datetime") ||
            cls.contains("timezone") ||
            cls.contains("vpnsettings") ||
            cls.contains("vpndialog") ||
            cls.contains("developmentsettings") ||
            cls.contains("developer") ||
            cls.contains("securitysettings") ||
            cls.contains("removeadmin") ||
            cls.contains("deactivate")
        ) {
            return false
        }

        return when (target) {
            PermissionSetupTarget.USAGE_ACCESS ->
                !SystemPermissionsHelper.hasUsageStatsPermission(this) &&
                    !cls.contains("deviceadmin") &&
                    !cls.contains("overlay")

            PermissionSetupTarget.OVERLAY ->
                !SystemPermissionsHelper.hasOverlayPermission(this) &&
                    !cls.contains("deviceadmin") &&
                    !cls.contains("usageaccess") &&
                    !cls.contains("usagestats")

            PermissionSetupTarget.DEVICE_ADMIN ->
                !SystemPermissionsHelper.isDeviceAdminActive(this) &&
                    (cls.contains("deviceadmin") || cls.contains("adddeviceadmin") || cls.isBlank()) &&
                    !cls.contains("deviceadminsettings")

            PermissionSetupTarget.BATTERY_OPTIMIZATION ->
                !SystemPermissionsHelper.isIgnoringBatteryOptimizations(this) &&
                    !cls.contains("deviceadmin") &&
                    !cls.contains("usageaccess") &&
                    !cls.contains("overlay")

            PermissionSetupTarget.DEFAULT_APPS ->
                !SystemPermissionsHelper.isDefaultLinkGuard(this) &&
                    !cls.contains("deviceadmin") &&
                    !cls.contains("usageaccess") &&
                    !cls.contains("overlay")
        }
    }

    private suspend fun checkForegroundUsageEvents(
        isTamperGuardEnabled: Boolean,
        learnedHabitTerms: Set<String>
    ) {
        val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return
        val now = System.currentTimeMillis()
        val windowStart = if (lastHandledEventTimestamp > 0L) {
            (lastHandledEventTimestamp - 200L).coerceAtLeast(now - 10_000L)
        } else {
            now - 10_000L
        }

        val events = usageStatsManager.queryEvents(windowStart, now)
        val event = UsageEvents.Event()
        var sawNewEvent = false

        val prevHandledTs = lastHandledEventTimestamp
        var maxBatchTs = prevHandledTs

        if (events != null) {
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.timeStamp <= prevHandledTs) continue
                if (event.timeStamp > maxBatchTs) {
                    maxBatchTs = event.timeStamp
                }

                val isForegroundResume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }

                val isForegroundPause = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_PAUSED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
                }

                if (isForegroundResume) {
                    val pkg = event.packageName
                    val cls = event.className.orEmpty()
                    currentForegroundPkg = pkg
                    currentForegroundClass = cls
                    if (cls.isNotBlank()) {
                        lastClassByPackage[pkg] = cls
                    }
                    sawNewEvent = true

                    if (BankingAppCatalog.isTamperSensitiveSettingsClass(cls) ||
                        BankingAppCatalog.isSettingsRootOrDisallowedClass(cls)
                    ) {
                        repository.securityPrefs.revokeSoftwareUpdateGraceWindow()
                        repository.securityPrefs.revokeBluetoothGraceWindow()
                    } else if (BankingAppCatalog.isSoftwareUpdateActivity(pkg, cls)) {
                        repository.securityPrefs.grantSoftwareUpdateGraceWindow()
                        val nowElapsed = System.currentTimeMillis()
                        if (nowElapsed - lastLoggedUpdateMillis >= UPDATE_LOG_DEBOUNCE_MS) {
                            lastLoggedUpdateMillis = nowElapsed
                            repository.logSecurityEvent(
                                eventType = VaultRepository.EVENT_SYSTEM_UPDATE_ALLOWED,
                                title = "OS Software Update Settings Opened",
                                detail = "Allowed OS software update forever in ${if (pkg == "com.android.settings") "Settings" else pkg} ($cls).",
                                packageName = pkg
                            )
                        }
                    } else if (BankingAppCatalog.isBluetoothOrMediaSettingsActivity(pkg, cls)) {
                        repository.securityPrefs.grantBluetoothGraceWindow()
                    } else if (pkg != packageName &&
                        !BankingAppCatalog.isProtectedSettingsPackage(pkg) &&
                        !BankingAppCatalog.isSystemOrPopupPackage(pkg)
                    ) {
                        repository.securityPrefs.revokeSoftwareUpdateGraceWindow()
                        repository.securityPrefs.revokeBluetoothGraceWindow()
                    }
                } else if (isForegroundPause && currentForegroundPkg == event.packageName) {
                    lastPausedPkg = event.packageName
                    lastPausedTimestamp = event.timeStamp
                    lastClassByPackage.remove(event.packageName)
                    currentForegroundPkg = null
                    currentForegroundClass = null
                    sawNewEvent = true
                }
            }
        }
        if (maxBatchTs > lastHandledEventTimestamp) {
            lastHandledEventTimestamp = maxBatchTs
        }

        // Fallback to recent UsageStats at most every 4 seconds when no fresh transition occurred
        if (!sawNewEvent && currentForegroundPkg == null &&
            (now - lastUsageStatsFallbackMillis) >= USAGE_STATS_FALLBACK_INTERVAL_MS
        ) {
            lastUsageStatsFallbackMillis = now
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                now - 15_000L,
                now
            )
            val recent = stats?.maxByOrNull { it.lastTimeUsed }
            if (recent != null &&
                (now - recent.lastTimeUsed) < 3_500L &&
                !(recent.packageName == lastPausedPkg && (now - lastPausedTimestamp) < 10_000L) &&
                !BankingAppCatalog.isSystemOrPopupPackage(recent.packageName)
            ) {
                currentForegroundPkg = recent.packageName
                currentForegroundClass = lastClassByPackage[recent.packageName]
            }
        }

        val targetPkg = currentForegroundPkg
        if (targetPkg == null || targetPkg == packageName) {
            overlayShieldWindow.dismiss()
            return
        }

        val prefs = repository.securityPrefs
        val activeClass = currentForegroundClass ?: lastClassByPackage[targetPkg]
        val isProtectedSettingsPkg = BankingAppCatalog.isProtectedSettingsPackage(targetPkg)
        val isSystemUpdatePkg = BankingAppCatalog.isSoftwareUpdatePackage(targetPkg)

        // Always allow non-Settings system popups, permission dialogs, PackageInstaller uninstalls/installs,
        // dedicated Software Update packages, Bluetooth services, Play Store, Galaxy Store, Launchers, and Browsers.
        if (!isProtectedSettingsPkg && (
                isSystemUpdatePkg ||
                    BankingAppCatalog.isSoftwareUpdateActivity(targetPkg, activeClass) ||
                    BankingAppCatalog.isBluetoothOrMediaSettingsActivity(targetPkg, activeClass) ||
                    BankingAppCatalog.isSystemOrPopupPackage(targetPkg) ||
                    BankingAppCatalog.isPackageInstallerPackage(targetPkg) ||
                    BankingAppCatalog.installerAndStorePackages.contains(targetPkg) ||
                    BankingAppCatalog.isAppStorePackage(targetPkg) ||
                    BankingAppCatalog.isLauncherPackage(targetPkg) ||
                    BankingAppCatalog.isBrowserApp(targetPkg, cachedBrowserPackages)
                )
        ) {
            overlayShieldWindow.dismiss()
            return
        }

        // Strict Phone Settings Lockdown: only Bluetooth Settings & OS Software Update Settings stay open forever
        // (plus targeted onboarding permission setup while not yet granted). Factory reset, App Info / Clear Data /
        // Force Stop / Uninstall / Reset App, Device Admin removal, and general Settings screens are blocked.
        if (isProtectedSettingsPkg) {
            val isAllowedSettingsScreen = BankingAppCatalog.isPhoneSettingsScreenAllowed(
                packageName = targetPkg,
                className = activeClass,
                isBluetoothSessionActive = prefs.isBluetoothSessionActive(),
                isSoftwareUpdateSessionActive = prefs.isSoftwareUpdateSessionActive()
            ) || isAllowedPermissionSetupGrace(targetPkg, activeClass)

            val configSnapshot = prefs.getConfig()
            val shouldLockPhoneSettings = isTamperGuardEnabled ||
                configSnapshot.hasActiveThreeMonthLock ||
                configSnapshot.hasActiveCalAbleThreeMonthLock

            if (isAllowedSettingsScreen || !shouldLockPhoneSettings) {
                overlayShieldWindow.dismiss()
                return
            }

            val nowElapsed = System.currentTimeMillis()
            if (lastBlockedLaunchPkg == targetPkg &&
                (nowElapsed - lastLaunchMillis) < RELAUNCH_DEBOUNCE_MS &&
                overlayShieldWindow.isShowing()
            ) {
                return
            }
            val shouldLogEvent = lastBlockedLaunchPkg != targetPkg ||
                (nowElapsed - lastLoggedLaunchMillis) >= LOG_DEBOUNCE_MS
            lastBlockedLaunchPkg = targetPkg
            lastLaunchMillis = nowElapsed
            if (shouldLogEvent) {
                lastLoggedLaunchMillis = nowElapsed
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_TAMPER_ATTEMPT,
                    title = "Blocked Phone Settings / Reset Attempt",
                    detail = "Locked $targetPkg (${activeClass.orEmpty()}) to prevent factory reset, app reset/clear data, or settings tampering while Bluetooth & OS Software Update remain open forever.",
                    packageName = targetPkg
                )
            }
            launchBlockShield(
                blockedPackage = targetPkg,
                blockedAppName = "Phone Settings & Reset Guard",
                isTamperShield = true,
                isInstallGuard = false,
                isWebShield = false
            )
            return
        }

        val isUnlistedBankOrPrepaid = if (!cachedKnownPackages.contains(targetPkg) &&
            !BankingAppCatalog.protectedSystemPackages.contains(targetPkg)
        ) {
            checkIfUnlistedBankOrMail(
                targetPkg = targetPkg,
                activeClass = activeClass,
                learnedHabitTerms = learnedHabitTerms
            )
        } else {
            false
        }

        val isCalAbleTargetApp = BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp(
            packageName = targetPkg,
            displayName = targetPkg,
            activeClassName = activeClass,
            detectedBrowserPackages = cachedBrowserPackages
        )
        val calAbleLockActive = prefs.getConfig().let {
            it.isCalAbleGovSavingsBlockerEnabled || it.hasActiveCalAbleThreeMonthLock
        }

        val isBlockedTarget = (cachedBlockedPackages.contains(targetPkg) ||
            isUnlistedBankOrPrepaid ||
            (isCalAbleTargetApp && calAbleLockActive)) &&
            !prefs.isTempAppOverrideActive(targetPkg)

        if (!isBlockedTarget) {
            overlayShieldWindow.dismiss()
            return
        }

        val nowElapsed = System.currentTimeMillis()
        if (lastBlockedLaunchPkg == targetPkg &&
            (nowElapsed - lastLaunchMillis) < RELAUNCH_DEBOUNCE_MS &&
            overlayShieldWindow.isShowing()
        ) {
            return
        }

        val shouldLogEvent = lastBlockedLaunchPkg != targetPkg ||
            (nowElapsed - lastLoggedLaunchMillis) >= LOG_DEBOUNCE_MS

        lastBlockedLaunchPkg = targetPkg
        lastLaunchMillis = nowElapsed

        val displayName = if (isUnlistedBankOrPrepaid || isCalAbleTargetApp) {
            repository.lockDetectedForegroundBankIfUnlisted(targetPkg)
        } else {
            repository.getAppDisplayName(targetPkg)
        }
        val isCalAbleShield = isCalAbleTargetApp ||
            BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp(
                packageName = targetPkg,
                displayName = displayName,
                activeClassName = activeClass,
                detectedBrowserPackages = cachedBrowserPackages
            )
        if (shouldLogEvent) {
            lastLoggedLaunchMillis = nowElapsed
            repository.recordBlockedAttempt(targetPkg, displayName)
        }

        launchBlockShield(
            blockedPackage = targetPkg,
            blockedAppName = displayName,
            isTamperShield = false,
            isInstallGuard = false,
            isWebShield = false,
            isCalAbleShield = isCalAbleShield
        )
    }

    private fun checkIfUnlistedBankOrMail(
        targetPkg: String,
        activeClass: String?,
        learnedHabitTerms: Set<String>
    ): Boolean {
        return try {
            val pm = packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(
                    targetPkg,
                    android.content.pm.PackageManager.ApplicationInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(targetPkg, 0)
            }
            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (isSystemApp && BankingAppCatalog.getCatalogMatch(targetPkg) == null) {
                return false
            }
            val label = pm.getApplicationLabel(appInfo).toString().ifBlank { targetPkg }
            val isNonBankCategory = DeviceAppScanner.isNonBankSystemCategory(appInfo)
            BankingAppCatalog.isLikelyBankOrMailApp(
                packageName = targetPkg,
                displayName = label,
                isNonBankCategory = isNonBankCategory,
                learnedHabitTerms = learnedHabitTerms,
                activeClassName = activeClass,
                detectedBrowserPackages = cachedBrowserPackages
            )
        } catch (_: Exception) {
            BankingAppCatalog.isLikelyBankOrMailApp(
                packageName = targetPkg,
                displayName = targetPkg,
                learnedHabitTerms = learnedHabitTerms,
                activeClassName = activeClass,
                detectedBrowserPackages = cachedBrowserPackages
            )
        }
    }

    private fun launchBlockShield(
        blockedPackage: String,
        blockedAppName: String,
        isTamperShield: Boolean,
        isInstallGuard: Boolean,
        isWebShield: Boolean = false,
        isCalAbleShield: Boolean = false
    ) {
        val intent = Intent(this, BlockedOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_PACKAGE, blockedPackage)
            putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_APP_NAME, blockedAppName)
            putExtra(BlockedOverlayActivity.EXTRA_IS_TAMPER_SHIELD, isTamperShield)
            putExtra(BlockedOverlayActivity.EXTRA_IS_INSTALL_GUARD, isInstallGuard)
            putExtra(BlockedOverlayActivity.EXTRA_IS_WEB_SHIELD, isWebShield)
            putExtra(BlockedOverlayActivity.EXTRA_IS_CALABLE_SHIELD, isCalAbleShield)
        }

        val cfg = repository.securityPrefs.getConfig()
        val targetEndMillis = if (isCalAbleShield && cfg.calAbleLockEndMillis > 0L) {
            cfg.calAbleLockEndMillis
        } else {
            cfg.lockEndMillis
        }

        if (SystemPermissionsHelper.hasOverlayPermission(this)) {
            overlayShieldWindow.show(
                blockedAppName = blockedAppName,
                blockedPackage = blockedPackage,
                isTamperShield = isTamperShield,
                lockEndMillis = targetEndMillis,
                isCalAbleShield = isCalAbleShield
            )
            try {
                startActivity(intent)
            } catch (_: Exception) {
            }
        } else {
            // Fallback high-priority alert if Display Over Other Apps hasn't been enabled yet
            val pendingIntent = PendingIntent.getActivity(
                this,
                blockedPackage.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alert = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("$blockedAppName is Locked by VaultLock")
                .setContentText("Enable 'Display over other apps' in VaultLock to auto-project the lock shield.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(ALERT_NOTIFICATION_ID, alert)
            try {
                startActivity(intent)
            } catch (_: SecurityException) {
                // Background launch blocked until user grants SYSTEM_ALERT_WINDOW
            }
        }
    }

    private fun stopMonitoringAndSelf() {
        isRunning = false
        WatchdogScheduler.cancelWatchdog(this)
        BankingDnsVpnService.stop(this)
        if (::overlayShieldWindow.isInitialized) {
            overlayShieldWindow.dismiss()
        }
        monitorJob?.cancel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun buildNotification(isReady: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hostsEntryCount = repository.securityPrefs.getConfig().hostsEntryCount

        val title = if (isReady) {
            "VaultLock 24/7 Active Guard"
        } else {
            "VaultLock 24/7: Usage Access Needed"
        }
        val text = if (isReady) {
            val hostsInfo = if (hostsEntryCount > 0) " • $hostsEntryCount blocked hosts (127.0.0.1)" else ""
            "24/7 nonstop guard locking banking sites, Chime, Yahoo Mail, Google AI Studio & AI builders$hostsInfo."
        } else {
            "Tap to grant Usage Access so VaultLock can enforce 24/7 app, AI builder & hosts blocking."
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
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
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)

            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                "VaultLock Block Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a restricted banking, Yahoo Mail, or admin tamper attempt is blocked."
            }
            nm.createNotificationChannel(alertChannel)
        }
    }

    override fun onDestroy() {
        isRunning = false
        if (::overlayShieldWindow.isInitialized) {
            overlayShieldWindow.dismiss()
        }
        clipboardListener?.let { listener ->
            try {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.removePrimaryClipChangedListener(listener)
            } catch (_: Exception) {
            }
            clipboardListener = null
        }
        installReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
            installReceiver = null
        }
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "vaultlock_guard_channel"
        private const val ALERT_CHANNEL_ID = "vaultlock_block_alerts"
        private const val NOTIFICATION_ID = 4105
        private const val ALERT_NOTIFICATION_ID = 4106
        private const val POLL_INTERVAL_MS = 500L
        private const val USAGE_STATS_FALLBACK_INTERVAL_MS = 4_000L
        private const val USAGE_PERM_CHECK_INTERVAL_MS = 2_000L
        private const val HOUSEKEEPING_INTERVAL_MS = 60_000L
        private const val RELAUNCH_DEBOUNCE_MS = 750L
        private const val LOG_DEBOUNCE_MS = 4_000L
        private const val UPDATE_LOG_DEBOUNCE_MS = 30_000L
        private const val ACTION_STOP = "com.example.blocker.ACTION_STOP"
        private const val ACTION_SHOW_TAMPER_SHIELD = "com.example.blocker.ACTION_SHOW_TAMPER_SHIELD"
        private const val EXTRA_SHIELD_TITLE = "extra_shield_title"
        private const val EXTRA_SHIELD_PACKAGE = "extra_shield_package"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, BlockerMonitorService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun showImmediateTamperShield(
            context: Context,
            title: String,
            blockedPackage: String = "com.android.settings"
        ) {
            val intent = Intent(context, BlockerMonitorService::class.java).apply {
                action = ACTION_SHOW_TAMPER_SHIELD
                putExtra(EXTRA_SHIELD_TITLE, title)
                putExtra(EXTRA_SHIELD_PACKAGE, blockedPackage)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BlockerMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
