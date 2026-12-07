package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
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
import com.example.data.catalog.CodeStoreStatus
import com.example.data.catalog.CodeVaultIntegrityReport
import com.example.data.catalog.DomainListRegistry
import com.example.data.catalog.DomainRegistryStats
import com.example.data.catalog.EmbeddedCodeCatalog
import com.example.data.catalog.EmbeddedCodeInventory
import com.example.data.catalog.InstalledBrowserApp
import com.example.data.catalog.InstalledDeviceApp
import com.example.data.catalog.PersistentCodeStoreManager
import com.example.data.db.BlockedAppEntity
import com.example.data.db.ForbiddenSiteEntity
import com.example.data.db.SavingsDepositEntity
import com.example.data.db.SecurityEventEntity
import com.example.data.remote.CloudSyncUiState
import com.example.data.remote.VaultCloudRepository
import com.example.data.repository.VaultRepository
import com.example.security.DeviceTelemetryInfo
import com.example.security.LocationTelemetryHelper
import com.example.security.NetworkSpeedMonitor
import com.example.security.NetworkSpeedSnapshot
import com.example.security.PermissionSetupTarget
import com.example.security.SecurityPrefs
import com.example.security.SystemPermissionsHelper
import com.example.security.SystemProtectionStatus
import com.example.security.VaultSecurityConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface PendingAdminAction {
    val promptTitle: String
    val promptSubtitle: String
    val isSealedDuringThreeMonthUnit: Boolean
    val requiresMasterPin: Boolean
        get() = false

    data class ToggleAppBlock(
        val packageName: String,
        val displayName: String,
        val targetBlocked: Boolean
    ) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = !targetBlocked
        override val promptTitle: String =
            if (targetBlocked) "Lock $displayName" else "Unlock $displayName"
        override val promptSubtitle: String =
            if (targetBlocked) {
                "Enter your Separate In-App PIN (not your Vault Master PIN) to lock $displayName."
            } else {
                "Enter your Separate In-App PIN to unblock $displayName after the 3-month lock completes."
            }
    }

    data class AddCustomApp(
        val packageName: String,
        val displayName: String,
        val category: String
    ) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = false
        override val promptTitle: String = "Add $displayName to VaultLock"
        override val promptSubtitle: String =
            "Enter your Separate In-App PIN (must differ from Master PIN) to lock this app."
    }

    data class AddCustomBlockedLink(
        val url: String
    ) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = false
        override val promptTitle: String = "Block Web Login Link"
        override val promptSubtitle: String =
            "Enter your Separate In-App PIN to lock this banking or login link for the 3-month unit."
    }

    data class RemoveCustomApp(val app: BlockedAppEntity) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = true
        override val promptTitle: String = "Remove ${app.displayName}"
        override val promptSubtitle: String =
            "Removing a blocked app is sealed until your 3-month lock completes."
    }

    data class SetProtectionActive(val active: Boolean) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = !active
        override val promptTitle: String =
            if (active) "Keep Blocker Shield Active" else "Inactivate VaultLock APK"
        override val promptSubtitle: String =
            if (active) {
                "Enter your Separate In-App PIN to reinforce real-time Chime, bank & Yahoo Mail protection."
            } else {
                "Making the VaultLock APK inactive is not allowed during the 3-month lock unit."
            }
    }

    data class SetTamperGuard(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Enable Self-Uninstall & Tamper Guard" else "Disable Self-Uninstall Guard"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN to lock VaultLock against uninstalling itself or force-stopping."
            } else {
                "Disabling Self-Uninstall & Tamper Guard is blocked during the 3-month lock unit (auto-locks per 3 months)."
            }
    }

    data class SetInstallBlocker(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = false
        override val promptTitle: String =
            if (enabled) "Enable Manual Scan Auto-Lock" else "Disable Manual Scan Auto-Lock"
        override val promptSubtitle: String =
            "Enter your Separate In-App PIN to update manual bank scan auto-locking (app installs are always allowed)."
    }

    data class SetAiStudioWebBlocker(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Block AI Studio & AI Builders" else "Allow AI Studio & AI Builders"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN to block Google AI Studio (aistudio.google.com), Play Store AI building apps & AI building websites across DNS-Only VPN, 127.0.0.1 hosts, Link Guard & external browsers."
            } else {
                "Disabling the AI Studio & AI Builder Blocker is sealed until the 3-month lock unit completes."
            }
    }

    data class SetOnlineBankingWebBlocker(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Block Online & Prepaid Banking Web" else "Allow Online Banking Web"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN to block online banking, bank institutions & prepaid bank URLs via DNS-only VPN, hosts blocklist & Link Guard."
            } else {
                "Disabling the Online & Prepaid Banking Web Blocker is not allowed during the 3-month unit."
            }
    }

    data class SetVpnDnsBlocker(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Enable Zero-Slowdown Banking DNS VPN" else "Disable Banking DNS VPN"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN to enforce DNS-only banking blocking (mobile data & Wi-Fi bypass at native speed)."
            } else {
                "Disabling the Banking DNS VPN shield is not allowed during the 3-month lock unit."
            }
    }

    data class SetAutoRelockEveryThreeMonths(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Enable Auto-Lock Per 3 Months" else "Disable Auto-Lock Per 3 Months"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN so VaultLock automatically re-locks every 3 months."
            } else {
                "Disabling 3-month auto-relock is not allowed during the 3-month unit."
            }
    }

    data object ExtendLockThreeMonths : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = false
        override val promptTitle: String = "Extend 3-Month Commitment"
        override val promptSubtitle: String =
            "Enter your Separate In-App PIN to lock in an additional 3 months."
    }

    data class SetCalAbleGovSavingsBlocker(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Block CalABLE & Gov Savings (3-Month Unit)" else "Allow CalABLE & Gov Savings"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN to lock CalABLE & government ABLE savings apps and websites on a recurring 3-month unit."
            } else {
                "Disabling CalABLE & Gov Savings blocking is sealed until the active 3-month lock unit completes."
            }
    }

    data class SetAutoRelockCalAbleThreeMonths(val enabled: Boolean) : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = !enabled
        override val promptTitle: String =
            if (enabled) "Enable Auto-Lock CalABLE Per 3 Months" else "Disable 3-Month CalABLE Auto-Lock"
        override val promptSubtitle: String =
            if (enabled) {
                "Enter your Separate In-App PIN so CalABLE & government savings accounts auto-relock every 3 months."
            } else {
                "Disabling 3-month CalABLE auto-relock is sealed during the active 3-month unit."
            }
    }

    data object ExtendCalAbleLockThreeMonths : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = false
        override val promptTitle: String = "Extend CalABLE Lock +3 Months"
        override val promptSubtitle: String =
            "Enter your Separate In-App PIN to add 3 months to your CalABLE & government savings account lock."
    }

    data object DeactivateDeviceAdmin : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = true
        override val promptTitle: String = "Uninstall / Remove VaultLock"
        override val promptSubtitle: String =
            "Uninstalling VaultLock or deactivating Device Admin is blocked during the 3-month lock unit (auto-locks per 3 months)."
    }

    data object StartNextThreeMonthPinCycle : PendingAdminAction {
        override val isSealedDuringThreeMonthUnit: Boolean = false
        override val requiresMasterPin: Boolean = true
        override val promptTitle: String = "Verify Completed 3-Month Master PIN"
        override val promptSubtitle: String =
            "Enter your Vault Master PIN to configure a fresh 3-month Master PIN and Separate In-App PIN."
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
    val hostsFileSha256: String = "",
    val embeddedCodeInventory: EmbeddedCodeInventory = EmbeddedCodeInventory(),
    val codeStoreStatus: CodeStoreStatus = CodeStoreStatus(),
    val codeVaultIntegrity: CodeVaultIntegrityReport = CodeVaultIntegrityReport(),
    val domainRegistryStats: DomainRegistryStats = DomainRegistryStats(),
    val deviceTelemetry: DeviceTelemetryInfo = DeviceTelemetryInfo(),
    val networkSpeedSnapshot: NetworkSpeedSnapshot = NetworkSpeedSnapshot(),
    val isRunningSpeedProbe: Boolean = false,
    val nowMillis: Long = System.currentTimeMillis()
)

class VaultViewModel(
    private val appContext: Context,
    private val repository: VaultRepository,
    private val cloudRepository: VaultCloudRepository? = null,
    private val authenticatedUserId: String = ""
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

    private val _cloudSyncState = MutableStateFlow<CloudSyncUiState>(CloudSyncUiState.Loading)
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private var cloudObserverJob: Job? = null
    private var uiNetworkCallback: ConnectivityManager.NetworkCallback? = null

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun detachCloudListeners() {
        cloudObserverJob?.cancel()
        cloudObserverJob = null
    }

    override fun onCleared() {
        super.onCleared()
        detachCloudListeners()
        uiNetworkCallback?.let { cb ->
            runCatching {
                val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                cm?.unregisterNetworkCallback(cb)
            }
            uiNetworkCallback = null
        }
    }

    private val _isWatchdogScheduled = MutableStateFlow(WatchdogScheduler.is24x7WatchdogScheduled(appContext))
    private val _isMonitorServiceRunning = MutableStateFlow(BlockerMonitorService.isRunning)
    private val _isVpnDnsRunning = MutableStateFlow(BankingDnsVpnService.isRunning)
    private val _hostsFilePreview = MutableStateFlow("")
    private val _hostsFilePath = MutableStateFlow(BankingHostsBlockerEngine.getHostsFile(appContext).absolutePath)
    private val _hostsFileSha256 = MutableStateFlow("")
    private val _embeddedCodeInventory = MutableStateFlow(EmbeddedCodeCatalog.loadInventory(appContext))
    private val _deviceTelemetry = MutableStateFlow(LocationTelemetryHelper.getTelemetry(appContext))
    private val _networkSpeedSnapshot = MutableStateFlow(
        NetworkSpeedMonitor.inspectPhysicalNetworkAndVpnBypass(appContext)
    )
    private val _isRunningSpeedProbe = MutableStateFlow(false)

    private val telemetryAndSpeedFlow = combine(
        _deviceTelemetry,
        _networkSpeedSnapshot,
        _isRunningSpeedProbe
    ) { telemetry, speedSnap, runningProbe ->
        TelemetryAndSpeedSnapshot(telemetry, speedSnap, runningProbe)
    }

    private val hostsDaemonSnapshotFlow = combine(
        _isWatchdogScheduled,
        _isMonitorServiceRunning,
        _isVpnDnsRunning,
        _hostsFilePreview,
        _hostsFilePath,
        _hostsFileSha256
    ) { values ->
        HostsDaemonSnapshot(
            isWatchdogScheduled = values[0] as Boolean,
            isMonitorServiceRunning = values[1] as Boolean,
            isVpnDnsRunning = values[2] as Boolean,
            hostsFilePreview = values[3] as String,
            hostsFilePath = values[4] as String,
            hostsFileSha256 = values[5] as String
        )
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

    private val _codeStoreStatus = MutableStateFlow(PersistentCodeStoreManager.getStatus(appContext))
    private val _codeVaultIntegrity = MutableStateFlow(CodeVaultIntegrityReport())
    private val _domainRegistryStats = MutableStateFlow(DomainListRegistry.getRegistryStats())

    private val codeInventoryFlow = combine(
        _embeddedCodeInventory,
        _codeStoreStatus,
        _codeVaultIntegrity,
        _domainRegistryStats
    ) { inv, store, integrity, regStats ->
        CodeInventorySnapshot(inv, store, integrity, regStats)
    }

    val uiState: StateFlow<VaultUiState> = combine(
        vaultDataFlow,
        deviceSnapshotFlow,
        internetExplorerSnapshotFlow,
        codeInventoryFlow,
        telemetryAndSpeedFlow
    ) { data, dev, explorer, codeSnap, telSpeed ->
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
            hostsFileSha256 = dev.hostsDaemon.hostsFileSha256,
            embeddedCodeInventory = codeSnap.inventory,
            codeStoreStatus = codeSnap.storeStatus,
            codeVaultIntegrity = codeSnap.integrity,
            domainRegistryStats = codeSnap.domainRegistryStats,
            deviceTelemetry = telSpeed.telemetry,
            networkSpeedSnapshot = telSpeed.speedSnapshot,
            isRunningSpeedProbe = telSpeed.isRunningSpeedProbe,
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
        registerUiNetworkCallback()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.ensureSeeded()
                repository.securityPrefs.ensureThreeMonthCalAbleCycleInitializedIfArmed()
                val cfg = repository.securityPrefs.getConfig()
                val hasAnyActiveLock = cfg.hasActiveThreeMonthLock || cfg.hasActiveCalAbleThreeMonthLock
                if (hasAnyActiveLock && !cfg.isProtectionActive) {
                    repository.securityPrefs.setProtectionActive(true)
                }
                if (repository.securityPrefs.getConfig().isProtectionActive || hasAnyActiveLock) {
                    try {
                        WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
                        BlockerMonitorService.start(appContext)
                        if (cfg.isVpnDnsBlockerEnabled && BankingDnsVpnService.isPrepared(appContext)) {
                            BankingDnsVpnService.start(appContext)
                        }
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        // Ignore OS background start restrictions or test teardown states
                    }
                }
                if (!BankingHostsBlockerEngine.getHostsFile(appContext).exists()) {
                    syncAllBankingHostsInternal(showBanner = false)
                } else {
                    _hostsFilePreview.value = BankingHostsBlockerEngine.readHostsPreview(appContext)
                }
            }
            refreshDeviceState()
            launch(Dispatchers.IO) {
                DomainListRegistry.ensureLoaded(appContext)
                _domainRegistryStats.value = DomainListRegistry.getRegistryStats()
                val inventory = _embeddedCodeInventory.value
                val currentStore = PersistentCodeStoreManager.getStatus(appContext)
                val syncedStore = if (inventory.totalFiles > 0 && currentStore.fileCount < inventory.totalFiles) {
                    PersistentCodeStoreManager.syncAllAssetsTo2_5GbStore(appContext)
                } else {
                    currentStore
                }
                _codeStoreStatus.value = syncedStore
                _codeVaultIntegrity.value = PersistentCodeStoreManager.verifyStoredFilesAgainstCatalog(appContext, inventory)
                _domainRegistryStats.value = DomainListRegistry.getRegistryStats()
            }
            launch(Dispatchers.IO) {
                val initialSync = repository.syncBanksFromInternetIfNeeded()
                if (initialSync != null && initialSync.discoveredSites.isNotEmpty()) {
                    if (initialSync.fdicTotalAvailable > 0) {
                        _fdicRegistryTotalAvailable.value = initialSync.fdicTotalAvailable
                    }
                    fdicNextPageOffset = 150
                    wikidataNextPageOffset = 100
                    _internetExplorationStatus.value =
                        "Live internet sync added ${initialSync.discoveredSites.size} verified banks (FDIC & Wikidata)."
                    syncAllBankingHostsInternal(showBanner = false)
                }
            }
            if (cloudRepository != null && authenticatedUserId.isNotBlank()) {
                startCloudSyncEngine(cloudRepository)
            } else {
                _cloudSyncState.value = CloudSyncUiState.Synced(
                    message = "Local device vault active (sign in with Google to sync)."
                )
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            var lastHeavyCheckMs = 0L
            while (true) {
                val now = System.currentTimeMillis()
                _nowMillis.value = now

                if (now - lastHeavyCheckMs >= 5_000L) {
                    lastHeavyCheckMs = now
                    repository.securityPrefs.ensureThreeMonthCalAbleCycleInitializedIfArmed(now)
                    val rolledCycle = repository.securityPrefs.checkAndRolloverThreeMonthCycleIfNeeded(now)
                    if (rolledCycle != null) {
                        repository.logSecurityEvent(
                            eventType = VaultRepository.EVENT_LOCK_STARTED,
                            title = "Auto-Locked for 3-Month Cycle #$rolledCycle",
                            detail = "VaultLock automatically re-locked itself for the next 3-month term."
                        )
                        WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
                        BlockerMonitorService.start(appContext)
                    }
                    val rolledCalAbleCycle = repository.securityPrefs.checkAndRolloverCalAbleThreeMonthCycleIfNeeded(now)
                    if (rolledCalAbleCycle != null) {
                        repository.logSecurityEvent(
                            eventType = VaultRepository.EVENT_LOCK_STARTED,
                            title = "Auto-Locked CalABLE 3-Month Cycle #$rolledCalAbleCycle",
                            detail = "VaultLock automatically re-locked CalABLE & Government Savings for the next 3-month unit."
                        )
                        WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
                        BlockerMonitorService.start(appContext)
                    }
                    val cfg = repository.securityPrefs.getConfig()
                    val hasAnyActiveLock = cfg.hasActiveThreeMonthLock || cfg.hasActiveCalAbleThreeMonthLock
                    if (hasAnyActiveLock && !BlockerMonitorService.isRunning) {
                        WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
                        BlockerMonitorService.start(appContext)
                    }
                    if (hasAnyActiveLock &&
                        cfg.isVpnDnsBlockerEnabled &&
                        BankingDnsVpnService.isPrepared(appContext) &&
                        !BankingDnsVpnService.isRunning
                    ) {
                        BankingDnsVpnService.start(appContext)
                    }
                    _isMonitorServiceRunning.value = BlockerMonitorService.isRunning
                    _isWatchdogScheduled.value = WatchdogScheduler.is24x7WatchdogScheduled(appContext)
                    _isVpnDnsRunning.value = BankingDnsVpnService.isRunning
                    _networkSpeedSnapshot.value = NetworkSpeedMonitor.inspectPhysicalNetworkAndVpnBypass(
                        context = appContext,
                        previousProbe = _networkSpeedSnapshot.value.lastLiveProbe
                    )
                } else {
                    _isMonitorServiceRunning.value = BlockerMonitorService.isRunning
                    _isVpnDnsRunning.value = BankingDnsVpnService.isRunning
                }

                delay(1_000L)
            }
        }
    }

    private fun registerUiNetworkCallback() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = refreshNetworkSpeedAsync()
            override fun onLost(network: Network) = refreshNetworkSpeedAsync()
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = refreshNetworkSpeedAsync()
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (!networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    refreshNetworkSpeedAsync()
                }
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(cb)
            uiNetworkCallback = cb
        }
    }

    private fun refreshNetworkSpeedAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            _networkSpeedSnapshot.value = NetworkSpeedMonitor.inspectPhysicalNetworkAndVpnBypass(
                context = appContext,
                previousProbe = _networkSpeedSnapshot.value.lastLiveProbe
            )
        }
    }

    fun refreshDeviceState() {
        _systemStatus.value = SystemPermissionsHelper.getStatus(appContext)
        _isDefaultLinkGuardActive.value = SystemPermissionsHelper.isDefaultLinkGuard(appContext)
        _isMonitorServiceRunning.value = BlockerMonitorService.isRunning
        _isWatchdogScheduled.value = WatchdogScheduler.is24x7WatchdogScheduled(appContext)
        _isVpnDnsRunning.value = BankingDnsVpnService.isRunning
        _deviceTelemetry.value = LocationTelemetryHelper.getTelemetry(appContext)
        _networkSpeedSnapshot.value = NetworkSpeedMonitor.inspectPhysicalNetworkAndVpnBypass(
            context = appContext,
            previousProbe = _networkSpeedSnapshot.value.lastLiveProbe
        )
        val config = repository.securityPrefs.getConfig()
        val hasAnyActiveLock = config.hasActiveThreeMonthLock || config.hasActiveCalAbleThreeMonthLock
        if (hasAnyActiveLock && !config.isProtectionActive) {
            repository.securityPrefs.setProtectionActive(true)
        }
        if ((config.isProtectionActive || hasAnyActiveLock) && !BlockerMonitorService.isRunning) {
            WatchdogScheduler.ensure24x7WatchdogScheduled(appContext)
            BlockerMonitorService.start(appContext)
        }
        if ((config.isProtectionActive || hasAnyActiveLock) &&
            config.isVpnDnsBlockerEnabled &&
            BankingDnsVpnService.isPrepared(appContext) &&
            !BankingDnsVpnService.isRunning
        ) {
            BankingDnsVpnService.start(appContext)
            _isVpnDnsRunning.value = BankingDnsVpnService.isRunning
        }
        viewModelScope.launch(Dispatchers.IO) {
            val (installedSet, installedList) = repository.scanInstalledApps()
            val browsers = repository.scanInstalledBrowsers()
            _installedPackageNames.value = installedSet
            _installedDeviceApps.value = installedList
            _installedBrowsers.value = browsers
            val cfg = repository.securityPrefs.getConfig()
            if (cfg.isInstallBlockerEnabled) {
                repository.autoDiscoverAndLockInstalledBanksAndMail(
                    installedLaunchers = installedList,
                    learnedHabitTerms = cfg.learnedHabitTerms,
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
                "VaultLock cannot be uninstalled during your locked 3-month term (auto-locks per 3 months)."
            viewModelScope.launch {
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_TAMPER_ATTEMPT,
                    title = "Blocked Self-Uninstall Attempt",
                    detail = "Blocked attempt to uninstall VaultLock itself during the active 3-month lock term.",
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
            val cleanNote = note.trim().ifBlank { "Month $monthNumber savings deposit" }.take(300)
            val safeMonth = monthNumber.coerceIn(1, 3)
            val nowMs = System.currentTimeMillis()
            repository.addSavingsDeposit(
                amountCents = amountCents,
                note = cleanNote,
                monthNumber = safeMonth
            )
            cloudRepository?.upsertSavingsDeposit(
                SavingsDepositEntity(
                    amountCents = amountCents,
                    note = cleanNote,
                    monthNumber = safeMonth,
                    createdAt = nowMs
                )
            )?.onFailure { err ->
                _statusBanner.value = "Saved locally; cloud sync pending: ${err.localizedMessage}"
            }
            _statusBanner.value = "Logged $${VaultRepository.formatCents(amountCents)} for Month $safeMonth."
        }
    }

    fun deleteSavingsDeposit(id: Long) {
        viewModelScope.launch {
            val existing = repository.deposits.first().firstOrNull { it.id == id }
            repository.deleteSavingsDeposit(id)
            if (existing != null) {
                cloudRepository?.deleteSavingsDeposit(existing)
            }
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
                    "Zero-slowdown 24/7 Banking DNS VPN active (5G IPv6 & dual-stack split-tunnel • full cellular & Wi-Fi speed)."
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
        val calAbleEnabled = cfg.isCalAbleGovSavingsBlockerEnabled || cfg.hasActiveCalAbleThreeMonthLock
        val rawRules = repository.getAllForbiddenSiteRules() +
            cfg.customBlockedUrls +
            cfg.learnedBankPortals
        val rules = rawRules.filterNot { rule ->
            val rHost = WebBlockFilter.extractHostFromUrl(rule)
            val skipAi = !cfg.isAiStudioWebBlockerEnabled &&
                rHost.isNotBlank() && WebBlockFilter.isAiStudioOrGoogleResearchHost(rHost)
            val skipCalAble = !calAbleEnabled &&
                (WebBlockFilter.isCalAbleOrGovSavingsHost(rHost) || WebBlockFilter.isCalAbleOrGovSavingsUrl(rule))
            skipAi || skipCalAble
        }.toSet()
        val syncStatus = BankingHostsBlockerEngine.syncHostsBlocklistFile(
            context = appContext,
            extraRules = rules,
            includeAiDomains = cfg.isAiStudioWebBlockerEnabled,
            includeCalAbleGovSavings = calAbleEnabled
        )
        repository.securityPrefs.recordHostsSyncStats(
            domainCount = syncStatus.uniqueDomainCount,
            entryCount = syncStatus.hostEntryCount,
            syncedAtMillis = syncStatus.lastSyncedMillis
        )
        _hostsFilePath.value = syncStatus.filePath
        _hostsFilePreview.value = BankingHostsBlockerEngine.readHostsPreview(appContext)
        _hostsFileSha256.value = runCatching {
            val file = BankingHostsBlockerEngine.getHostsFile(appContext)
            if (file.exists()) EmbeddedCodeCatalog.computeSha256Hex(file.readBytes()) else ""
        }.getOrDefault("")
        if (cfg.isProtectionActive || cfg.hasActiveThreeMonthLock || cfg.hasActiveCalAbleThreeMonthLock) {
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
            val calAbleEnabled = cfg.isCalAbleGovSavingsBlockerEnabled || cfg.hasActiveCalAbleThreeMonthLock
            val forbiddenRules = repository.getAllForbiddenSiteRules()
            val rawBlockedRules = cfg.customBlockedUrls + cfg.learnedBankPortals + forbiddenRules
            val allBlockedRules = rawBlockedRules.filterNot { rule ->
                val rHost = WebBlockFilter.extractHostFromUrl(rule)
                val skipAi = !cfg.isAiStudioWebBlockerEnabled &&
                    rHost.isNotBlank() && WebBlockFilter.isAiStudioOrGoogleResearchHost(rHost)
                val skipCalAble = !calAbleEnabled &&
                    (WebBlockFilter.isCalAbleOrGovSavingsHost(rHost) || WebBlockFilter.isCalAbleOrGovSavingsUrl(rule))
                skipAi || skipCalAble
            }.toSet()
            val host = WebBlockFilter.extractHostFromUrl(targetUrl)

            val isCalAbleBlocked = calAbleEnabled && (
                WebBlockFilter.isForbiddenCalAbleQueryText(trimmed) ||
                    WebBlockFilter.isCalAbleOrGovSavingsUrl(targetUrl) ||
                    WebBlockFilter.isCalAbleOrGovSavingsHost(host)
                )

            val isAiBlocked = cfg.isAiStudioWebBlockerEnabled && (
                WebBlockFilter.isForbiddenAiBuilderQueryText(trimmed) ||
                    WebBlockFilter.isAiStudioOrAiBuilderUrl(targetUrl) ||
                    WebBlockFilter.isAiStudioOrGoogleResearchHost(host)
                )

            var isBlocked = isCalAbleBlocked || isAiBlocked || WebBlockFilter.isBlockedSearchInput(
                rawInput = trimmed,
                blockAiStudio = cfg.isAiStudioWebBlockerEnabled,
                blockOnlineAndPrepaidBanks = cfg.isOnlineBankingWebBlockerEnabled,
                customBlockedUrls = allBlockedRules,
                learnedHabitTerms = cfg.learnedHabitTerms,
                blockCalAbleGovSavings = calAbleEnabled
            ) || WebBlockFilter.isBlockedUrl(
                url = targetUrl,
                blockAiStudio = cfg.isAiStudioWebBlockerEnabled,
                blockOnlineAndPrepaidBanks = cfg.isOnlineBankingWebBlockerEnabled,
                customBlockedUrls = allBlockedRules,
                learnedHabitTerms = cfg.learnedHabitTerms,
                blockCalAbleGovSavings = calAbleEnabled
            )

            var probedInstitution: String? = null
            val isAllowlistedAiResume = WebBlockFilter.isAllowlistedAiResumeHost(host) ||
                WebBlockFilter.isAllowlistedAiResumeUrl(targetUrl)
            if (!isBlocked && !isAllowlistedAiResume && cfg.isOnlineBankingWebBlockerEnabled && looksLikeUrl &&
                host.isNotBlank() && !WebBlockFilter.isSafeCommonHost(host)
            ) {
                val probed = repository.exploreAndBlockSingleUrlOnInternet(targetUrl)
                if (probed != null) {
                    isBlocked = true
                    probedInstitution = probed.institutionName
                }
            }

            if (isBlocked) {
                if (isCalAbleBlocked) {
                    repository.incrementForbiddenSiteBlockedCount(targetUrl)
                    repository.logSecurityEvent(
                        eventType = VaultRepository.EVENT_WEB_BLOCKED,
                        title = "Blocked CalABLE / Gov Savings: ${host.ifBlank { trimmed }}",
                        detail = "Blocked CalABLE or government ABLE savings portal/query under recurring 3-month lock cycle #${cfg.calAbleLockCycleNumber} ($targetUrl).",
                        packageName = host.ifBlank { trimmed }
                    )
                    _statusBanner.value = "Blocked CalABLE & Gov Savings (3-month lock): \"$trimmed\"."
                    val shieldIntent = Intent(appContext, BlockedOverlayActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                        putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_PACKAGE, host.ifBlank { trimmed })
                        putExtra(
                            BlockedOverlayActivity.EXTRA_BLOCKED_APP_NAME,
                            "CalABLE & Gov Savings (${host.ifBlank { trimmed }})"
                        )
                        putExtra(BlockedOverlayActivity.EXTRA_IS_WEB_SHIELD, true)
                        putExtra(BlockedOverlayActivity.EXTRA_IS_CALABLE_SHIELD, true)
                    }
                    appContext.startActivity(shieldIntent)
                    return@launch
                }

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

                val isSearch = !looksLikeUrl || WebBlockFilter.isBlockedSearchQuery(targetUrl, cfg.learnedHabitTerms, calAbleEnabled)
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
        enableOnlineBankingWebBlocker: Boolean = true,
        enableCalAbleGovSavingsThreeMonthLock: Boolean = true,
        paydayScheduleText: String = "Every Friday / 24-Hour Payday",
        hourlyPayRateCents: Long = 2500L
    ) {
        viewModelScope.launch {
            repository.ensureSeeded()
            if (!repository.securityPrefs.setDualPins(masterPin, separateAppPin)) {
                _statusBanner.value = "Separate In-App PIN cannot be the same as your Vault Master PIN."
                return@launch
            }
            val cleanSchedule = paydayScheduleText.trim().ifBlank { "Every Friday / 24-Hour Payday" }
            val cleanRateCents = hourlyPayRateCents.coerceAtLeast(100L)
            repository.securityPrefs.startPaydayHourlyCommitment(
                paydayScheduleText = cleanSchedule,
                hourlyPayRateCents = cleanRateCents,
                savingsGoalCents = 0L
            )
            repository.securityPrefs.setOnlineBankingWebBlockerEnabled(enableOnlineBankingWebBlocker)
            repository.securityPrefs.setCalAbleGovSavingsBlockerEnabled(enableCalAbleGovSavingsThreeMonthLock)
            if (includeChimeBanksAndYahoo) {
                BankingAppCatalog.knownBankingApps.forEach { app ->
                    if (app.defaultBlocked) {
                        repository.setAppBlocked(app.packageName, app.displayName, true)
                    }
                }
            }
            val rateFormatted = String.format(Locale.US, "$%.2f/hr", cleanRateCents / 100.0)
            repository.logSecurityEvent(
                eventType = VaultRepository.EVENT_LOCK_STARTED,
                title = "24-Hour Payday & CalABLE Locks Armed",
                detail = "Dual separate PINs armed for recurring 24-hour payday lock ($cleanSchedule • $rateFormatted) and CalABLE & government savings lock across apps & websites; VaultLock cannot uninstall itself while other app installs/uninstalls stay allowed."
            )
            BlockerMonitorService.start(appContext)
            refreshDeviceState()
            pushProfileAndVaultToCloud(showBanner = false)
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
            "3-month cycle completion"
        }

        if (action is PendingAdminAction.StartNextThreeMonthPinCycle && !config.isThreeMonthTermComplete) {
            _statusBanner.value =
                "PIN rotation is locked until your 3-month unit completes on $dateStr."
            return
        }

        if (config.isUnlockForbiddenInThreeMonthUnit && action.isSealedDuringThreeMonthUnit) {
            _statusBanner.value =
                "Blocked in 3-month lock unit (until $dateStr): unlocking banking apps and uninstalling VaultLock are blocked (auto-locks per 3 months)."
            return
        }

        val isCalAbleDisableAction = (action is PendingAdminAction.SetCalAbleGovSavingsBlocker && !action.enabled) ||
            (action is PendingAdminAction.SetAutoRelockCalAbleThreeMonths && !action.enabled) ||
            (action is PendingAdminAction.ToggleAppBlock && !action.targetBlocked &&
                BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp(action.packageName, action.displayName)) ||
            (action is PendingAdminAction.RemoveCustomApp &&
                BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp(action.app.packageName, action.app.displayName))
        if (config.isCalAbleUnlockForbiddenInThreeMonthUnit && isCalAbleDisableAction) {
            val calAbleDateStr = if (config.calAbleLockEndMillis > 0L) {
                SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(config.calAbleLockEndMillis))
            } else {
                "3-month cycle completion"
            }
            _statusBanner.value =
                "Blocked in CalABLE 3-month lock unit (until $calAbleDateStr): CalABLE & government savings apps and websites auto-lock per 3 months."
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
                    "Unlocking is blocked for this 3-month unit."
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
            if (config.isUnlockForbiddenInThreeMonthUnit && action.isSealedDuringThreeMonthUnit) {
                _statusBanner.value =
                    "Blocked: unlocking banking apps and uninstalling VaultLock are locked during the 3-month lock unit (auto-locks per 3 months)."
                return@launch
            }

            val isCalAbleDisableAction = (action is PendingAdminAction.SetCalAbleGovSavingsBlocker && !action.enabled) ||
                (action is PendingAdminAction.SetAutoRelockCalAbleThreeMonths && !action.enabled) ||
                (action is PendingAdminAction.ToggleAppBlock && !action.targetBlocked &&
                    BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp(action.packageName, action.displayName)) ||
                (action is PendingAdminAction.RemoveCustomApp &&
                    BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp(action.app.packageName, action.app.displayName))
            if (config.isCalAbleUnlockForbiddenInThreeMonthUnit && isCalAbleDisableAction) {
                _statusBanner.value =
                    "Blocked: CalABLE & government savings accounts are locked in the active 3-month unit (auto-locks per 3 months)."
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
                        "${action.displayName} unlocked after 3-month completion."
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
                        _statusBanner.value = "VaultLock APK cannot be made inactive during the 3-month term."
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
                            detail = "Protection paused after 3-month lock completion."
                        )
                        _statusBanner.value = "Protection paused after 3-month completion."
                    }
                }

                is PendingAdminAction.SetTamperGuard -> {
                    if (!repository.securityPrefs.setTamperGuardEnabled(action.enabled)) {
                        _statusBanner.value =
                            "Self-uninstall & Tamper Guard cannot be disabled during the 3-month lock."
                        return@launch
                    }
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_RULE_ENABLED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "Self-Uninstall & Tamper Guard Enabled" else "Self-Uninstall Guard Paused Post-Term",
                        detail = "Self-uninstall & Settings tamper protection updated (auto-locks per 3 months)."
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
                        _statusBanner.value = "AI Studio & AI Builder Blocker cannot be disabled during the 3-month term."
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
                        _statusBanner.value = "Online banking web blocker cannot be disabled during the 3-month term."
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
                        _statusBanner.value = "Banking DNS VPN shield cannot be disabled during the 3-month term."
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

                is PendingAdminAction.SetAutoRelockEveryThreeMonths -> {
                    if (!repository.securityPrefs.setAutoRelockEveryThreeMonths(action.enabled)) {
                        _statusBanner.value = "3-month auto-relock cannot be disabled during an active 3-month term."
                        return@launch
                    }
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_LOCK_STARTED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "Per-3-Month Auto-Lock Enabled" else "Per-3-Month Auto-Lock Disabled",
                        detail = "Recurring 3-month self-lock setting updated."
                    )
                    _statusBanner.value = if (action.enabled) {
                        "VaultLock will auto-lock itself every 3 months."
                    } else {
                        "Per-3-month auto-relock disabled post-term."
                    }
                }

                PendingAdminAction.ExtendLockThreeMonths -> {
                    repository.securityPrefs.extendLockByThreeMonths()
                    BlockerMonitorService.start(appContext)
                    repository.logSecurityEvent(
                        eventType = VaultRepository.EVENT_LOCK_STARTED,
                        title = "Extended 3-Month Lock",
                        detail = "Lock period extended by 3 additional months using Separate In-App PIN."
                    )
                    _statusBanner.value = "Lock extended by 3 months."
                }

                is PendingAdminAction.SetCalAbleGovSavingsBlocker -> {
                    if (!repository.securityPrefs.setCalAbleGovSavingsBlockerEnabled(action.enabled)) {
                        _statusBanner.value =
                            "CalABLE & Gov Savings Blocker cannot be disabled during an active 3-month lock unit."
                        return@launch
                    }
                    syncAllBankingHostsInternal(showBanner = false)
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_RULE_ENABLED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "CalABLE & Gov Savings Blocker Enabled (3-Month Unit)" else "CalABLE & Gov Savings Blocker Paused Post-Term",
                        detail = "CalABLE and government ABLE savings portal & app blocking updated across DNS VPN, 127.0.0.1 hosts, Link Guard & Usage Access."
                    )
                    _statusBanner.value = if (action.enabled) {
                        "CalABLE & government savings accounts blocked per 3 months across apps & websites."
                    } else {
                        "CalABLE & government savings blocker paused post-term."
                    }
                }

                is PendingAdminAction.SetAutoRelockCalAbleThreeMonths -> {
                    if (!repository.securityPrefs.setAutoRelockCalAbleEveryThreeMonths(action.enabled)) {
                        _statusBanner.value =
                            "Per-3-month CalABLE auto-relock cannot be disabled during an active 3-month lock unit."
                        return@launch
                    }
                    repository.logSecurityEvent(
                        eventType = if (action.enabled) VaultRepository.EVENT_LOCK_STARTED else VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = if (action.enabled) "Per-3-Month CalABLE Auto-Lock Enabled" else "Per-3-Month CalABLE Auto-Lock Disabled",
                        detail = "Recurring 3-month CalABLE & government savings lock setting updated."
                    )
                    _statusBanner.value = if (action.enabled) {
                        "CalABLE & Gov Savings will auto-lock every 3 months."
                    } else {
                        "Per-3-month CalABLE auto-relock disabled post-term."
                    }
                }

                PendingAdminAction.ExtendCalAbleLockThreeMonths -> {
                    repository.securityPrefs.extendCalAbleLockByThreeMonths()
                    syncAllBankingHostsInternal(showBanner = false)
                    BlockerMonitorService.start(appContext)
                    repository.logSecurityEvent(
                        eventType = VaultRepository.EVENT_LOCK_STARTED,
                        title = "Extended CalABLE Lock +3 Months",
                        detail = "CalABLE & government savings account lock extended by 3 additional months using Separate In-App PIN."
                    )
                    _statusBanner.value = "CalABLE & Gov Savings lock extended by 3 months."
                }

                PendingAdminAction.DeactivateDeviceAdmin -> {
                    if (config.hasActiveThreeMonthLock || config.isUnlockForbiddenInThreeMonthUnit) {
                        _statusBanner.value =
                            "VaultLock cannot be uninstalled or have Device Admin deactivated during the 3-month lock."
                        return@launch
                    }
                    SystemPermissionsHelper.deactivateDeviceAdmin(appContext)
                    repository.logSecurityEvent(
                        eventType = VaultRepository.EVENT_ADMIN_OVERRIDE,
                        title = "Device Admin Deactivated Post-Term",
                        detail = "Device Administrator deactivated after 3-month lock term completion."
                    )
                    refreshDeviceState()
                    _statusBanner.value = "Device Admin deactivated post-term."
                }

                PendingAdminAction.StartNextThreeMonthPinCycle -> {
                    _showNewCyclePinDialog.value = true
                }

                is PendingAdminAction.AddCustomBlockedLink -> {
                    val learned = repository.learnAndBlockBankingPortal(
                        url = action.url,
                        habitCategory = HabitCategory.WEB_PORTAL_LOGIN
                    ) ?: repository.securityPrefs.addCustomBlockedUrl(action.url)
                    if (learned != null) {
                        cloudRepository?.upsertBankingHabit(
                            portalUrl = learned,
                            habitName = learned,
                            category = HabitCategory.WEB_PORTAL_LOGIN.name,
                            blocked = true,
                            hitCount = 1
                        )
                        _statusBanner.value = "Learned and permanently locked portal: $learned. Next login attempt will be blocked!"
                    } else {
                        _statusBanner.value = "Enter a valid website host or URL (e.g., https://app.chime.com/login)."
                    }
                }
            }
            pushProfileAndVaultToCloud(showBanner = false)
        }
    }

    fun completeNewThreeMonthCyclePin(newMasterPin: String, newSeparateAppPin: String): Boolean {
        if (newMasterPin == newSeparateAppPin) {
            return false
        }
        viewModelScope.launch {
            if (!repository.securityPrefs.startNextThreeMonthPinCycle(newMasterPin, newSeparateAppPin)) {
                _statusBanner.value = "Master PIN and Separate In-App PIN cannot be identical."
                return@launch
            }
            BlockerMonitorService.start(appContext)
            repository.logSecurityEvent(
                eventType = VaultRepository.EVENT_PIN_CHANGED,
                title = "New 3-Month Dual PINs Armed",
                detail = "Fresh 3-month Vault Master PIN and Separate In-App PIN initialized."
            )
            _showNewCyclePinDialog.value = false
            _statusBanner.value = "New 3-Month Master & Separate In-App PINs armed."
            pushProfileAndVaultToCloud(showBanner = false)
        }
        return true
    }

    fun dismissNewCyclePinDialog() {
        _showNewCyclePinDialog.value = false
    }

    fun syncVaultToCloudNow() {
        viewModelScope.launch {
            pushProfileAndVaultToCloud(showBanner = true)
        }
    }

    private fun startCloudSyncEngine(cloudRepo: VaultCloudRepository) {
        detachCloudListeners()
        cloudObserverJob = viewModelScope.launch {
            _cloudSyncState.value = CloudSyncUiState.Loading
            launch {
                pushProfileAndVaultToCloud(showBanner = false)
            }
            combine(
                cloudRepo.observeSavingsDeposits(),
                cloudRepo.observeBankingHabits(),
                cloudRepo.observeBlockedApps(),
                cloudRepo.observeSecurityEvents()
            ) { deposits, habits, apps, events ->
                CloudSyncUiState.Synced(
                    depositCount = deposits.size,
                    habitCount = habits.size,
                    blockedAppCount = apps.size,
                    eventCount = events.size,
                    lastSyncedAtMillis = System.currentTimeMillis(),
                    message = "Live Firebase Firestore sync active"
                )
            }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    _cloudSyncState.value = CloudSyncUiState.Error(
                        rootError.message ?: "Failed to sync with Firebase Firestore"
                    )
                }
                .collect { state ->
                    _cloudSyncState.value = state
                }
        }
    }

    private suspend fun pushProfileAndVaultToCloud(showBanner: Boolean) {
        val cloudRepo = cloudRepository ?: return
        if (authenticatedUserId.isBlank()) return
        val cfg = repository.securityPrefs.getConfig()
        val attempts = repository.totalBlockedAttempts.first()
        val deposits = repository.deposits.first()
        val apps = repository.blockedApps.first()
        val sites = repository.forbiddenSites.first()
        val events = repository.securityEvents.first()

        val result = cloudRepo.syncBatchToCloud(
            config = cfg,
            totalBlockedAttempts = attempts,
            deposits = deposits,
            blockedApps = apps,
            forbiddenSites = sites,
            securityEvents = events
        )
        result.onSuccess {
            val prev = _cloudSyncState.value as? CloudSyncUiState.Synced
            _cloudSyncState.value = CloudSyncUiState.Synced(
                depositCount = prev?.depositCount ?: deposits.size,
                habitCount = prev?.habitCount ?: cfg.learnedBankPortals.size,
                blockedAppCount = prev?.blockedAppCount ?: apps.count { it.isBlocked },
                eventCount = prev?.eventCount ?: events.size,
                lastSyncedAtMillis = System.currentTimeMillis(),
                message = "Vault synced to Firebase Firestore"
            )
            if (showBanner) {
                _statusBanner.value = "Vault configuration, deposits, banking habits & audit logs synced to Firebase."
            }
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Firebase sync failed"
            _cloudSyncState.value = CloudSyncUiState.Error(msg)
            if (showBanner) {
                _statusBanner.value = "Firebase sync error: $msg"
            }
        }
    }

    fun grantPermissionSetupGrace(target: PermissionSetupTarget) {
        val alreadyGranted = when (target) {
            PermissionSetupTarget.USAGE_ACCESS -> SystemPermissionsHelper.hasUsageStatsPermission(appContext)
            PermissionSetupTarget.OVERLAY -> SystemPermissionsHelper.hasOverlayPermission(appContext)
            PermissionSetupTarget.DEVICE_ADMIN -> SystemPermissionsHelper.isDeviceAdminActive(appContext)
            PermissionSetupTarget.BATTERY_OPTIMIZATION -> SystemPermissionsHelper.isIgnoringBatteryOptimizations(appContext)
            PermissionSetupTarget.DEFAULT_APPS -> SystemPermissionsHelper.isDefaultLinkGuard(appContext)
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

    fun refreshTelemetryNow() {
        _deviceTelemetry.value = LocationTelemetryHelper.getTelemetry(appContext)
        _networkSpeedSnapshot.value = NetworkSpeedMonitor.inspectPhysicalNetworkAndVpnBypass(
            context = appContext,
            previousProbe = _networkSpeedSnapshot.value.lastLiveProbe
        )
        viewModelScope.launch {
            val t = _deviceTelemetry.value
            repository.logSecurityEvent(
                eventType = VaultRepository.EVENT_ADMIN_OVERRIDE,
                title = "Live Location & Wi-Fi Telemetry Checked",
                detail = "GPS: (${String.format(Locale.getDefault(), "%.4f", t.latitude)}, ${String.format(Locale.getDefault(), "%.4f", t.longitude)}) • Wi-Fi: ${t.wifiSsid} • Network: ${t.networkType}"
            )
        }
        _statusBanner.value = "Updated real-time GPS location, Wi-Fi SSID & 5G/Wi-Fi speed telemetry."
    }

    fun refreshNetworkSpeedNow() {
        val updated = NetworkSpeedMonitor.inspectPhysicalNetworkAndVpnBypass(
            context = appContext,
            previousProbe = _networkSpeedSnapshot.value.lastLiveProbe
        )
        _networkSpeedSnapshot.value = updated
        _statusBanner.value = "${updated.transportLabel}: ${updated.vpnRouteAudit.modeSummary}"
    }

    fun runLiveNetworkSpeedProbe() {
        if (_isRunningSpeedProbe.value) return
        viewModelScope.launch {
            _isRunningSpeedProbe.value = true
            val probe = withContext(Dispatchers.IO) {
                NetworkSpeedMonitor.runLiveSpeedAndDnsVerification(appContext)
            }
            val updated = NetworkSpeedMonitor.inspectPhysicalNetworkAndVpnBypass(
                context = appContext,
                previousProbe = probe
            )
            _networkSpeedSnapshot.value = updated
            _isRunningSpeedProbe.value = false
            if (probe.isSuccess && probe.measuredDownloadMbps > 0.0) {
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_DEVICE_AUDIT,
                    title = "Real 5G / Wi-Fi Speed & DNS Verified",
                    detail = "Measured ${String.format(Locale.US, "%.2f", probe.measuredDownloadMbps)} Mbps over ${probe.transportUsed} • HTTPS ${probe.httpsLatencyMs} ms • DNS ${probe.dnsRoundTripMs} ms (${updated.vpnRouteAudit.modeSummary})."
                )
                _statusBanner.value = "Verified ${String.format(Locale.US, "%.2f", probe.measuredDownloadMbps)} Mbps • HTTPS ${probe.httpsLatencyMs}ms • DNS ${probe.dnsRoundTripMs}ms (0% VPN slowdown)."
            } else {
                _statusBanner.value = probe.errorMessage
                    ?: "DNS ${probe.dnsRoundTripMs}ms • HTTPS ${probe.httpsLatencyMs}ms (${updated.transportLabel})."
            }
        }
    }

    fun sync2_5GbCodeStoreNow() {
        viewModelScope.launch {
            val (updated, integrity) = withContext(Dispatchers.IO) {
                DomainListRegistry.ensureLoaded(appContext)
                val synced = PersistentCodeStoreManager.syncAllAssetsTo2_5GbStore(appContext)
                val report = PersistentCodeStoreManager.verifyStoredFilesAgainstCatalog(appContext, _embeddedCodeInventory.value)
                synced to report
            }
            _codeStoreStatus.value = updated
            _codeVaultIntegrity.value = integrity
            _domainRegistryStats.value = DomainListRegistry.getRegistryStats()
            repository.logSecurityEvent(
                eventType = VaultRepository.EVENT_DEVICE_AUDIT,
                title = "2.5GB Download & Code Store Synced",
                detail = "Stored ${updated.fileCount} codebase & feature files (${updated.usedKb} KB, ${integrity.verifiedSha256Count}/${integrity.totalCatalogFiles} SHA-256 verified) into 2.5GB (${updated.capacityMb} MB) persistent internal storage."
            )
            _statusBanner.value = "Synced ${updated.fileCount} files into 2.5GB download store (${integrity.verifiedSha256Count} SHA-256 verified)."
        }
    }

    fun sync2GbCodeStoreNow() = sync2_5GbCodeStoreNow()

    fun sync1GbCodeStoreNow() = sync2_5GbCodeStoreNow()

    fun downloadUrlInto2_5GbStore(urlString: String, relativePath: String) {
        viewModelScope.launch {
            _statusBanner.value = "Downloading into 2.5 GB store..."
            val (result, status, integrity) = withContext(Dispatchers.IO) {
                val res = PersistentCodeStoreManager.downloadUrlIntoStore(appContext, urlString, relativePath)
                val st = PersistentCodeStoreManager.getStatus(appContext)
                val rep = PersistentCodeStoreManager.verifyStoredFilesAgainstCatalog(appContext, _embeddedCodeInventory.value)
                Triple(res, st, rep)
            }
            _codeStoreStatus.value = status
            _codeVaultIntegrity.value = integrity
            if (result.success) {
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_DEVICE_AUDIT,
                    title = "Downloaded File to 2.5GB Store",
                    detail = "Downloaded ${result.relativePath} (${result.bytesWritten / 1024L} KB) into code_vault_2_5gb (${status.fileCount} files total)."
                )
                _statusBanner.value = "Downloaded ${result.relativePath} (${result.bytesWritten / 1024L} KB) into 2.5 GB store."
            } else {
                _statusBanner.value = "Download failed: ${result.errorMessage ?: "Unknown error"}"
            }
        }
    }

    fun importFileStreamInto2_5GbStore(relativePath: String, inputStream: java.io.InputStream) {
        viewModelScope.launch {
            val (result, status, integrity) = withContext(Dispatchers.IO) {
                val res = inputStream.use { stream ->
                    PersistentCodeStoreManager.importStreamIntoStore(appContext, relativePath, stream)
                }
                val st = PersistentCodeStoreManager.getStatus(appContext)
                val rep = PersistentCodeStoreManager.verifyStoredFilesAgainstCatalog(appContext, _embeddedCodeInventory.value)
                Triple(res, st, rep)
            }
            _codeStoreStatus.value = status
            _codeVaultIntegrity.value = integrity
            if (result.success) {
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_DEVICE_AUDIT,
                    title = "Imported File to 2.5GB Store",
                    detail = "Stored ${result.relativePath} (${result.bytesWritten / 1024L} KB) inside code_vault_2_5gb."
                )
                _statusBanner.value = "Stored ${result.relativePath} in 2.5 GB download store."
            } else {
                _statusBanner.value = "Import failed: ${result.errorMessage ?: "Quota exceeded"}"
            }
        }
    }

    fun saveCustomFeatureCodeFile(relativePath: String, codeContent: String) {
        viewModelScope.launch {
            val clean = relativePath.trim().ifBlank { "features/custom_feature.kt" }
            val (saved, status, integrity) = withContext(Dispatchers.IO) {
                val ok = PersistentCodeStoreManager.storeFeatureModulePayload(
                    context = appContext,
                    relativePath = clean,
                    payloadBytes = codeContent.toByteArray(Charsets.UTF_8)
                )
                val st = PersistentCodeStoreManager.getStatus(appContext)
                val rep = PersistentCodeStoreManager.verifyStoredFilesAgainstCatalog(appContext, _embeddedCodeInventory.value)
                Triple(ok, st, rep)
            }
            _codeStoreStatus.value = status
            _codeVaultIntegrity.value = integrity
            if (saved) {
                repository.logSecurityEvent(
                    eventType = VaultRepository.EVENT_DEVICE_AUDIT,
                    title = "Added Code File to 2.5GB Store",
                    detail = "Saved $clean (${codeContent.length} bytes) inside code_vault_2_5gb (${status.fileCount} total files)."
                )
                _statusBanner.value = "Saved $clean to 2.5 GB download store."
            } else {
                _statusBanner.value = "Could not save $clean (invalid path or exceeds 2.5 GB quota)."
            }
        }
    }

    fun export2GbVaultToStream(outputStream: OutputStream): Int {
        return PersistentCodeStoreManager.export2GbVaultToZipStream(appContext, outputStream)
    }

    fun buildLiveDiagnosticReportJson(): String {
        val cfg = repository.securityPrefs.getConfig()
        val sys = SystemPermissionsHelper.getStatus(appContext)
        val hostsFile = BankingHostsBlockerEngine.getHostsFile(appContext)
        val hostsSha = runCatching {
            if (hostsFile.exists()) EmbeddedCodeCatalog.computeSha256Hex(hostsFile.readBytes()) else ""
        }.getOrDefault("")
        val inventory = _embeddedCodeInventory.value
        val root = org.json.JSONObject().apply {
            put("appPackage", appContext.packageName)
            put("generatedAtMillis", System.currentTimeMillis())
            put("threeMonthLockUnit", org.json.JSONObject().apply {
                put("cycleNumber", cfg.lockCycleNumber)
                put("startMillis", cfg.lockStartMillis)
                put("endMillis", cfg.lockEndMillis)
                put("isActive", cfg.hasActiveThreeMonthLock)
                put("isSealed", cfg.isUnlockForbiddenInThreeMonthUnit)
                put("autoRelockEveryThreeMonths", cfg.autoRelockEveryThreeMonths)
            })
            put("calAbleThreeMonthLockUnit", org.json.JSONObject().apply {
                put("cycleNumber", cfg.calAbleLockCycleNumber)
                put("startMillis", cfg.calAbleLockStartMillis)
                put("endMillis", cfg.calAbleLockEndMillis)
                put("isActive", cfg.hasActiveCalAbleThreeMonthLock)
                put("isSealed", cfg.isCalAbleUnlockForbiddenInThreeMonthUnit)
                put("blockerEnabled", cfg.isCalAbleGovSavingsBlockerEnabled)
                put("autoRelockEveryThreeMonths", cfg.autoRelockCalAbleEveryThreeMonths)
            })
            put("enforcementLayers", org.json.JSONObject().apply {
                put("usageStatsGranted", sys.usageStatsGranted)
                put("overlayGranted", sys.overlayGranted)
                put("deviceAdminActive", sys.deviceAdminActive)
                put("defaultLinkGuardActive", SystemPermissionsHelper.isDefaultLinkGuard(appContext))
                put("vpnDnsRunning", BankingDnsVpnService.isRunning)
                put("monitorServiceRunning", BlockerMonitorService.isRunning)
                put("watchdogScheduled", WatchdogScheduler.is24x7WatchdogScheduled(appContext))
            })
            put("hostsBlocklist", org.json.JSONObject().apply {
                put("path", hostsFile.absolutePath)
                put("exists", hostsFile.exists())
                put("domainCount", cfg.hostsDomainCount)
                put("entryCount", cfg.hostsEntryCount)
                put("lastSyncedMillis", cfg.hostsLastSyncedMillis)
                put("sha256", hostsSha)
            })
            put("deviceFreedomPolicy", org.json.JSONObject().apply {
                put("selfUninstallBlocked", cfg.isUnlockForbiddenInThreeMonthUnit)
                put("thirdPartyAppInstallsAllowed", true)
                put("thirdPartyAppUninstallsAllowed", true)
                put("systemPopupWindowsAllowed", true)
            })
            val storeStatus = PersistentCodeStoreManager.getStatus(appContext)
            val integrity = _codeVaultIntegrity.value
            put("embeddedCodeBundle", org.json.JSONObject().apply {
                put("totalFiles", inventory.totalFiles)
                put("totalBytes", inventory.totalBytes)
                put("vaultCapacityBytes", inventory.vaultCapacityBytes)
                put("vaultCapacityMb", inventory.vaultCapacityMb)
                put("version", inventory.version)
            })
            put("codeStorageVault2_5Gb", org.json.JSONObject().apply {
                put("allocatedCapacityBytes", storeStatus.capacityBytes)
                put("allocatedCapacityMb", storeStatus.capacityMb)
                put("usedBytes", storeStatus.usedBytes)
                put("freeMb", storeStatus.freeMb)
                put("deviceAvailableMb", storeStatus.deviceAvailableMb)
                put("storedFileCount", storeStatus.fileCount)
                put("verifiedSha256Count", integrity.verifiedSha256Count)
                put("customFeatureFileCount", integrity.customFeatureFileCount)
                put("isSynced", storeStatus.isSynced)
            })
            val netSpeed = _networkSpeedSnapshot.value
            put("networkSpeedAndDnsBypass", org.json.JSONObject().apply {
                put("isOnline", netSpeed.isOnline)
                put("transportLabel", netSpeed.transportLabel)
                put("physicalInterface", netSpeed.physicalInterfaceName)
                put("hardwareDownlinkMbps", netSpeed.hardwareDownlinkMbps)
                put("hardwareUplinkMbps", netSpeed.hardwareUplinkMbps)
                put("wifiLinkSpeedMbps", netSpeed.wifiLinkSpeedMbps)
                put("isFullSpeedBypassVerified", netSpeed.vpnRouteAudit.isFullSpeedBypassVerified)
                put("hasDefaultZeroRoute", netSpeed.vpnRouteAudit.hasDefaultZeroRoute)
                put("dnsCacheHits", netSpeed.dnsCacheHits)
                put("dnsForwardedQueries", netSpeed.dnsForwardedQueries)
                put("dnsAvgResolveMicros", netSpeed.dnsAvgResolveMicros)
                put("vpnModeSummary", netSpeed.vpnRouteAudit.modeSummary)
            })
            val regStats = DomainListRegistry.getRegistryStats()
            put("domainRegistries20k", org.json.JSONObject().apply {
                put("isLoaded", regStats.isLoaded)
                put("blockedBanks20kCount", regStats.blockedBankCount)
                put("blockedBanksSha256", regStats.blockedBanksSha256)
                put("allowlistedAiResume20kCount", regStats.allowlistedAiResumeCount)
                put("allowlistAiResumeSha256", regStats.allowlistAiResumeSha256)
                put("featuredAllowlistExample", "chatgpt.com")
            })
        }
        return root.toString(2)
    }

    private data class TelemetryAndSpeedSnapshot(
        val telemetry: DeviceTelemetryInfo,
        val speedSnapshot: NetworkSpeedSnapshot,
        val isRunningSpeedProbe: Boolean
    )

    private data class CodeInventorySnapshot(
        val inventory: EmbeddedCodeInventory,
        val storeStatus: CodeStoreStatus,
        val integrity: CodeVaultIntegrityReport,
        val domainRegistryStats: DomainRegistryStats
    )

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
        val hostsFilePath: String,
        val hostsFileSha256: String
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
