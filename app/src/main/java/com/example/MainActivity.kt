package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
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
import com.example.cloud.VaultAuthScreen
import com.example.cloud.VaultCloudRepository
import com.example.cloud.attemptAutoSignIn
import com.example.cloud.authStateFlow
import com.example.cloud.signOutCloudAccount
import com.example.data.repository.VaultRepository
import com.example.security.PermissionSetupTarget
import com.example.security.SystemPermissionsHelper
import com.example.ui.VaultViewModel
import com.example.ui.components.ADMIN_PIN_LENGTH
import com.example.ui.components.NumericPinPad
import com.example.ui.components.PinChallengeDialog
import com.example.ui.components.PinDotsIndicator
import com.example.ui.screens.BlockedAppsScreen
import com.example.ui.screens.GamesAndGeminiHubScreen
import com.example.ui.screens.OnboardingSetupScreen
import com.example.ui.screens.SafeGoogleSearchScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.VaultDashboardScreen
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.VaultLockTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_VAULT = "vault_dashboard"
const val ROUTE_BLOCKLIST = "blocked_apps"
const val ROUTE_SEARCH = "safe_google_search"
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
    private var pendingOpenSearch by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingExternalUrl = intent?.getStringExtra(EXTRA_OPEN_BROWSER_URL)
        pendingOpenGamesHub = intent?.getBooleanExtra(EXTRA_OPEN_GAMES_HUB, false) == true
        pendingOpenSearch = intent?.getBooleanExtra(EXTRA_OPEN_SEARCH, false) == true
        setContent {
            VaultLockTheme(darkTheme = true) {
                VaultLockRoot(
                    externalUrlRequest = pendingExternalUrl,
                    onExternalUrlConsumed = { pendingExternalUrl = null },
                    openGamesHubRequest = pendingOpenGamesHub,
                    onGamesHubConsumed = { pendingOpenGamesHub = false },
                    openSearchRequest = pendingOpenSearch,
                    onSearchConsumed = { pendingOpenSearch = false }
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
        if (intent.getBooleanExtra(EXTRA_OPEN_SEARCH, false)) {
            pendingOpenSearch = true
        }
    }

    companion object {
        const val EXTRA_OPEN_BROWSER_URL = "extra_open_browser_url"
        const val EXTRA_OPEN_GAMES_HUB = "extra_open_games_hub"
        const val EXTRA_OPEN_SEARCH = "extra_open_search"
    }
}

@Composable
fun VaultLockRoot(
    externalUrlRequest: String? = null,
    onExternalUrlConsumed: () -> Unit = {},
    openGamesHubRequest: Boolean = false,
    onGamesHubConsumed: () -> Unit = {},
    openSearchRequest: Boolean = false,
    onSearchConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        VaultAuthScreen(
            onAuthSuccess = {
                // AuthStateListener updates currentUser reactively
            }
        )
    } else {
        key(user.uid) {
            val appContext = context.applicationContext
            val displayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.takeIf { it.isNotBlank() }
                ?: "VaultLock Member"
            val authenticatedViewModel: VaultViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        VaultViewModel(
                            appContext = appContext,
                            repository = VaultRepository.getInstance(appContext),
                            cloudRepository = VaultCloudRepository(
                                FirebaseFirestore.getInstance(
                                    appContext.getString(R.string.firestore_database_id)
                                )
                            ),
                            currentUserId = user.uid,
                            userDisplayName = displayName
                        )
                    }
                }
            )
            VaultLockApp(
                viewModel = authenticatedViewModel,
                onSignOutCloudAccount = {
                    signOutCloudAccount(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                },
                externalUrlRequest = externalUrlRequest,
                onExternalUrlConsumed = onExternalUrlConsumed,
                openGamesHubRequest = openGamesHubRequest,
                onGamesHubConsumed = onGamesHubConsumed,
                openSearchRequest = openSearchRequest,
                onSearchConsumed = onSearchConsumed
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultLockApp(
    viewModel: VaultViewModel,
    onSignOutCloudAccount: () -> Unit = {},
    externalUrlRequest: String? = null,
    onExternalUrlConsumed: () -> Unit = {},
    openGamesHubRequest: Boolean = false,
    onGamesHubConsumed: () -> Unit = {},
    openSearchRequest: Boolean = false,
    onSearchConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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

    if (!uiState.config.isPinConfigured) {
        OnboardingSetupScreen(
            onSetupComplete = { masterPin, separateAppPin, includeCoreBanks, enableWebBlocker ->
                viewModel.completeOnboardingSetup(
                    masterPin = masterPin,
                    separateAppPin = separateAppPin,
                    includeChimeBanksAndYahoo = includeCoreBanks,
                    enableOnlineBankingWebBlocker = enableWebBlocker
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
                route = ROUTE_SEARCH,
                label = "Search",
                selectedIcon = Icons.Filled.Search,
                unselectedIcon = Icons.Outlined.Search,
                testTag = "nav_search"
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
    var initialSearchUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(externalUrlRequest) {
        if (!externalUrlRequest.isNullOrBlank()) {
            initialSearchUrl = externalUrlRequest
            navController.navigate(ROUTE_SEARCH) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onExternalUrlConsumed()
        }
    }

    LaunchedEffect(openSearchRequest) {
        if (openSearchRequest) {
            navController.navigate(ROUTE_SEARCH) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onSearchConsumed()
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
                                onRequestNotificationPermission = requestNotificationPermission
                            )
                        }
                        composable(ROUTE_BLOCKLIST) {
                            BlockedAppsScreen(
                                uiState = uiState,
                                onGrantUsageAccess = openUsageAccess,
                                onGrantOverlayAccess = openOverlayPermission,
                                onScanInstalledBanks = { viewModel.scanInstalledBanksNow() },
                                onRequestAdminAction = { action ->
                                    viewModel.requestAdminAction(action)
                                }
                            )
                        }

                        composable(ROUTE_SEARCH) {
                            SafeGoogleSearchScreen(
                                config = uiState.config,
                                initialUrl = initialSearchUrl,
                                onBlockedAttempt = { target, url, isSearchQuery, shouldAutoLearn, habitCategory ->
                                    viewModel.recordSafeSearchBlockedAttempt(
                                        targetLabel = target,
                                        url = url,
                                        isSearchQuery = isSearchQuery,
                                        shouldAutoLearn = shouldAutoLearn,
                                        habitCategory = habitCategory
                                    )
                                }
                            )
                        }

                        composable(ROUTE_SECURITY) {
                            SecurityCenterScreen(
                                uiState = uiState,
                                onActivateDeviceAdmin = activateDeviceAdmin,
                                onOpenAndroidUpdate = openAndroidSoftwareUpdate,
                                onOpenBluetoothSettings = openBluetoothSettings,
                                onRequestAdminAction = { action ->
                                    viewModel.requestAdminAction(action)
                                },
                                onSignOutCloudAccount = onSignOutCloudAccount
                            )
                        }
                        composable(ROUTE_GAMES_GEMINI) {
                            GamesAndGeminiHubScreen(
                                onOpenSafeSearch = {
                                    navController.navigate(ROUTE_SEARCH) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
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
                "2-year cycle rotation requires your Vault Master PIN first, then a new Master PIN & Separate In-App PIN."
            } else {
                "SEPARATE IN-APP PIN REQUIRED: Cannot match your Vault Master PIN. Unlocking/uninstalling stays blocked during the 2-year term."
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
                viewModel.completeNewTwoYearCyclePin(newMasterPin, newSeparatePin)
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
