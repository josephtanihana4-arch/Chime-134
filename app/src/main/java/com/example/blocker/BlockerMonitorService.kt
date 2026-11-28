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
    private var lastLaunchMillis: Long = 0L
    private var lastLoggedLaunchMillis: Long = 0L
    private var lastLoggedUpdateMillis: Long = 0L
    private var lastBlockedLaunchPkg: String? = null
    private var lastClipboardText: String = ""
    private var clipboardListener: ClipboardManager.OnPrimaryClipChangedListener? = null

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
        if (config.hasActiveTwoYearLock && !config.isProtectionActive) {
            prefs.setProtectionActive(true)
        }

        if (intent?.action == ACTION_STOP && !config.hasActiveTwoYearLock) {
            stopMonitoringAndSelf()
            return START_NOT_STICKY
        }

        if (!config.isProtectionActive && !config.hasActiveTwoYearLock) {
            stopMonitoringAndSelf()
            return START_NOT_STICKY
        }

        isRunning = true
        WatchdogScheduler.ensure24x7WatchdogScheduled(this)
        startAsForeground(buildNotification(isReady = SystemPermissionsHelper.hasUsageStatsPermission(this)))

        if (intent?.action == ACTION_SHOW_TAMPER_SHIELD) {
            val targetName = intent.getStringExtra(EXTRA_SHIELD_TITLE)
                ?: "VaultLock Administrative & Popup Protector"
            val targetPkg = intent.getStringExtra(EXTRA_SHIELD_PACKAGE) ?: "com.android.settings"
            launchBlockShield(
                blockedPackage = targetPkg,
                blockedAppName = targetName,
                isTamperShield = true,
                isInstallGuard = false,
                isWebShield = false
            )
        }

        startMonitoringLoop()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val config = repository.securityPrefs.getConfig()
        if (config.hasActiveTwoYearLock || config.isProtectionActive) {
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
                    val cfg = repository.securityPrefs.getConfig()
                    val syncStatus = BankingHostsBlockerEngine.syncHostsBlocklistFile(
                        context = this@BlockerMonitorService,
                        extraRules = cachedForbiddenSiteRules + cfg.customBlockedUrls + cfg.learnedBankPortals
                    )
                    repository.securityPrefs.recordHostsSyncStats(
                        domainCount = syncStatus.uniqueDomainCount,
                        entryCount = syncStatus.hostEntryCount,
                        syncedAtMillis = syncStatus.lastSyncedMillis
                    )
                }
            }

            cachedBlockedPackages = repository.getActiveBlockedPackages()
            cachedForbiddenSiteRules = repository.getAllForbiddenSiteRules()
            val initialCfg = repository.securityPrefs.getConfig()
            val initialHostsSync = BankingHostsBlockerEngine.syncHostsBlocklistFile(
                context = this@BlockerMonitorService,
                extraRules = cachedForbiddenSiteRules + initialCfg.customBlockedUrls + initialCfg.learnedBankPortals
            )
            repository.securityPrefs.recordHostsSyncStats(
                domainCount = initialHostsSync.uniqueDomainCount,
                entryCount = initialHostsSync.hostEntryCount,
                syncedAtMillis = initialHostsSync.lastSyncedMillis
            )
            repository.securityPrefs.record24x7Heartbeat()

            var lastReadyState = SystemPermissionsHelper.hasUsageStatsPermission(this@BlockerMonitorService)
            var scanTickCount = 0

            while (isActive) {
                val rolledCycle = repository.securityPrefs.checkAndRolloverTwoYearCycleIfNeeded()
                if (rolledCycle != null) {
                    repository.logSecurityEvent(
                        eventType = VaultRepository.EVENT_LOCK_STARTED,
                        title = "Auto-Locked for 2-Year Cycle #$rolledCycle",
                        detail = "VaultLock automatically re-engaged its 2-year self-lock and issued a fresh 1-Time PIN cycle."
                    )
                }

                revokeCompletedPermissionSetupGraceIfNeeded()

                var config = repository.securityPrefs.getConfig()
                if (config.hasActiveTwoYearLock && !config.isProtectionActive) {
                    repository.securityPrefs.setProtectionActive(true)
                    config = repository.securityPrefs.getConfig()
                }
                if (!config.isProtectionActive && !config.hasActiveTwoYearLock) {
                    stopMonitoringAndSelf()
                    break
                }

                if (scanTickCount % INSTALL_SCAN_EVERY_TICKS == 0) {
                    WatchdogScheduler.ensure24x7WatchdogScheduled(this@BlockerMonitorService)
                    repository.securityPrefs.record24x7Heartbeat()
                    if (config.isVpnDnsBlockerEnabled &&
                        BankingDnsVpnService.isPrepared(this@BlockerMonitorService) &&
                        !BankingDnsVpnService.isRunning
                    ) {
                        BankingDnsVpnService.start(this@BlockerMonitorService)
                    }
                    val detectedBrowsers = DeviceAppScanner.getInstalledBrowserPackageSet(this@BlockerMonitorService)
                    cachedBrowserPackages = detectedBrowsers
                    if (config.isInstallBlockerEnabled) {
                        val installedApps = DeviceAppScanner.getInstalledLauncherApps(this@BlockerMonitorService)
                        repository.autoDiscoverAndLockInstalledBanksAndMail(
                            installedLaunchers = installedApps,
                            learnedHabitTerms = config.learnedHabitTerms,
                            detectedBrowserPackages = detectedBrowsers
                        )
                    }
                    // Verify 24/7 hosts blocklist stays intact on disk every scan cycle (zero off-hours removal)
                    if (BankingHostsBlockerEngine.is24x7BlockingActiveForHour() &&
                        !BankingHostsBlockerEngine.getHostsFile(this@BlockerMonitorService).exists()
                    ) {
                        val repaired = BankingHostsBlockerEngine.syncHostsBlocklistFile(
                            context = this@BlockerMonitorService,
                            extraRules = cachedForbiddenSiteRules + config.customBlockedUrls + config.learnedBankPortals
                        )
                        repository.securityPrefs.recordHostsSyncStats(
                            domainCount = repaired.uniqueDomainCount,
                            entryCount = repaired.hostEntryCount,
                            syncedAtMillis = repaired.lastSyncedMillis
                        )
                    }
                }
                scanTickCount++

                val hasUsage = SystemPermissionsHelper.hasUsageStatsPermission(this@BlockerMonitorService)
                if (hasUsage != lastReadyState) {
                    lastReadyState = hasUsage
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    nm?.notify(NOTIFICATION_ID, buildNotification(isReady = hasUsage))
                }

                if (hasUsage) {
                    checkForegroundUsageEvents(
                        isTamperGuardEnabled = config.isTamperGuardEnabled,
                        learnedHabitTerms = config.learnedHabitTerms
                    )
                }

                // Automatic clipboard auto-learning fallback poll: detects copied banking login links / portals without manual pasting
                try {
                    val clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clipText = clipboardManager?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    if (clipText.isNotBlank() && clipText != lastClipboardText) {
                        lastClipboardText = clipText
                        inspectClipboardAndBlockIfBankPortal(clipText)
                    }
                } catch (_: Exception) {
                }

                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun inspectClipboardAndBlockIfBankPortal(clipText: String) {
        val config = repository.securityPrefs.getConfig()
        val isShieldArmed = config.isProtectionActive || config.hasActiveTwoYearLock
        if (!isShieldArmed || !config.isOnlineBankingWebBlockerEnabled) return

        val extractedUrl = WebBlockFilter.extractFirstUrlFromText(clipText)
        val allBlockedRules = config.customBlockedUrls + config.learnedBankPortals + cachedForbiddenSiteRules
        val isKnownOrHeuristicBlocked = (extractedUrl != null && WebBlockFilter.isBlockedUrl(
            url = extractedUrl,
            blockAiStudio = config.isAiStudioWebBlockerEnabled,
            blockOnlineAndPrepaidBanks = true,
            customBlockedUrls = allBlockedRules,
            learnedHabitTerms = config.learnedHabitTerms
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

        // Never allow uninstall, reset, force-stop, app-details, or date-time screens
        if (cls.contains("uninstall") ||
            cls.contains("masterclear") ||
            cls.contains("factoryreset") ||
            cls.contains("resetdashboard") ||
            cls.contains("forcestop") ||
            cls.contains("datetimesettings") ||
            cls.contains("developmentsettings")
        ) {
            return false
        }

        return when (target) {
            PermissionSetupTarget.USAGE_ACCESS ->
                !SystemPermissionsHelper.hasUsageStatsPermission(this) &&
                    !cls.contains("deviceadmin") &&
                    !cls.contains("installedapp") &&
                    !cls.contains("appdetails")

            PermissionSetupTarget.OVERLAY ->
                !SystemPermissionsHelper.hasOverlayPermission(this) &&
                    !cls.contains("deviceadmin") &&
                    !cls.contains("installedapp") &&
                    !cls.contains("appdetails")

            PermissionSetupTarget.DEVICE_ADMIN ->
                !SystemPermissionsHelper.isDeviceAdminActive(this) &&
                    (cls.contains("deviceadmin") || cls.contains("adddeviceadmin") || cls.isBlank()) &&
                    !cls.contains("removeadmin") &&
                    !cls.contains("deactivate")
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

        if (events != null) {
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.timeStamp <= lastHandledEventTimestamp) continue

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
                    lastHandledEventTimestamp = event.timeStamp
                    sawNewEvent = true

                    if (BankingAppCatalog.isTamperSensitiveSettingsClass(cls)) {
                        repository.securityPrefs.revokeSoftwareUpdateGraceWindow()
                        repository.securityPrefs.revokeBluetoothGraceWindow()
                    } else if (BankingAppCatalog.isSoftwareUpdateActivity(pkg, cls)) {
                        repository.securityPrefs.grantSoftwareUpdateGraceWindow(UPDATE_GRACE_WINDOW_MS)
                        val nowElapsed = System.currentTimeMillis()
                        if (nowElapsed - lastLoggedUpdateMillis >= UPDATE_LOG_DEBOUNCE_MS) {
                            lastLoggedUpdateMillis = nowElapsed
                            repository.logSecurityEvent(
                                eventType = VaultRepository.EVENT_SYSTEM_UPDATE_ALLOWED,
                                title = "Android Software Update Detected",
                                detail = "Allowed Android update flow in ${if (pkg == "com.android.settings") "Settings" else pkg} ($cls).",
                                packageName = pkg
                            )
                        }
                    } else if (BankingAppCatalog.isBluetoothOrMediaSettingsActivity(pkg, cls)) {
                        repository.securityPrefs.grantBluetoothGraceWindow(UPDATE_GRACE_WINDOW_MS)
                    }
                } else if (isForegroundPause && currentForegroundPkg == event.packageName) {
                    currentForegroundPkg = null
                    currentForegroundClass = null
                    lastHandledEventTimestamp = event.timeStamp
                    sawNewEvent = true
                }
            }
        }

        // Fallback to recent UsageStats if no event transition occurred in this poll
        if (!sawNewEvent && currentForegroundPkg == null) {
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                now - 15_000L,
                now
            )
            val recent = stats?.maxByOrNull { it.lastTimeUsed }
            if (recent != null && (now - recent.lastTimeUsed) < 3_500L) {
                currentForegroundPkg = recent.packageName
                currentForegroundClass = lastClassByPackage[recent.packageName]
            }
        }

        val targetPkg = currentForegroundPkg ?: return
        if (targetPkg == packageName) {
            overlayShieldWindow.dismiss()
            return
        }

        val prefs = repository.securityPrefs
        val activeClass = currentForegroundClass ?: lastClassByPackage[targetPkg]
        val isProtectedSettingsPkg = BankingAppCatalog.isProtectedSettingsPackage(targetPkg)
        val isTamperSensitiveClass = BankingAppCatalog.isTamperSensitiveSettingsClass(activeClass)
        val isUninstallerOrApkDisable = BankingAppCatalog.isUninstallerOrApkDisableActivity(targetPkg, activeClass)
        val isSystemUpdatePkg = BankingAppCatalog.isSoftwareUpdatePackage(targetPkg)
        val isSettingsUpdateDetected = !isUninstallerOrApkDisable &&
            (BankingAppCatalog.isSoftwareUpdateActivity(targetPkg, activeClass) ||
                (isProtectedSettingsPkg && prefs.isInSoftwareUpdateGraceWindow() && !isTamperSensitiveClass))
        val isBluetoothOrMediaSettingsDetected = !isUninstallerOrApkDisable &&
            (BankingAppCatalog.isBluetoothOrMediaSettingsActivity(targetPkg, activeClass) ||
                (isProtectedSettingsPkg && prefs.isInBluetoothGraceWindow() && !isTamperSensitiveClass))

        // Allow Android OS updates, Google Play system updates, and Bluetooth/media Settings
        if (isSystemUpdatePkg || isSettingsUpdateDetected || isBluetoothOrMediaSettingsDetected) {
            overlayShieldWindow.dismiss()
            return
        }

        // Allow Google Play Store and Samsung Galaxy Store for installing apps, updating apps,
        // and uninstalling apps with zero simulation (100% real Android OS).
        if (BankingAppCatalog.isAppStorePackage(targetPkg)) {
            overlayShieldWindow.dismiss()
            return
        }

        // Allow Package Installers for installing apps, updating apps, and uninstalling apps on the device
        if (BankingAppCatalog.isPackageInstallerPackage(targetPkg)) {
            overlayShieldWindow.dismiss()
            return
        }

        // Allow ALL dynamically detected third-party browsers (Chrome, Samsung Internet, Firefox, Edge, etc.)
        if (BankingAppCatalog.isBrowserApp(targetPkg, cachedBrowserPackages)) {
            overlayShieldWindow.dismiss()
            return
        }

        // Allow any other installer or store packages
        if (BankingAppCatalog.installerAndStorePackages.contains(targetPkg)) {
            overlayShieldWindow.dismiss()
            return
        }

        val isUnlistedBankOrPrepaid = if (!cachedKnownPackages.contains(targetPkg) &&
            !isProtectedSettingsPkg &&
            !BankingAppCatalog.protectedSystemPackages.contains(targetPkg) &&
            !BankingAppCatalog.installerAndStorePackages.contains(targetPkg)
        ) {
            checkIfUnlistedBankOrMail(
                targetPkg = targetPkg,
                activeClass = activeClass,
                learnedHabitTerms = learnedHabitTerms
            )
        } else {
            false
        }

        val isBlockedTarget = (cachedBlockedPackages.contains(targetPkg) || isUnlistedBankOrPrepaid) &&
            !prefs.isTempAppOverrideActive(targetPkg)

        val isPermissionSetupGrace = isAllowedPermissionSetupGrace(targetPkg, activeClass)
        val hasAdminGrace = !prefs.getConfig().hasActiveTwoYearLock &&
            (prefs.isInSettingsGraceWindow() || prefs.isTempAppOverrideActive(targetPkg))

        // Block ALL administrative settings, Device Admin settings, App Info, SubSettings,
        // and Reset in Android Settings during active protection / 2-year lock.
        val isSettingsOrAdminTamper = isProtectedSettingsPkg && !isPermissionSetupGrace
        val isVaultLockTamper = isSettingsOrAdminTamper && isTamperSensitiveClass
        val isTamperProtectedScreen = (isTamperGuardEnabled || prefs.getConfig().hasActiveTwoYearLock) &&
            (isSettingsOrAdminTamper || isVaultLockTamper) &&
            !hasAdminGrace &&
            !isPermissionSetupGrace

        if (!isBlockedTarget && !isTamperProtectedScreen) {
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

        val displayName = when {
            isUninstallerOrApkDisable -> "VaultLock Uninstaller & APK Shield"
            isSettingsOrAdminTamper || isTamperSensitiveClass -> "Administrative Settings & Popup Protector"
            isUnlistedBankOrPrepaid -> repository.lockDetectedForegroundBankIfUnlisted(targetPkg)
            else -> repository.getAppDisplayName(targetPkg)
        }
        if (shouldLogEvent) {
            lastLoggedLaunchMillis = nowElapsed
            if (isTamperProtectedScreen) {
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_TAMPER_ATTEMPT,
                    title = if (isUninstallerOrApkDisable) {
                        "VaultLock Uninstaller / APK Disable Blocked"
                    } else {
                        "Administrative Settings & Popup Shield Triggered"
                    },
                    detail = "Blocked unauthorized access to $displayName ($targetPkg / ${activeClass.orEmpty()}) while 2-year lock is active.",
                    packageName = targetPkg
                )
            } else {
                repository.recordBlockedAttempt(targetPkg, displayName)
            }
        }

        launchBlockShield(
            blockedPackage = targetPkg,
            blockedAppName = displayName,
            isTamperShield = isTamperProtectedScreen,
            isInstallGuard = false,
            isWebShield = false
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
        isWebShield: Boolean = false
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
        }

        if (SystemPermissionsHelper.hasOverlayPermission(this)) {
            overlayShieldWindow.show(
                blockedAppName = blockedAppName,
                blockedPackage = blockedPackage,
                isTamperShield = isTamperShield,
                lockEndMillis = repository.securityPrefs.getConfig().lockEndMillis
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
            val hostsInfo = if (hostsEntryCount > 0) " • $hostsEntryCount banking hosts (127.0.0.1)" else ""
            "24/7 nonstop guard locking all banking sites, Chime, banks & Yahoo Mail$hostsInfo."
        } else {
            "Tap to grant Usage Access so VaultLock can enforce 24/7 banking app & hosts blocking."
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
        private const val POLL_INTERVAL_MS = 250L
        private const val INSTALL_SCAN_EVERY_TICKS = 20
        private const val RELAUNCH_DEBOUNCE_MS = 750L
        private const val LOG_DEBOUNCE_MS = 4_000L
        private const val UPDATE_LOG_DEBOUNCE_MS = 30_000L
        private const val UPDATE_GRACE_WINDOW_MS = 180_000L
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
