package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.remote.VaultCloudRepository
import com.example.data.repository.VaultRepository
import com.example.security.PermissionSetupTarget
import com.example.security.SystemPermissionsHelper
import com.example.ui.VaultViewModel
import com.example.ui.auth.GoogleAuthScreen
import com.example.ui.auth.signOutFromFirebase
import com.example.ui.components.ADMIN_PIN_LENGTH
import com.example.ui.components.NumericPinPad
import com.example.ui.components.PinChallengeDialog
import com.example.ui.components.PinDotsIndicator
import com.example.ui.screens.BlockedAppsScreen
import com.example.ui.screens.GamesAndGeminiHubScreen
import com.example.ui.screens.OnboardingSetupScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.VaultDashboardScreen
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.VaultLockTheme

const val ROUTE_VAULT = "vault_dashboard"
const val ROUTE_BLOCKLIST = "blocked_apps"
const val ROUTE_SECURITY = "security_center"
const val ROUTE_GAMES_GEMINI = "games_gemini"

private data class VaultNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    private var pendingExternalUrl by mutableStateOf<String?>(null)
    private var pendingOpenGamesHub by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingExternalUrl = intent?.getStringExtra(EXTRA_OPEN_BROWSER_URL)
        pendingOpenGamesHub = intent?.getBooleanExtra(EXTRA_OPEN_GAMES_HUB, false) == true
        setContent {
            VaultLockTheme(darkTheme = true) {
                VaultLockRoot(
                    externalUrlRequest = pendingExternalUrl,
                    onExternalUrlConsumed = { pendingExternalUrl = null },
                    openGamesHubRequest = pendingOpenGamesHub,
                    onGamesHubConsumed = { pendingOpenGamesHub = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_OPEN_BROWSER_URL)?.takeIf { it.isNotBlank() }?.let { url ->
            pendingExternalUrl = url
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_GAMES_HUB, false)) {
            pendingOpenGamesHub = true
        }
    }

    companion object {
        const val EXTRA_OPEN_BROWSER_URL = "extra_open_browser_url"
        const val EXTRA_OPEN_GAMES_HUB = "extra_open_games_hub"
    }
}

@Composable
fun VaultLockRoot(
    externalUrlRequest: String? = null,
    onExternalUrlConsumed: () -> Unit = {},
    openGamesHubRequest: Boolean = false,
    onGamesHubConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        GoogleAuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = signedInUser.uid
        key(uid) {
            val cloudRepository = remember(uid, appContext) {
                VaultCloudRepository(appContext)
            }
            val vaultViewModel: VaultViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        VaultViewModel(
                            appContext = appContext,
                            repository = VaultRepository.getInstance(appContext),
                            cloudRepository = cloudRepository,
                            authenticatedUserId = uid
                        )
                    }
                }
            )
            VaultLockApp(
                viewModel = vaultViewModel,
                userEmail = signedInUser.email.orEmpty(),
                onSignOut = {
                    signOutFromFirebase(
                        credentialManager = credentialManager,
                        scope = scope,
                        onBeforeAuthSignOut = { vaultViewModel.detachCloudListeners() },
                        onSignOutComplete = { currentUser = null }
                    )
                },
                externalUrlRequest = externalUrlRequest,
                onExternalUrlConsumed = onExternalUrlConsumed,
                openGamesHubRequest = openGamesHubRequest,
                onGamesHubConsumed = onGamesHubConsumed
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultLockApp(
    viewModel: VaultViewModel,
    userEmail: String = "",
    onSignOut: () -> Unit = {},
    externalUrlRequest: String? = null,
    onExternalUrlConsumed: () -> Unit = {},
    openGamesHubRequest: Boolean = false,
    onGamesHubConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
    val pinError by viewModel.pinError.collectAsStateWithLifecycle()
    val showNewCyclePinDialog by viewModel.showNewCyclePinDialog.collectAsStateWithLifecycle()
    val separatePinSetupError by viewModel.separatePinSetupError.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val message = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusBanner()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshDeviceState()
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDeviceState()
    }

    val coroutineScope = rememberCoroutineScope()

    val defaultBrowserRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDeviceState()
    }

    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onVpnConsentResult(result.resultCode == Activity.RESULT_OK)
    }

    val exportHostsFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val hostsContent = viewModel.getFullBankingHostsContent()
                val written = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(hostsContent.toByteArray(Charsets.UTF_8))
                        }
                        true
                    }.getOrDefault(false)
                }
                snackbarHostState.showSnackbar(
                    if (written) {
                        "Exported 24/7 All-Banking Hosts file (127.0.0.1)."
                    } else {
                        "Could not export 24/7 hosts file."
                    }
                )
            }
        }
    }

    val exportDiagnosticsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val reportJson = viewModel.buildLiveDiagnosticReportJson()
                val written = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(reportJson.toByteArray(Charsets.UTF_8))
                        }
                        true
                    }.getOrDefault(false)
                }
                snackbarHostState.showSnackbar(
                    if (written) {
                        "Exported live VaultLock protection diagnostic JSON."
                    } else {
                        "Could not export diagnostic report."
                    }
                )
            }
        }
    }

    val export2GbCodeZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val exportedCount = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            viewModel.export2GbVaultToStream(out)
                        } ?: 0
                    }.getOrDefault(0)
                }
                snackbarHostState.showSnackbar(
                    if (exportedCount > 0) {
                        "Exported $exportedCount files from 2.5GB download store to ZIP."
                    } else {
                        "Could not export 2.5GB download store ZIP."
                    }
                )
            }
        }
    }

    val importFileTo2_5GbStoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = runCatching {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "imported_file_${System.currentTimeMillis()}.bin"
            val stream = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            if (stream != null) {
                viewModel.importFileStreamInto2_5GbStore("imports/$fileName", stream)
            } else {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Could not open selected file.")
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshTelemetryNow()
        viewModel.refreshDeviceState()
    }

    val openUsageAccess = {
        viewModel.grantPermissionSetupGrace(PermissionSetupTarget.USAGE_ACCESS)
        context.startActivity(SystemPermissionsHelper.createUsageAccessIntent())
    }

    val openOverlayPermission = {
        viewModel.grantPermissionSetupGrace(PermissionSetupTarget.OVERLAY)
        context.startActivity(SystemPermissionsHelper.createOverlayPermissionIntent(context))
    }

    val activateDeviceAdmin = {
        viewModel.grantPermissionSetupGrace(PermissionSetupTarget.DEVICE_ADMIN)
        deviceAdminLauncher.launch(SystemPermissionsHelper.createDeviceAdminIntent(context))
    }

    val requestNotificationPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val openAndroidSoftwareUpdate = {
        viewModel.grantSoftwareUpdateGraceBeforeLaunch()
        context.startActivity(SystemPermissionsHelper.createSystemUpdateSettingsIntent(context))
    }

    val openBluetoothSettings = {
        viewModel.grantBluetoothGraceBeforeLaunch()
        context.startActivity(SystemPermissionsHelper.createBluetoothSettingsIntent())
    }

    val openBatteryOptimizationSettings = {
        viewModel.grantPermissionSetupGrace(PermissionSetupTarget.BATTERY_OPTIMIZATION)
        context.startActivity(SystemPermissionsHelper.createBatteryOptimizationSettingsIntent())
    }

    val requestDefaultLinkGuard = {
        viewModel.grantPermissionSetupGrace(PermissionSetupTarget.DEFAULT_APPS)
        try {
            defaultBrowserRoleLauncher.launch(
                SystemPermissionsHelper.createDefaultBrowserRoleIntent(context)
            )
        } catch (_: Exception) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    val activateVpnDnsShield = {
        val prepareIntent = SystemPermissionsHelper.prepareVpnIntent(context)
        if (prepareIntent == null) {
            viewModel.startVpnDnsShieldIfPrepared()
        } else {
            vpnConsentLauncher.launch(prepareIntent)
        }
    }

    if (!uiState.config.isPinConfigured) {
        OnboardingSetupScreen(
            onSetupComplete = { masterPin, separateAppPin, includeCoreBanks, enableWebBlocker, paydaySchedule, hourlyRateCents ->
                viewModel.completeOnboardingSetup(
                    masterPin = masterPin,
                    separateAppPin = separateAppPin,
                    includeChimeBanksAndYahoo = includeCoreBanks,
                    enableOnlineBankingWebBlocker = enableWebBlocker,
                    paydayScheduleText = paydaySchedule,
                    hourlyPayRateCents = hourlyRateCents
                )
            }
        )
        return
    }

    if (!uiState.config.isSeparateAppPinConfigured) {
        ConfigureSeparateAppPinModal(
            errorMessage = separatePinSetupError,
            onClearError = { viewModel.clearSeparatePinSetupError() },
            onSeparatePinConfirmed = { separatePin ->
                viewModel.configureSeparateAppPinForUpgrade(separatePin)
            }
        )
        return
    }

    val navItems = remember {
        listOf(
            VaultNavItem(
                route = ROUTE_VAULT,
                label = "Vault",
                selectedIcon = Icons.Filled.Lock,
                unselectedIcon = Icons.Outlined.Lock,
                testTag = "nav_vault"
            ),
            VaultNavItem(
                route = ROUTE_BLOCKLIST,
                label = "Banks",
                selectedIcon = Icons.Filled.AccountBalance,
                unselectedIcon = Icons.Outlined.AccountBalance,
                testTag = "nav_blocklist"
            ),
            VaultNavItem(
                route = ROUTE_SECURITY,
                label = "Security",
                selectedIcon = Icons.Filled.Security,
                unselectedIcon = Icons.Outlined.Security,
                testTag = "nav_security"
            ),
            VaultNavItem(
                route = ROUTE_GAMES_GEMINI,
                label = "Games",
                selectedIcon = Icons.Filled.SportsEsports,
                unselectedIcon = Icons.Outlined.SportsEsports,
                testTag = "nav_games_gemini"
            )
        )
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_VAULT

    LaunchedEffect(externalUrlRequest) {
        if (!externalUrlRequest.isNullOrBlank()) {
            viewModel.checkInputAndLaunchThirdPartyBrowser(externalUrlRequest)
            onExternalUrlConsumed()
        }
    }

    LaunchedEffect(openGamesHubRequest) {
        if (openGamesHubRequest) {
            navController.navigate(ROUTE_GAMES_GEMINI) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onGamesHubConsumed()
        }
    }

    var showStartupConsentDialog by remember { mutableStateOf(true) }

    if (showStartupConsentDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showStartupConsentDialog = false },
            title = {
                Text("Mandatory System Permission & Consent")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("VaultLock requires genuine Android permission pop-ups to be accepted for 24/7 security auditing, live GPS location telemetry, Wi-Fi SSID monitoring, and banking protection.")
                    Text("Tap 'Accept & Grant System Permissions' to trigger genuine OS prompts (Location, Overlay, UsageStats, Device Admin). You can also lookup setup guides on Google and YouTube.")
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = {
                        showStartupConsentDialog = false
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                        requestNotificationPermission()
                    },
                    modifier = Modifier.testTag("accept_permissions_dialog_button")
                ) {
                    Text("Accept & Grant System Permissions")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=how+to+allow+location+permission+on+android"))
                            context.startActivity(intent)
                        }
                    ) {
                        Text("Google")
                    }
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=android+location+permission+tutorial"))
                            context.startActivity(intent)
                        }
                    ) {
                        Text("YouTube")
                    }
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = EmeraldShield,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "VaultLock",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldShield,
                                    selectedTextColor = EmeraldShield,
                                    indicatorColor = EmeraldShield.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldShield,
                                    selectedTextColor = EmeraldShield,
                                    indicatorColor = EmeraldShield.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_VAULT,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        composable(ROUTE_VAULT) {
                            VaultDashboardScreen(
                                uiState = uiState,
                                onGrantUsageAccess = openUsageAccess,
                                onGrantOverlayAccess = openOverlayPermission,
                                onActivateDeviceAdmin = activateDeviceAdmin,
                                onRequestNotificationPermission = requestNotificationPermission,
                                onRequestDefaultLinkGuard = requestDefaultLinkGuard,
                                onOpenBatteryOptimization = openBatteryOptimizationSettings,
                                onActivateVpnDnsShield = activateVpnDnsShield,
                                onSync24x7BankingHosts = { viewModel.syncAllBankingHostsNow() },
                                onLogMonthlySavings = { amountCents, note, month ->
                                    viewModel.logMonthlySavingsDeposit(amountCents, note, month)
                                },
                                onDeleteSavingsDeposit = { id ->
                                    viewModel.deleteSavingsDeposit(id)
                                }
                            )
                        }
                        composable(ROUTE_BLOCKLIST) {
                            BlockedAppsScreen(
                                uiState = uiState,
                                onGrantUsageAccess = openUsageAccess,
                                onGrantOverlayAccess = openOverlayPermission,
                                onScanInstalledBanks = { viewModel.scanInstalledBanksNow() },
                                onSetPreferredBrowser = { pkg -> viewModel.setPreferredBrowser(pkg) },
                                onRequestDefaultLinkGuard = requestDefaultLinkGuard,
                                onLaunchSafeBrowserInput = { input ->
                                    viewModel.checkInputAndLaunchThirdPartyBrowser(input)
                                },
                                onOpenExternalBrowser = { viewModel.openExternalBrowserHome() },
                                onExploreBanksOnInternet = { query, loadNextPage ->
                                    viewModel.exploreBanksOnInternet(query, loadNextPage)
                                },
                                onActivateVpnDnsShield = activateVpnDnsShield,
                                onSync24x7BankingHosts = { viewModel.syncAllBankingHostsNow() },
                                onExport24x7HostsFile = {
                                    exportHostsFileLauncher.launch("vaultlock_24_7_banking_hosts.txt")
                                },
                                onUninstallApp = { pkg -> viewModel.uninstallPhoneApp(pkg) },
                                onRequestAdminAction = { action ->
                                    viewModel.requestAdminAction(action)
                                }
                            )
                        }
                        composable(ROUTE_SECURITY) {
                            SecurityCenterScreen(
                                uiState = uiState,
                                onActivateDeviceAdmin = activateDeviceAdmin,
                                onOpenAndroidUpdate = openAndroidSoftwareUpdate,
                                onOpenBluetoothSettings = openBluetoothSettings,
                                onExportDiagnosticReport = {
                                    exportDiagnosticsLauncher.launch("vaultlock_live_diagnostics.json")
                                },
                                onRefreshTelemetry = { viewModel.refreshTelemetryNow() },
                                onRefreshNetworkSpeed = { viewModel.refreshNetworkSpeedNow() },
                                onRunLiveSpeedProbe = { viewModel.runLiveNetworkSpeedProbe() },
                                onRequestLocationPermission = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                onSync2GbCodeStore = { viewModel.sync2_5GbCodeStoreNow() },
                                onSaveFeatureCodeFile = { path, code ->
                                    viewModel.saveCustomFeatureCodeFile(path, code)
                                },
                                onDownloadUrlToStore = { url, path ->
                                    viewModel.downloadUrlInto2_5GbStore(url, path)
                                },
                                onImportDeviceFileToStore = {
                                    importFileTo2_5GbStoreLauncher.launch(arrayOf("*/*"))
                                },
                                onExport2GbVaultZip = {
                                    export2GbCodeZipLauncher.launch("vaultlock_2_5gb_download_store.zip")
                                },
                                userEmail = userEmail,
                                cloudSyncState = cloudSyncState,
                                onSyncCloudNow = { viewModel.syncVaultToCloudNow() },
                                onSignOut = onSignOut,
                                onRequestAdminAction = { action ->
                                    viewModel.requestAdminAction(action)
                                }
                            )
                        }
                        composable(ROUTE_GAMES_GEMINI) {
                            GamesAndGeminiHubScreen(
                                onOpenExternalBrowser = { viewModel.openExternalBrowserHome() }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingAction?.let { action ->
        PinChallengeDialog(
            title = action.promptTitle,
            subtitle = action.promptSubtitle,
            badgeLabel = if (action.requiresMasterPin) "Vault Master PIN" else "Separate In-App PIN",
            oneTimeWarning = if (action.requiresMasterPin) {
                "3-month cycle rotation requires your Vault Master PIN first, then a new Master PIN & Separate In-App PIN."
            } else {
                "SEPARATE IN-APP PIN REQUIRED: Cannot match your Vault Master PIN. Unlocking blocked banking apps and uninstalling VaultLock stay locked per 3 months (installing apps remains allowed)."
            },
            errorMessage = pinError,
            onDismiss = { viewModel.dismissPinChallenge() },
            onPinSubmitted = { pin -> viewModel.submitAdminPin(pin) }
        )
    }

    if (showNewCyclePinDialog) {
        ChangePinModal(
            onDismiss = { viewModel.dismissNewCyclePinDialog() },
            onNewPinsConfirmed = { newMasterPin, newSeparatePin ->
                viewModel.completeNewThreeMonthCyclePin(newMasterPin, newSeparatePin)
            }
        )
    }
}

@Composable
private fun ConfigureSeparateAppPinModal(
    errorMessage: String?,
    onClearError: () -> Unit,
    onSeparatePinConfirmed: (String) -> Boolean
) {
    var firstPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var isConfirmStep by remember { mutableStateOf(false) }
    var mismatchError by remember { mutableStateOf<String?>(null) }
    val activeError = errorMessage ?: mismatchError

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (isConfirmStep) "Confirm Separate In-App PIN" else "Set Separate In-App PIN",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "VaultLock requires a Separate 6-digit In-App PIN that is DIFFERENT from your Vault Master PIN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                PinDotsIndicator(
                    pinLength = ADMIN_PIN_LENGTH,
                    filledCount = if (isConfirmStep) confirmPin.length else firstPin.length,
                    isError = activeError != null
                )
                if (activeError != null) {
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonLock,
                        textAlign = TextAlign.Center
                    )
                }
                NumericPinPad(
                    onDigit = { digit ->
                        mismatchError = null
                        onClearError()
                        if (!isConfirmStep) {
                            if (firstPin.length < ADMIN_PIN_LENGTH) {
                                firstPin += digit
                                if (firstPin.length == ADMIN_PIN_LENGTH) {
                                    isConfirmStep = true
                                }
                            }
                        } else {
                            if (confirmPin.length < ADMIN_PIN_LENGTH) {
                                confirmPin += digit
                                if (confirmPin.length == ADMIN_PIN_LENGTH) {
                                    if (confirmPin == firstPin) {
                                        if (!onSeparatePinConfirmed(confirmPin)) {
                                            firstPin = ""
                                            confirmPin = ""
                                            isConfirmStep = false
                                        }
                                    } else {
                                        mismatchError = "Separate PINs did not match. Enter again."
                                        firstPin = ""
                                        confirmPin = ""
                                        isConfirmStep = false
                                    }
                                }
                            }
                        }
                    },
                    onBackspace = {
                        if (isConfirmStep) {
                            if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                        } else {
                            if (firstPin.isNotEmpty()) firstPin = firstPin.dropLast(1)
                        }
                    },
                    onClear = {
                        if (isConfirmStep) confirmPin = "" else firstPin = ""
                    }
                )
            }
        }
    }
}

@Composable
private fun ChangePinModal(
    onDismiss: () -> Unit,
    onNewPinsConfirmed: (newMasterPin: String, newSeparateAppPin: String) -> Boolean
) {
    var step by remember { mutableStateOf(0) } // 0: Master PIN, 1: Separate App PIN, 2: Confirm Separate
    var newMasterPin by remember { mutableStateOf("") }
    var newSeparatePin by remember { mutableStateOf("") }
    var confirmSeparatePin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = when (step) {
                        0 -> "Enter New Vault Master PIN"
                        1 -> "Enter New Separate In-App PIN"
                        else -> "Confirm New Separate PIN"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = when (step) {
                        0 -> "Step 1 of 3: Choose a new 6-digit Vault Master PIN."
                        1 -> "Step 2 of 3: Choose a DIFFERENT 6-digit Separate In-App PIN."
                        else -> "Step 3 of 3: Re-enter your new Separate In-App PIN."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                PinDotsIndicator(
                    pinLength = ADMIN_PIN_LENGTH,
                    filledCount = when (step) {
                        0 -> newMasterPin.length
                        1 -> newSeparatePin.length
                        else -> confirmSeparatePin.length
                    },
                    isError = pinError != null
                )
                if (pinError != null) {
                    Text(
                        text = pinError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonLock,
                        textAlign = TextAlign.Center
                    )
                }
                NumericPinPad(
                    onDigit = { digit ->
                        pinError = null
                        when (step) {
                            0 -> if (newMasterPin.length < ADMIN_PIN_LENGTH) {
                                newMasterPin += digit
                                if (newMasterPin.length == ADMIN_PIN_LENGTH) {
                                    step = 1
                                }
                            }
                            1 -> if (newSeparatePin.length < ADMIN_PIN_LENGTH) {
                                newSeparatePin += digit
                                if (newSeparatePin.length == ADMIN_PIN_LENGTH) {
                                    if (newSeparatePin == newMasterPin) {
                                        pinError = "Separate In-App PIN cannot match Master PIN."
                                        newSeparatePin = ""
                                    } else {
                                        step = 2
                                    }
                                }
                            }
                            else -> if (confirmSeparatePin.length < ADMIN_PIN_LENGTH) {
                                confirmSeparatePin += digit
                                if (confirmSeparatePin.length == ADMIN_PIN_LENGTH) {
                                    if (confirmSeparatePin == newSeparatePin && confirmSeparatePin != newMasterPin) {
                                        onNewPinsConfirmed(newMasterPin, newSeparatePin)
                                    } else {
                                        pinError = "Separate PINs did not match. Try again."
                                        confirmSeparatePin = ""
                                    }
                                }
                            }
                        }
                    },
                    onBackspace = {
                        when (step) {
                            0 -> if (newMasterPin.isNotEmpty()) newMasterPin = newMasterPin.dropLast(1)
                            1 -> if (newSeparatePin.isNotEmpty()) newSeparatePin = newSeparatePin.dropLast(1)
                            else -> if (confirmSeparatePin.isNotEmpty()) confirmSeparatePin = confirmSeparatePin.dropLast(1)
                        }
                    },
                    onClear = {
                        when (step) {
                            0 -> newMasterPin = ""
                            1 -> newSeparatePin = ""
                            else -> confirmSeparatePin = ""
                        }
                    }
                )
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = SovereignGold)
                }
            }
        }
    }
}
