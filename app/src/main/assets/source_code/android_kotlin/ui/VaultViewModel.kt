package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blocker.BankingDnsVpnService
import com.example.blocker.BankingHostsBlockerEngine
import com.example.blocker.BlockedOverlayActivity
import com.example.blocker.BlockerMonitorService
import com.example.blocker.HabitCategory
import com.example.blocker.WatchdogScheduler
import com.example.blocker.WebBlockFilter
import com.example.data.catalog.BankingAppCatalog
import com.example.data.catalog.InstalledBrowserApp
import com.example.data.catalog.InstalledDeviceApp
import com.example.data.db.BlockedAppEntity
import com.example.data.db.ForbiddenSiteEntity
import com.example.data.db.SavingsDepositEntity
import com.example.data.db.SecurityEventEntity
import com.example.data.repository.VaultRepository
import com.example.security.PermissionSetupTarget
import com.example.security.SecurityPrefs
import com.example.security.SystemPermissionsHelper
import com.example.security.SystemProtectionStatus
import com.example.security.VaultSecurityConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface PendingAdminAction {
    val promptTitle: String
    val promptSubtitle: String
    val isSealedDuringTwoYearUnit: Boolean
    val requiresMasterPin: Boolean
        get() = false

    data class ToggleAppBlock(
        val packageName: String,
        val displayName: String,
        val targetBlocked: Boolean
    ) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = !targetBlocked
        override val promptTitle: String =
            if (targetBlocked) "Lock $displayName" else "Unlock $displayName"
        override val promptSubtitle: String =
            if (targetBlocked) {
                "Enter your Separate In-App PIN (not your Vault Master PIN) to lock $displayName."
            } else {
                "Enter your Separate In-App PIN to unblock $displayName after the 2-year lock completes."
            }
    }

    data class AddCustomApp(
        val packageName: String,
        val displayName: String,
        val category: String
    ) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = false
        override val promptTitle: String = "Add $displayName to VaultLock"
        override val promptSubtitle: String =
            "Enter your Separate In-App PIN (must differ from Master PIN) to lock this app."
    }

    data class AddCustomBlockedLink(
        val url: String
    ) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = false
        override val promptTitle: String = "Block Web Login Link"
        override val promptSubtitle: String =
            "Enter your Separate In-App PIN to lock this banking or login link for the 2-year unit."
    }

    data class RemoveCustomApp(val app: BlockedAppEntity) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = true
        override val promptTitle: String = "Remove ${app.displayName}"
        override val promptSubtitle: String =
            "Removing a blocked app is sealed until your 2-year lock completes."
    }

    data class SetProtectionActive(val active: Boolean) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = !active
        override val promptTitle: String =
            if (active) "Keep Blocker Shield Active" else "Inactivate VaultLock APK"
        override val promptSubtitle: String =
            if (active) {
                "Enter your Separate In-App PIN to reinforce real-time Chime, bank & Yahoo Mail protection."
            } else {
                "Making the VaultLock APK inactive is not allowed during the 2-year lock unit."
            }
    }

    data class SetTamperGuard(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Enable Self-Uninstall & Tamper Guard" else "Disable Self-Uninstall Guard"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN to lock VaultLock against uninstalling itself or force-stopping."
            } else {
                "Disabling Self-Uninstall & Tamper Guard is blocked during the 2-year lock unit (auto-locks per 2 years)."
            }
    }

    data class SetInstallBlocker(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = false
        override val promptTitle: String =
            if (enabled) "Enable Manual Scan Auto-Lock" else "Disable Manual Scan Auto-Lock"
        override val promptSubtitle: String =
            "Enter your Separate In-App PIN to update manual bank scan auto-locking (app installs are always allowed)."
    }

    data class SetAiStudioWebBlocker(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Block AI Studio & AI Builders" else "Allow AI Studio & AI Builders"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN to block Google AI Studio (aistudio.google.com), Play Store AI building apps & AI building websites across DNS-Only VPN, 127.0.0.1 hosts, Link Guard & external browsers."
            } else {
                "Disabling the AI Studio & AI Builder Blocker is sealed until the 2-year lock unit completes."
            }
    }

    data class SetOnlineBankingWebBlocker(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Block Online & Prepaid Banking Web" else "Allow Online Banking Web"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN to block online banking, bank institutions & prepaid bank URLs via DNS-only VPN, hosts blocklist & Link Guard."
            } else {
                "Disabling the Online & Prepaid Banking Web Blocker is not allowed during the 2-year unit."
            }
    }

    data class SetVpnDnsBlocker(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Enable Zero-Slowdown Banking DNS VPN" else "Disable Banking DNS VPN"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN to enforce DNS-only banking blocking (mobile data & Wi-Fi bypass at native speed)."
            } else {
                "Disabling the Banking DNS VPN shield is not allowed during the 2-year lock unit."
            }
    }

    data class SetAutoRelockEveryTwoYears(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Enable Auto-Lock Per 2 Years" else "Disable Auto-Lock Per 2 Years"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN so VaultLock automatically re-locks every 2 years."
            } else {
                "Disabling 2-year auto-relock is not allowed during the 2-year unit."
            }
    }

    data object ExtendLockTwoYears : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = false
        override val promptTitle: String = "Extend 2-Year Commitment"
        override val promptSubtitle: String =
            "Enter your Separate In-App PIN to lock in an additional 2 years."
    }

    data object DeactivateDeviceAdmin : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = true
        override val promptTitle: String = "Uninstall / Remove VaultLock"
        override val promptSubtitle: String =
            "Uninstalling VaultLock or deactivating Device Admin is blocked during the 2-year lock unit (auto-locks per 2 years)."
    }

    data object StartNextTwoYearPinCycle : PendingAdminAction {
        override val isSealedDuringTwoYearUnit: Boolean = false
        override val requiresMasterPin: Boolean = true
        override val promptTitle: String = "Verify Completed 2-Year Master PIN"
        override val promptSubtitle: String =
            "Enter your Vault Master PIN to configure a fresh 2-year Master PIN and Separate In-App PIN."
    }
}

data class VaultUiState(
    val config: VaultSecurityConfig = VaultSecurityConfig(),
    val systemStatus: SystemProtectionStatus = SystemProtectionStatus(),
    val blockedApps: List<BlockedAppEntity> = emptyList(),
    val installedPackageNames: Set<String> = emptySet(),
    val installedDeviceApps: List<InstalledDeviceApp> = emptyList(),
    val installedBrowsers: List<InstalledBrowserApp> = emptyList(),
    val isDefaultLinkGuardActive: Boolean = false,
    val deposits: List<SavingsDepositEntity> = emptyList(),
    val totalSavedCents: Long = 0L,
    val totalBlockedAttempts: Int = 0,
    val securityEvents: List<SecurityEventEntity> = emptyList(),
    val forbiddenSites: List<ForbiddenSiteEntity> = emptyList(),
    val isExploringInternet: Boolean = false,
    val internetExplorationStatus: String? = null,
    val fdicRegistryTotalAvailable: Int = 0,
    val isWatchdogScheduled: Boolean = false,
    val isMonitorServiceRunning: Boolean = false,
    val isVpnDnsRunning: Boolean = false,
    val hostsFilePreview: String = "",
    val hostsFilePath: String = "",
    val nowMillis: Long = System.currentTimeMillis()
)

class VaultViewModel(
    private val appContext: Context,
    private val repository: VaultRepository
) : ViewModel() {

    private val _systemStatus = MutableStateFlow(SystemPermissionsHelper.getStatus(appContext))
    private val _installedPackageNames = MutableStateFlow<Set<String>>(emptySet())
    private val _installedDeviceApps = MutableStateFlow<List<InstalledDeviceApp>>(emptyList())
    private val _installedBrowsers = MutableStateFlow<List<InstalledBrowserApp>>(emptyList())
    private val _isDefaultLinkGuardActive = MutableStateFlow(SystemPermissionsHelper.isDefaultLinkGuard(appContext))
    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())

    private val _isExploringInternet = MutableStateFlow(false)
    private val _internetExplorationStatus = MutableStateFlow<String?>(null)
    private val _fdicRegistryTotalAvailable = MutableStateFlow(0)
    private var fdicNextPageOffset = 0
    private var wikidataNextPageOffset = 0

    private val _pendingAction = MutableStateFlow<PendingAdminAction?>(null)
    val pendingAction: StateFlow<PendingAdminAction?> = _pendingAction.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _showNewCyclePinDialog = MutableStateFlow(false)
    val showNewCyclePinDialog: StateFlow<Boolean> = _showNewCyclePinDialog.asStateFlow()

    private val _separatePinSetupError = MutableStateFlow<String?>(null)
    val separatePinSetupError: StateFlow<String?> = _separatePinSetupError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isWatchdogScheduled = MutableStateFlow(WatchdogScheduler.is24x7WatchdogScheduled(appContext))
    private val _isMonitorServiceRunning = MutableStateFlow(BlockerMonitorService.isRunning)
    private val _isVpnDnsRunning = MutableStateFlow(BankingDnsVpnService.isRunning)
    private val _hostsFilePreview = MutableStateFlow("")
    private val _hostsFilePath = MutableStateFlow(BankingHostsBlockerEngine.getHostsFile(appContext).absolutePath)

    private val hostsDaemonSnapshotFlow = combine(
        _isWatchdogScheduled,
        _isMonitorServiceRunning,
        _isVpnDnsRunning,
        _hostsFilePreview,
        _hostsFilePath
    ) { watchdog, running, vpnRunning, preview, path ->
        HostsDaemonSnapshot(watchdog, running, vpnRunning, preview, path)
    }

    private val browserSnapshotFlow = combine(
        _installedBrowsers,
        _isDefaultLinkGuardActive,
        _nowMillis,
        hostsDaemonSnapshotFlow
    ) { browsers, linkGuardActive, now, hostsDaemon ->
        BrowserSnapshot(browsers, linkGuardActive, now, hostsDaemon)
    }

    private val internetExplorerSnapshotFlow = combine(
        repository.forbiddenSites,
        _isExploringInternet,
        _internetExplorationStatus,
        _fdicRegistryTotalAvailable
    ) { sites, exploring, status, fdicTotal ->
        InternetExplorerSnapshot(
            forbiddenSites = sites,
            isExploringInternet = exploring,
            internetExplorationStatus = status,
            fdicRegistryTotalAvailable = fdicTotal
        )
    }

    private val deviceSnapshotFlow = combine(
        _systemStatus,
        _installedPackageNames,
        _installedDeviceApps,
        browserSnapshotFlow
    ) { sys, installedSet, installedList, browserSnap ->
        DeviceSnapshot(
            systemStatus = sys,
            installedSet = installedSet,
            installedList = installedList,
            installedBrowsers = browserSnap.browsers,
            isDefaultLinkGuardActive = browserSnap.linkGuardActive,
            nowMillis = browserSnap.nowMillis,
            hostsDaemon = browserSnap.hostsDaemon
        )
    }

    private val vaultDataFlow = combine(
        repository.securityConfig,
        repository.blockedApps,
        repository.deposits,
        repository.totalSavedCents,
        repository.totalBlockedAttempts,
        repository.securityEvents
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        VaultDataSnapshot(
            config = values[0] as VaultSecurityConfig,
            blockedApps = values[1] as List<BlockedAppEntity>,
            deposits = values[2] as List<SavingsDepositEntity>,
            totalSavedCents = values[3] as Long,
            totalBlockedAttempts = values[4] as Int,
            securityEvents = values[5] as List<SecurityEventEntity>
        )
    }

    val uiState: StateFlow<VaultUiState> = combine(
        vaultDataFlow,
        deviceSnapshotFlow,
        internetExplorerSnapshotFlow
    ) { data, dev, explorer ->
        VaultUiState(
            config = data.config,
            systemStatus = dev.systemStatus,
            blockedApps = data.blockedApps,
            installedPackageNames = dev.installedSet,
            installedDeviceApps = dev.installedList,
            installedBrowsers = dev.installedBrowsers,
            isDefaultLinkGuardActive = dev.isDefaultLinkGuardActive,
            deposits = data.deposits,
            totalSavedCents = data.totalSavedCents,
            totalBlockedAttempts = data.totalBlockedAttempts,
            securityEvents = data.securityEvents,
            forbiddenSites = explorer.forbiddenSites,
            isExploringInternet = explorer.isExploringInternet,
            internetExplorationStatus = explorer.internetExplorationStatus,
            fdicRegistryTotalAvailable = explorer.fdicRegistryTotalAvailable,
            isWatchdogScheduled = dev.hostsDaemon.isWatchdogScheduled,
            isMonitorServiceRunning = dev.hostsDaemon.isMonitorServiceRunning,
            isVpnDnsRunning = dev.hostsDaemon.isVpnDnsRunning,
            hostsFilePreview = dev.hostsDaemon.hostsFilePreview,
            hostsFilePath = dev.hostsDaemon.hostsFilePath,
            nowMillis = dev.nowMillis
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VaultUiState(
            config = repository.securityPrefs.getConfig(),
            systemStatus = SystemPermissionsHelper.getStatus(appContext),
            isDefaultLinkGuardActive = SystemPermissionsHelper.isDefaultLinkGuard(appContext)
        )
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            val cfg = repository.securityPrefs.getConfig()
            if (cfg.hasActiveTwoYearLock && !cfg.isProtectionActive) {
                repository.securityPrefs.setProtectionActive(true)
            }
            refreshDeviceState()
            if (repository.securityPrefs.getConfig().isProtectionActive || cfg.hasActiveTwoYearLock) {
                WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
                BlockerMonitorService.start(appContext)
                if (cfg.isVpnDnsBlockerEnabled && BankingDnsVpnService.isPrepared(appContext)) {
                    BankingDnsVpnService.start(appContext)
                }
            }
            syncAllBankingHostsInternal(showBanner = false)
            launch {
                val initialSync = repository.syncBanksFromInternetIfNeeded()
                if (initialSync != null && initialSync.discoveredSites.isNotEmpty()) {
                    if (initialSync.fdicTotalAvailable > 0) {
                        _fdicRegistryTotalAvailable.value = initialSync.fdicTotalAvailable
                    }
                    fdicNextPageOffset = 500
                    wikidataNextPageOffset = 250
                    _internetExplorationStatus.value =
                        "Live internet sync added ${initialSync.discoveredSites.size} verified banks (FDIC & Wikidata)."
                    syncAllBankingHostsInternal(showBanner = false)
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val rolledCycle = repository.securityPrefs.checkAndRolloverTwoYearCycleIfNeeded(now)
                if (rolledCycle != null) {
                    repository.logSecurityEvent(
                        eventType = VaultRepository.EVENT_LOCK_STARTED,
                        title = "Auto-Locked for 2-Year Cycle #$rolledCycle",
                        detail = "VaultLock automatically re-locked itself for the next 2-year term."
                    )
                    WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
                    BlockerMonitorService.start(appContext)
                }
                val cfg = repository.securityPrefs.getConfig()
                if (cfg.hasActiveTwoYearLock && !BlockerMonitorService.isRunning) {
                    WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
                    BlockerMonitorService.start(appContext)
                }
                if (cfg.hasActiveTwoYearLock &&
                    cfg.isVpnDnsBlockerEnabled &&
                    BankingDnsVpnService.isPrepared(appContext) &&
                    !BankingDnsVpnService.isRunning
                ) {
                    BankingDnsVpnService.start(appContext)
                }
                _isMonitorServiceRunning.value = BlockerMonitorService.isRunning
                _isWatchdogScheduled.value = WatchdogScheduler.is24x7WatchdogScheduled(appContext)
                _isVpnDnsRunning.value = BankingDnsVpnService.isRunning
                _nowMillis.value = now
                delay(1_000L)
            }
        }
    }

    fun refreshDeviceState() {
        _systemStatus.value = SystemPermissionsHelper.getStatus(appContext)
        _isDefaultLinkGuardActive.value = SystemPermissionsHelper.isDefaultLinkGuard(appContext)
        _isMonitorServiceRunning.value = BlockerMonitorService.isRunning
        _isWatchdogScheduled.value = WatchdogScheduler.is24x7WatchdogScheduled(appContext)
        _isVpnDnsRunning.value = BankingDnsVpnService.isRunning
        val config = repository.securityPrefs.getConfig()
        if (config.hasActiveTwoYearLock && !config.isProtectionActive) {
            repository.securityPrefs.setProtectionActive(true)
        }
        if ((config.isProtectionActive || config.hasActiveTwoYearLock) && !BlockerMonitorService.isRunning) {
            WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
            BlockerMonitorService.start(appContext)
        }
        if ((config.isProtectionActive || config.hasActiveTwoYearLock) &&
            config.isVpnDnsBlockerEnabled &&
            BankingDnsVpnService.isPrepared(appContext) &&
            !BankingDnsVpnService.isRunning
        ) {
            BankingDnsVpnService.start(appContext)
            _isVpnDnsRunning.value = BankingDnsVpnService.isRunning
        }
        viewModelScope.launch {
            val (installedSet, installedList) = repository.scanInstalledApps()
            val browsers = repository.scanInstalledBrowsers()
            _installedPackageNames.value = installedSet
            _installedDeviceApps.value = installedList
            _installedBrowsers.value = browsers
            if (repository.securityPrefs.getConfig().isInstallBlockerEnabled) {
                repository.autoDiscoverAndLockInstalledBanksAndMail(
                    installedLaunchers = installedList,
                    learnedHabitTerms = repository.securityPrefs.getConfig().learnedHabitTerms,
                    detectedBrowserPackages = browsers.map { it.packageName }.toSet()
                )
            }
            val preview = BankingHostsBlockerEngine.readHostsPreview(appContext)
            if (preview.isNotBlank()) {
                _hostsFilePreview.value = preview
            }
        }
    }

    fun scanInstalledBanksNow() {
        viewModelScope.launch {
            val (installedSet, installedList) = repository.scanInstalledApps()
            val browsers = repository.scanInstalledBrowsers()
            _installedPackageNames.value = installedSet
            _installedDeviceApps.value = installedList
            _installedBrowsers.value = browsers
            _isDefaultLinkGuardActive.value = SystemPermissionsHelper.isDefaultLinkGuard(appContext)
            val newlyLocked = repository.autoDiscoverAndLockInstalledBanksAndMail(
                installedLaunchers = installedList,
                learnedHabitTerms = repository.securityPrefs.getConfig().learnedHabitTerms,
                detectedBrowserPackages = browsers.map { it.packageName }.toSet()
            )
            _statusBanner.value = if (newlyLocked > 0) {
                "Auto-locked $newlyLocked newly detected bank/mail app(s); ${browsers.size} Play Store browser(s) accepted."
            } else {
                "Scanned ${installedList.size} apps & ${browsers.size} Play Store browser(s) — banks are locked, all third-party browsers accepted."
            }
        }
    }

    fun setPreferredBrowser(packageName: String) {
        repository.securityPrefs.setPreferredBrowserPackage(packageName)
        if (packageName.isBlank()) {
            _statusBanner.value = "All Play Store third-party browsers accepted (system chooser mode)."
        } else {
            val label = _installedBrowsers.value
                .firstOrNull { it.packageName == packageName }
                ?.displayName
                ?: BankingAppCatalog.friendlySystemAppName(packageName)
                ?: packageName
            _statusBanner.value = "Preferred Play Store browser set to $label (all third-party browsers accepted)."
        }
    }

    fun openExternalBrowserHome() {
        val preferred = repository.securityPrefs.getConfig().preferredBrowserPackage
        val launched = SystemPermissionsHelper.launchThirdPartyBrowser(
            context = appContext,
            targetUrl = "https://www.google.com",
            preferredPackage = preferred
        )
        if (!launched) {
            _statusBanner.value = "No Play Store third-party browser APK detected on this device."
        }
    }

    fun uninstallPhoneApp(packageName: String) {
        if (packageName == appContext.packageName) {
            _statusBanner.value =
                "VaultLock cannot be uninstalled during your locked 2-year term (auto-locks per 2 years)."
            viewModelScope.launch {
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_TAMPER_ATTEMPT,
                    title = "Blocked Self-Uninstall Attempt",
                    detail = "Blocked attempt to uninstall VaultLock itself during the active 2-year lock term.",
                    packageName = packageName
                )
            }
            return
        }
        try {
            repository.securityPrefs.grantOtherAppUninstallGraceWindow(
                targetPackage = packageName,
                selfPackage = appContext.packageName
            )
            val intent = SystemPermissionsHelper.createUninstallAppIntent(packageName)
            appContext.startActivity(intent)
        } catch (e: Exception) {
            _statusBanner.value = "Unable to uninstall $packageName: ${e.localizedMessage}"
        }
    }

    fun logMonthlySavingsDeposit(amountCents: Long, note: String, monthNumber: Int) {
        if (amountCents <= 0L) {
            _statusBanner.value = "Enter a valid positive savings amount."
            return
        }
        viewModelScope.launch {
            repository.addSavingsDeposit(
                amountCents = amountCents,
                note = note,
                monthNumber = monthNumber
            )
            _statusBanner.value = "Logged $${VaultRepository.formatCents(amountCents)} for Month ${monthNumber.coerceIn(1, 24)}."
        }
    }

    fun deleteSavingsDeposit(id: Long) {
        viewModelScope.launch {
            repository.deleteSavingsDeposit(id)
            _statusBanner.value = "Removed savings entry."
        }
    }

    fun syncAllBankingHostsNow() {
        viewModelScope.launch {
            syncAllBankingHostsInternal(showBanner = true)
        }
    }

    fun startVpnDnsShieldIfPrepared() {
        viewModelScope.launch {
            repository.securityPrefs.setVpnDnsBlockerEnabled(true)
            if (BankingDnsVpnService.start(appContext)) {
                _systemStatus.value = SystemPermissionsHelper.getStatus(appContext)
                _isVpnDnsRunning.value = true
                _statusBanner.value =
                    "Zero-slowdown 24/7 Banking DNS VPN active (10.111.222.2/32 • full cellular & Wi-Fi speed)."
            } else {
                _statusBanner.value = "Grant Android VPN permission to activate 24/7 DNS banking blocking."
            }
        }
    }

    fun onVpnConsentResult(granted: Boolean) {
        if (granted) {
            startVpnDnsShieldIfPrepared()
        } else {
            _statusBanner.value = "VPN permission declined — grant it anytime for zero-slowdown DNS banking blocking."
        }
    }

    suspend fun getFullBankingHostsContent(): String {
        return BankingHostsBlockerEngine.readFullHostsFile(appContext)
    }

    private suspend fun syncAllBankingHostsInternal(showBanner: Boolean) {
        val cfg = repository.securityPrefs.getConfig()
        val rawRules = repository.getAllForbiddenSiteRules() +
            cfg.customBlockedUrls +
            cfg.learnedBankPortals
        val rules = if (cfg.isAiStudioWebBlockerEnabled) {
            rawRules
        } else {
            rawRules.filterNot { rule ->
                val rHost = WebBlockFilter.extractHostFromUrl(rule)
                rHost.isNotBlank() && WebBlockFilter.isAiStudioOrGoogleResearchHost(rHost)
            }.toSet()
        }
        val syncStatus = BankingHostsBlockerEngine.syncHostsBlocklistFile(
            context = appContext,
            extraRules = rules,
            includeAiDomains = cfg.isAiStudioWebBlockerEnabled
        )
        repository.securityPrefs.recordHostsSyncStats(
            domainCount = syncStatus.uniqueDomainCount,
            entryCount = syncStatus.hostEntryCount,
            syncedAtMillis = syncStatus.lastSyncedMillis
        )
        _hostsFilePath.value = syncStatus.filePath
        _hostsFilePreview.value = BankingHostsBlockerEngine.readHostsPreview(appContext)
        if (cfg.isProtectionActive || cfg.hasActiveTwoYearLock) {
            _isWatchdogScheduled.value = WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
            BlockerMonitorService.start(appContext)
        }
        if (showBanner) {
            _statusBanner.value =
                "24/7 Hosts synced: ${syncStatus.uniqueDomainCount} blocked domains (${syncStatus.hostEntryCount} 127.0.0.1 entries)."
        }
    }

    fun exploreBanksOnInternet(query: String, loadNextRegistryPage: Boolean = false) {
        if (_isExploringInternet.value) return
        viewModelScope.launch {
            _isExploringInternet.value = true
            val cleanQuery = query.trim()
            _internetExplorationStatus.value = if (cleanQuery.isBlank()) {
                "Exploring FDIC US banks & Wikidata global banking portals on the internet..."
            } else {
                "Exploring \"$cleanQuery\" portals on the internet (FDIC, Wikidata & HTTPS probe)..."
            }

            val fdicOffset = if (cleanQuery.isBlank() && loadNextRegistryPage) fdicNextPageOffset else 0
            val wikiOffset = if (cleanQuery.isBlank() && loadNextRegistryPage) wikidataNextPageOffset else 0

            val result = repository.exploreAndBlockBanksOnInternet(
                query = cleanQuery,
                fdicOffset = fdicOffset,
                wikidataOffset = wikiOffset
            )

            if (result.fdicTotalAvailable > 0) {
                _fdicRegistryTotalAvailable.value = result.fdicTotalAvailable
            }
            if (cleanQuery.isBlank() && loadNextRegistryPage && result.discoveredSites.isNotEmpty()) {
                fdicNextPageOffset += 500
                wikidataNextPageOffset += 250
            }

            val summaryMsg = if (result.discoveredSites.isNotEmpty()) {
                "Explored internet: ${result.discoveredSites.size} bank portal(s) locked in Forbidden Sites (FDIC: ${result.fdicFetchedCount}, Global: ${result.wikidataFetchedCount}, Probed: ${result.liveProbedCount})."
            } else if (!result.errorMessage.isNullOrBlank()) {
                "Internet check unavailable (${result.errorMessage}). Pre-indexed & pattern guard remain active."
            } else {
                "No additional bank portals found for \"$cleanQuery\"."
            }
            _internetExplorationStatus.value = summaryMsg
            _statusBanner.value = summaryMsg
            _isExploringInternet.value = false
        }
    }

    fun checkInputAndLaunchThirdPartyBrowser(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            openExternalBrowserHome()
            return
        }

        val looksLikeUrl = trimmed.contains("://") ||
            (!trimmed.contains(' ') && trimmed.contains('.'))
        val targetUrl = if (looksLikeUrl) {
            if (trimmed.contains("://")) trimmed else "https://$trimmed"
        } else {
            val encoded = try {
                URLEncoder.encode(trimmed, "UTF-8")
            } catch (_: Exception) {
                trimmed.replace(' ', '+')
            }
            "https://www.google.com/search?q=$encoded"
        }

        viewModelScope.launch {
            val cfg = repository.securityPrefs.getConfig()
            val forbiddenRules = repository.getAllForbiddenSiteRules()
            val rawBlockedRules = cfg.customBlockedUrls + cfg.learnedBankPortals + forbiddenRules
            val allBlockedRules = if (cfg.isAiStudioWebBlockerEnabled) {
                rawBlockedRules
            } else {
                rawBlockedRules.filterNot { rule ->
                    val rHost = WebBlockFilter.extractHostFromUrl(rule)
                    rHost.isNotBlank() && WebBlockFilter.isAiStudioOrGoogleResearchHost(rHost)
                }.toSet()
            }
            val host = WebBlockFilter.extractHostFromUrl(targetUrl)

            val isAiBlocked = cfg.isAiStudioWebBlockerEnabled && (
                WebBlockFilter.isForbiddenAiBuilderQueryText(trimmed) ||
                    WebBlockFilter.isAiStudioOrAiBuilderUrl(targetUrl) ||
                    WebBlockFilter.isAiStudioOrGoogleResearchHost(host)
                )

            var isBlocked = isAiBlocked || WebBlockFilter.isBlockedSearchInput(
                rawInput = trimmed,
                blockAiStudio = cfg.isAiStudioWebBlockerEnabled,
                blockOnlineAndPrepaidBanks = cfg.isOnlineBankingWebBlockerEnabled,
                customBlockedUrls = allBlockedRules,
                learnedHabitTerms = cfg.learnedHabitTerms
            ) || WebBlockFilter.isBlockedUrl(
                url = targetUrl,
                blockAiStudio = cfg.isAiStudioWebBlockerEnabled,
                blockOnlineAndPrepaidBanks = cfg.isOnlineBankingWebBlockerEnabled,
                customBlockedUrls = allBlockedRules,
                learnedHabitTerms = cfg.learnedHabitTerms
            )

            var probedInstitution: String? = null
            if (!isBlocked && cfg.isOnlineBankingWebBlockerEnabled && looksLikeUrl &&
                host.isNotBlank() && !WebBlockFilter.isSafeCommonHost(host)
            ) {
                val probed = repository.exploreAndBlockSingleUrlOnInternet(targetUrl)
                if (probed != null) {
                    isBlocked = true
                    probedInstitution = probed.institutionName
                }
            }

            if (isBlocked) {
                if (isAiBlocked) {
                    repository.incrementForbiddenSiteBlockedCount(targetUrl)
                    repository.logSecurityEvent(
                        eventType = VaultRepository.EVENT_GOOGLE_RESEARCH_BLOCKED,
                        title = "Blocked AI Studio / AI Builder: ${host.ifBlank { trimmed }}",
                        detail = "Blocked Google AI Studio or AI building app/website before Play Store browser launch ($targetUrl).",
                        packageName = host.ifBlank { trimmed }
                    )
                    _statusBanner.value = "Blocked AI Studio & AI Builder: \"$trimmed\"."
                    val shieldIntent = Intent(appContext, BlockedOverlayActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                        putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_PACKAGE, host.ifBlank { trimmed })
                        putExtra(
                            BlockedOverlayActivity.EXTRA_BLOCKED_APP_NAME,
                            "Blocked AI Studio & AI Builder (${host.ifBlank { trimmed }})"
                        )
                        putExtra(BlockedOverlayActivity.EXTRA_IS_WEB_SHIELD, true)
                    }
                    appContext.startActivity(shieldIntent)
                    return@launch
                }

                val isSearch = !looksLikeUrl || WebBlockFilter.isBlockedSearchQuery(targetUrl, cfg.learnedHabitTerms)
                val isChime = trimmed.contains("chime", ignoreCase = true) || host.contains("chime")
                val isBankPortal = !isSearch && (
                    probedInstitution != null ||
                        WebBlockFilter.isBankingLoginUrl(targetUrl) ||
                        WebBlockFilter.isOnlineBankingOrPrepaidHost(host) ||
                        WebBlockFilter.matchesLearnedHabitTerms(host, cfg.learnedHabitTerms)
                    )

                repository.incrementForbiddenSiteBlockedCount(targetUrl)
                if (isBankPortal) {
                    val learned = repository.learnAndBlockBankingPortal(
                        url = targetUrl,
                        habitTermHint = probedInstitution ?: trimmed,
                        habitCategory = if (isChime) HabitCategory.PREPAID_LOGIN else HabitCategory.WEB_PORTAL_LOGIN
                    )
                    if (learned == null) {
                        repository.recordBankingHabitAttempt(
                            targetLabel = probedInstitution ?: trimmed,
                            urlOrPortal = targetUrl,
                            habitCategory = if (isChime) HabitCategory.PREPAID_LOGIN else HabitCategory.WEB_PORTAL_LOGIN,
                            isSearchQuery = false
                        )
                    }
                } else {
                    repository.recordBankingHabitAttempt(
                        targetLabel = trimmed,
                        urlOrPortal = targetUrl,
                        habitCategory = if (isSearch) HabitCategory.SEARCH_HABIT else HabitCategory.WEB_PORTAL_LOGIN,
                        isSearchQuery = isSearch
                    )
                }

                _statusBanner.value = "Blocked & learned banking habit: \"${probedInstitution ?: trimmed}\" — blocked in listen!"
                val shieldIntent = Intent(appContext, BlockedOverlayActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_PACKAGE, host.ifBlank { trimmed })
                    putExtra(
                        BlockedOverlayActivity.EXTRA_BLOCKED_APP_NAME,
                        "Blocked Banking Portal (${probedInstitution ?: trimmed})"
                    )
                    putExtra(BlockedOverlayActivity.EXTRA_IS_WEB_SHIELD, true)
                }
                appContext.startActivity(shieldIntent)
                return@launch
            }

            val launched = SystemPermissionsHelper.launchThirdPartyBrowser(
                context = appContext,
                targetUrl = targetUrl,
                preferredPackage = cfg.preferredBrowserPackage
            )
            if (!launched) {
                _statusBanner.value = "No Play Store third-party browser APK found to open $targetUrl."
            }
        }
    }

    fun completeOnboardingSetup(
        masterPin: String,
        separateAppPin: String,
        includeChimeBanksAndYahoo: Boolean,
        enableOnlineBankingWebBlocker: Boolean = true
    ) {
        viewModelScope.launch {
            repository.ensureSeeded()
            if (!repository.securityPrefs.setDualPins(masterPin, separateAppPin)) {
                _statusBanner.value = "Separate In-App PIN cannot be the same as your Vault Master PIN."
                return@launch
            }
            repository.securityPrefs.startTwoYearCommitment(savingsGoalCents = 0L)
            repository.securityPrefs.setOnlineBankingWebBlockerEnabled(enableOnlineBankingWebBlocker)
            if (includeChimeBanksAndYahoo) {
                BankingAppCatalog.knownBankingApps.forEach { app ->
                    if (app.defaultBlocked) {
                        repository.setAppBlocked(app.packageName, app.displayName, true)
                    }
                }
            }
            repository.logSecurityEvent(
                eventType = VaultRepository.EVENT_LOCK_STARTED,
                title = "2-Year Bank & Self-Uninstall Lock Armed",
                detail = "Dual separate PINs armed for 2-year banking lock; VaultLock cannot uninstall itself and auto-locks per 2 years while app installs remain allowed."
            )
            BlockerMonitorService.start(appContext)
            refreshDeviceState()
        }
    }

    fun configureSeparateAppPinForUpgrade(separateAppPin: String): Boolean {
        val ok = repository.securityPrefs.setSeparateAppPin(separateAppPin)
        if (!ok) {
            _separatePinSetupError.value =
                "Separate In-App PIN cannot match your Vault Master PIN. Enter a different 6-digit PIN."
            return false
        }
        _separatePinSetupError.value = null
        _statusBanner.value = "Separate In-App PIN configured."
        return true
    }

    fun clearSeparatePinSetupError() {
        _separatePinSetupError.value = null
    }

    fun requestAdminAction(action: PendingAdminAction) {
        val config = repository.securityPrefs.getConfig()
        val dateStr = if (config.lockEndMillis > 0L) {
            SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(config.lockEndMillis))
        } else {
            "2-year cycle completion"
        }

        if (action is PendingAdminAction.StartNextTwoYearPinCycle && !config.isTwoYearTermComplete) {
            _statusBanner.value =
                "PIN rotation is locked until your 2-year unit completes on $dateStr."
            return
        }

        if (config.isUnlockForbiddenInTwoYearUnit && action.isSealedDuringTwoYearUnit) {
            _statusBanner.value =
                "Blocked in 2-year lock unit (until $dateStr): unlocking banking apps and uninstalling VaultLock are blocked (auto-locks per 2 years)."
            return
        }

        _pinError.value = null
        _pendingAction.value = action
    }

    fun dismissPinChallenge() {
        _pinError.value = null
        _pendingAction.value = null
    }

    fun submitAdminPin(pin: String) {
        val action = _pendingAction.value ?: return
        val result = if (action.requiresMasterPin) {
            repository.securityPrefs.verifyAdminPin(pin, consumeOneTimePin = false)
        } else {
            repository.securityPrefs.verifySeparateAppPin(pin)
        }
        when (result) {
            SecurityPrefs.PinCheckResult.Success -> {
                _pinError.value = null
                _pendingAction.value = null
                executeAuthorizedAction(action)
            }
            SecurityPrefs.PinCheckResult.SamePinRejected -> {
                _pinError.value =
                    "Use your Separate In-App PIN here — Vault Master PIN cannot be used for in-app actions."
            }
            SecurityPrefs.PinCheckResult.OneTimePinAlreadyConsumed -> {
                _pinError.value =
                    "Unlocking is blocked for this 2-year unit."
            }
            is SecurityPrefs.PinCheckResult.Invalid -> {
                _pinError.value =
                    "Incorrect PIN (${result.remainingBeforeLockout} tries left before cooldown)."
            }
            is SecurityPrefs.PinCheckResult.LockedOut -> {
                _pinError.value =
                    "Security lockout active. Try again in ${result.remainingSeconds} seconds."
            }
        }
    }

    private fun executeAuthorizedAction(action: PendingAdminAction) {
        viewModelScope.launch {
            val config = repository.securityPrefs.getConfig()
            if (config.isUnlockForbiddenInTwoYearUnit && action.isSealedDuringTwoYearUnit) {
                _statusBanner.value =
                    "Blocked: unlocking banking apps and uninstalling VaultLock are locked during the 2-year lock unit (auto-locks per 2 years)."
                return@launch
            }

            when (action) {
                is PendingAdminAction.ToggleAppBlock -> {
                    repository.setAppBlocked(
                        action.packageName,
                        action.displayName,
                        action.targetBlocked
                    )
                    _statusBanner.value = if (action.targetBlocked) {
                        "${action.displayName} is now locked."
                    } else {
                        "${action.displayName} unlocked after 2-year completion."
                    }
                }

                is PendingAdminAction.AddCustomApp -> {
                    repository.addCustomBlockedApp(
                        action.packageName,
                        action.displayName,
                        action.category
                    )
                    _statusBanner.value = "Added ${action.displayName} to active blocklist."
                }

                is PendingAdminAction.RemoveCustomApp -> {
                    repository.removeCustomBlockedApp(action.app)
                    _statusBanner.value = "Removed ${action.app.displayName}."
                }

                is PendingAdminAction.SetProtectionActive -> {
                    if (!repository.securityPrefs.setProtectionActive(action.active)) {
                        _statusBanner.value = "VaultLock APK cannot be made inactive during the 2-year term."
                        return@launch
                    }
                    if (action.active) {
                        BlockerMonitorService.start(appContext)
                        repository.logSecurityEvent(
                            eventType = VaultRepository.EVENT_LOCK_STARTED,
                            title = "Blocker Shield Active",
                            detail = "Real-time Chime, banking & Yahoo Mail monitoring reinforced."
                        )
                        _statusBanner.value = "VaultLock Shield is active."
                    } else {
                        BlockerMonitorService.stop(appContext)
                        repository.logSecurityEvent(
                            eventType = VaultRepository.EVENT_ADMIN_OVERRIDE,
                            title = "Blocker Shield Paused Post-Term",
                            detail = "Protection paused after 2-year lock completion."
                        )
                        _statusBanner.value = "Protection paused after 2-year completion."
                    }
                }

                is PendingAdminAction.SetTamperGuard -> {
                    if (!repository.securityPrefs.setTamperGuardEnabled(action.enabled)) {
                        _statusBanner.value =
                            "Self-uninstall & Tamper Guard cannot be disabled during the 2-year lock."
                        return@launch
                    }
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_RULE_ENABLED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "Self-Uninstall & Tamper Guard Enabled" else "Self-Uninstall Guard Paused Post-Term",
                        detail = "Self-uninstall & Settings tamper protection updated (auto-locks per 2 years)."
                    )
                    _statusBanner.value = if (action.enabled) {
                        "Self-uninstall & Tamper Guard enabled."
                    } else {
                        "Self-uninstall Guard paused post-term."
                    }
                }

                is PendingAdminAction.SetInstallBlocker -> {
                    repository.securityPrefs.setInstallBlockerEnabled(action.enabled)
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_RULE_ENABLED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "Manual Scan Bank Auto-Lock Enabled" else "Manual Scan Bank Auto-Lock Disabled",
                        detail = "App installations remain allowed on your phone at all times."
                    )
                    _statusBanner.value = if (action.enabled) {
                        "Manual scan bank auto-lock enabled (new installs stay allowed)."
                    } else {
                        "Manual scan bank auto-lock disabled."
                    }
                }

                is PendingAdminAction.SetAiStudioWebBlocker -> {
                    if (!repository.securityPrefs.setAiStudioWebBlockerEnabled(action.enabled)) {
                        _statusBanner.value = "AI Studio & AI Builder Blocker cannot be disabled during the 2-year term."
                        return@launch
                    }
                    syncAllBankingHostsInternal(showBanner = false)
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_RULE_ENABLED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "AI Studio & AI Builder Blocker Enabled" else "AI Studio & AI Builder Blocker Disabled Post-Term",
                        detail = "Blocking for Google AI Studio, Play Store AI building apps, and AI building websites updated across DNS-Only VPN, hosts & Link Guard."
                    )
                    _statusBanner.value = if (action.enabled) {
                        "Google AI Studio, AI building apps & AI websites locked across VPN DNS, hosts & browsers."
                    } else {
                        "AI Studio & AI Builder Blocker disabled post-term."
                    }
                }

                is PendingAdminAction.SetOnlineBankingWebBlocker -> {
                    if (!repository.securityPrefs.setOnlineBankingWebBlockerEnabled(action.enabled)) {
                        _statusBanner.value = "Online banking web blocker cannot be disabled during the 2-year term."
                        return@launch
                    }
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_RULE_ENABLED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "Online & Prepaid Banking Web Blocker Enabled" else "Online & Prepaid Banking Web Blocker Disabled",
                        detail = "Zero-slowdown DNS-only VPN, 24/7 127.0.0.1 hosts & Link Guard rules updated for online & prepaid banks."
                    )
                    _statusBanner.value = if (action.enabled) {
                        "Online banking, bank institutions & prepaid bank URLs blocked via DNS VPN & Play Store browsers."
                    } else {
                        "Online & prepaid banking web blocker disabled post-term."
                    }
                }

                is PendingAdminAction.SetVpnDnsBlocker -> {
                    if (!repository.securityPrefs.setVpnDnsBlockerEnabled(action.enabled)) {
                        _statusBanner.value = "Banking DNS VPN shield cannot be disabled during the 2-year term."
                        return@launch
                    }
                    if (action.enabled) {
                        BankingDnsVpnService.start(appContext)
                    } else {
                        BankingDnsVpnService.stop(appContext)
                    }
                    _isVpnDnsRunning.value = BankingDnsVpnService.isRunning
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_RULE_ENABLED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "Zero-Slowdown Banking DNS VPN Enabled" else "Banking DNS VPN Paused Post-Term",
                        detail = "DNS-only /32 split-tunnel keeps mobile data and Wi-Fi at full native speed while resolving blocked bank domains to 127.0.0.1."
                    )
                    _statusBanner.value = if (action.enabled) {
                        "Zero-slowdown Banking DNS VPN enabled."
                    } else {
                        "Banking DNS VPN paused post-term."
                    }
                }

                is PendingAdminAction.SetAutoRelockEveryTwoYears -> {
                    if (!repository.securityPrefs.setAutoRelockEveryTwoYears(action.enabled)) {
                        _statusBanner.value = "2-year auto-relock cannot be disabled during an active 2-year term."
                        return@launch
                    }
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_LOCK_STARTED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "Per-2-Year Auto-Lock Enabled" else "Per-2-Year Auto-Lock Disabled",
                        detail = "Recurring 2-year self-lock setting updated."
                    )
                    _statusBanner.value = if (action.enabled) {
                        "VaultLock will auto-lock itself every 2 years."
                    } else {
                        "Per-2-year auto-relock disabled post-term."
                    }
                }

                PendingAdminAction.ExtendLockTwoYears -> {
                    repository.securityPrefs.extendLockByTwoYears()
                    BlockerMonitorService.start(appContext)
                    repository.logSecurityEvent(
                        eventType = VaultRepository.EVENT_LOCK_STARTED,
                        title = "Extended 2-Year Lock",
                        detail = "Lock period extended by 2 additional years using Separate In-App PIN."
                    )
                    _statusBanner.value = "Lock extended by 2 years."
                }

                PendingAdminAction.DeactivateDeviceAdmin -> {
                    if (config.hasActiveTwoYearLock || config.isUnlockForbiddenInTwoYearUnit) {
                        _statusBanner.value =
                            "VaultLock cannot be uninstalled or have Device Admin deactivated during the 2-year lock."
                        return@launch
                    }
                    SystemPermissionsHelper.deactivateDeviceAdmin(appContext)
                    repository.logSecurityEvent(
                        eventType = VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = "Device Admin Deactivated Post-Term",
                        detail = "Device Administrator deactivated after 2-year lock term completion."
                    )
                    refreshDeviceState()
                    _statusBanner.value = "Device Admin deactivated post-term."
                }

                PendingAdminAction.StartNextTwoYearPinCycle -> {
                    _showNewCyclePinDialog.value = true
                }

                is PendingAdminAction.AddCustomBlockedLink -> {
                    val learned = repository.learnAndBlockBankingPortal(
                        url = action.url,
                        habitCategory = HabitCategory.WEB_PORTAL_LOGIN
                    ) ?: repository.securityPrefs.addCustomBlockedUrl(action.url)
                    if (learned != null) {
                        _statusBanner.value = "Learned and permanently locked portal: $learned. Next login attempt will be blocked!"
                    } else {
                        _statusBanner.value = "Enter a valid website host or URL (e.g., https://app.chime.com/login)."
                    }
                }
            }
        }
    }

    fun completeNewTwoYearCyclePin(newMasterPin: String, newSeparateAppPin: String): Boolean {
        if (newMasterPin == newSeparateAppPin) {
            return false
        }
        viewModelScope.launch {
            if (!repository.securityPrefs.startNextTwoYearPinCycle(newMasterPin, newSeparateAppPin)) {
                _statusBanner.value = "Master PIN and Separate In-App PIN cannot be identical."
                return@launch
            }
            BlockerMonitorService.start(appContext)
            repository.logSecurityEvent(
                eventType = VaultRepository.EVENT_PIN_CHANGED,
                title = "New 2-Year Dual PINs Armed",
                detail = "Fresh 2-year Vault Master PIN and Separate In-App PIN initialized."
            )
            _showNewCyclePinDialog.value = false
            _statusBanner.value = "New 2-year Master & Separate In-App PINs armed."
        }
        return true
    }

    fun dismissNewCyclePinDialog() {
        _showNewCyclePinDialog.value = false
    }

    fun grantPermissionSetupGrace(target: PermissionSetupTarget) {
        val alreadyGranted = when (target) {
            PermissionSetupTarget.USAGE_ACCESS -> SystemPermissionsHelper.hasUsageStatsPermission(appContext)
            PermissionSetupTarget.OVERLAY -> SystemPermissionsHelper.hasOverlayPermission(appContext)
            PermissionSetupTarget.DEVICE_ADMIN -> SystemPermissionsHelper.isDeviceAdminActive(appContext)
        }
        if (!alreadyGranted) {
            repository.securityPrefs.grantPermissionSetupGrace(
                target = target,
                durationMillis = 45_000L
            )
        }
    }

    fun grantSettingsGraceBeforePermissionLaunch() {
        val state = uiState.value
        if (state.systemStatus.readinessCount < 4) {
            repository.securityPrefs.grantSettingsGraceWindow(
                durationMillis = 45_000L,
                forceOnboardingSetup = true
            )
        }
    }

    fun grantSoftwareUpdateGraceBeforeLaunch() {
        repository.securityPrefs.grantSoftwareUpdateGraceWindow()
    }

    fun grantBluetoothGraceBeforeLaunch() {
        repository.securityPrefs.grantBluetoothGraceWindow()
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    private data class InternetExplorerSnapshot(
        val forbiddenSites: List<ForbiddenSiteEntity>,
        val isExploringInternet: Boolean,
        val internetExplorationStatus: String?,
        val fdicRegistryTotalAvailable: Int
    )

    private data class HostsDaemonSnapshot(
        val isWatchdogScheduled: Boolean,
        val isMonitorServiceRunning: Boolean,
        val isVpnDnsRunning: Boolean,
        val hostsFilePreview: String,
        val hostsFilePath: String
    )

    private data class BrowserSnapshot(
        val browsers: List<InstalledBrowserApp>,
        val linkGuardActive: Boolean,
        val nowMillis: Long,
        val hostsDaemon: HostsDaemonSnapshot
    )

    private data class DeviceSnapshot(
        val systemStatus: SystemProtectionStatus,
        val installedSet: Set<String>,
        val installedList: List<InstalledDeviceApp>,
        val installedBrowsers: List<InstalledBrowserApp>,
        val isDefaultLinkGuardActive: Boolean,
        val nowMillis: Long,
        val hostsDaemon: HostsDaemonSnapshot
    )

    private data class VaultDataSnapshot(
        val config: VaultSecurityConfig,
        val blockedApps: List<BlockedAppEntity>,
        val deposits: List<SavingsDepositEntity>,
        val totalSavedCents: Long,
        val totalBlockedAttempts: Int,
        val securityEvents: List<SecurityEventEntity>
    )
}
