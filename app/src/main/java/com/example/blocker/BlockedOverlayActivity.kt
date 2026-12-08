package com.example.blocker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.MainActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.repository.VaultRepository
import com.example.security.SecurityPrefs
import com.example.security.SystemPermissionsHelper
import com.example.ui.components.PinChallengeDialog
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.DeepVaultNavy
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.VaultLockTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BlockedOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blockedPackage = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        val blockedAppName = intent.getStringExtra(EXTRA_BLOCKED_APP_NAME) ?: "Protected App"
        val isTamperShield = intent.getBooleanExtra(EXTRA_IS_TAMPER_SHIELD, false)
        val isInstallGuard = intent.getBooleanExtra(EXTRA_IS_INSTALL_GUARD, false)
        val isWebShield = intent.getBooleanExtra(EXTRA_IS_WEB_SHIELD, false)
        val isCalAbleShield = intent.getBooleanExtra(EXTRA_IS_CALABLE_SHIELD, false)

        val repository = VaultRepository.getInstance(this)

        setContent {
            VaultLockTheme(darkTheme = true) {
                BackHandler {
                    navigateToDeviceHome()
                }
                BlockedShieldScreen(
                    blockedAppName = blockedAppName,
                    blockedPackage = blockedPackage,
                    isTamperShield = isTamperShield,
                    isInstallGuard = isInstallGuard,
                    isWebShield = isWebShield,
                    isCalAbleShield = isCalAbleShield,
                    repository = repository,
                    onGoHome = { navigateToDeviceHome() },
                    onOpenAndroidUpdate = {
                        repository.securityPrefs.grantSoftwareUpdateGraceWindow()
                        try {
                            startActivity(SystemPermissionsHelper.createSystemUpdateSettingsIntent(this))
                        } catch (_: Exception) {
                        }
                        finish()
                    },
                    onOpenBluetoothSettings = {
                        repository.securityPrefs.grantBluetoothGraceWindow()
                        try {
                            startActivity(SystemPermissionsHelper.createBluetoothSettingsIntent())
                        } catch (_: Exception) {
                        }
                        finish()
                    },
                    onAdminAuthorized = {
                        if (isTamperShield || isInstallGuard) {
                            repository.securityPrefs.grantSettingsGraceWindow(45_000L)
                        }
                        if (blockedPackage.isNotBlank()) {
                            repository.securityPrefs.grantTempAppOverride(blockedPackage, 90_000L)
                        }
                        finish()
                    },
                    onOpenGamesHub = {
                        val gamesIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            putExtra(MainActivity.EXTRA_OPEN_GAMES_HUB, true)
                        }
                        runCatching { startActivity(gamesIntent) }
                        finish()
                    },
                    onOpenExternalBrowser = {
                        val preferred = repository.securityPrefs.getConfig().preferredBrowserPackage
                        SystemPermissionsHelper.launchThirdPartyBrowser(
                            context = this,
                            targetUrl = "https://www.google.com",
                            preferredPackage = preferred
                        )
                        finish()
                    }
                )
            }
        }
    }

    private fun navigateToDeviceHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
        finishAndRemoveTask()
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_BLOCKED_APP_NAME = "extra_blocked_app_name"
        const val EXTRA_IS_TAMPER_SHIELD = "extra_is_tamper_shield"
        const val EXTRA_IS_INSTALL_GUARD = "extra_is_install_guard"
        const val EXTRA_IS_WEB_SHIELD = "extra_is_web_shield"
        const val EXTRA_IS_CALABLE_SHIELD = "extra_is_calable_shield"
    }
}

@Composable
private fun BlockedShieldScreen(
    blockedAppName: String,
    blockedPackage: String,
    isTamperShield: Boolean,
    isInstallGuard: Boolean,
    isWebShield: Boolean,
    isCalAbleShield: Boolean,
    repository: VaultRepository,
    onGoHome: () -> Unit,
    onOpenAndroidUpdate: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onAdminAuthorized: () -> Unit,
    onOpenGamesHub: () -> Unit,
    onOpenExternalBrowser: () -> Unit
) {
    val config = remember { repository.securityPrefs.getConfig() }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val dateFormatter = remember(isCalAbleShield) {
        SimpleDateFormat(
            if (isCalAbleShield) "MMM dd, yyyy" else "EEE MMM dd • h:mm a",
            Locale.getDefault()
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val targetEndMillis = if (isCalAbleShield && config.calAbleLockEndMillis > 0L) {
        config.calAbleLockEndMillis
    } else {
        config.lockEndMillis
    }
    val remainingMs = (targetEndMillis - nowMillis).coerceAtLeast(0L)
    val daysLeft = remainingMs / (1000L * 60 * 60 * 24)
    val hoursLeft = (remainingMs / (1000L * 60 * 60)) % 24
    val minsLeft = (remainingMs / (1000L * 60)) % 60

    val isHighAlert = isTamperShield || isInstallGuard || isWebShield || isCalAbleShield
    val accentColor = if (isHighAlert) CrimsonLock else SovereignGold
    val isPinUsedUp = config.isOneTimePinConsumed
    val isSealed = config.isUnlockForbiddenInTwelveHourUnit ||
        (isCalAbleShield && config.isCalAbleUnlockForbiddenInThreeMonthUnit)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianVoid,
                        DeepVaultNavy,
                        if (isHighAlert) Color(0xFF220B12) else Color(0xFF0A1D1B)
                    )
                )
            )
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
                modifier = Modifier.size(92.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isHighAlert) Icons.Default.WarningAmber else Icons.Default.Lock,
                        contentDescription = "Blocked by VaultLock",
                        tint = accentColor,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = when {
                        isCalAbleShield -> "CALABLE & GOV SAVINGS 3-MONTH SHIELD"
                        isWebShield && (blockedAppName.contains("Google Research", ignoreCase = true) ||
                            blockedAppName.contains("AI Studio", ignoreCase = true)) -> "GOOGLE RESEARCH & AI ENGINEERING SHIELD"
                        isWebShield -> "ONLINE & PREPAID BANKING WEB SHIELD"
                        isTamperShield -> "VAULTLOCK SELF-UNINSTALL & 12-HOUR LOCK SHIELD"
                        else -> "RESTRICTED ACCESS LOCKED"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = blockedAppName,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = when {
                        isCalAbleShield ->
                            "CalABLE and government ABLE savings account apps and portals (calable.ca.gov, mycalable.com, treasurer.ca.gov/calable, treasurydirect.gov, savewithable.com) are enforced in a recurring 3-month lock unit across DNS VPN, Link Guard, and Usage Access."
                        isWebShield && (blockedAppName.contains("Google Research", ignoreCase = true) ||
                            blockedAppName.contains("AI Studio", ignoreCase = true)) ->
                            "Google Research Engineering, DeepMind, Labs, AI Studio, and experimental AI engineering features are detected and blocked during your 12-hourly savings lock (Monday 9:00 PM schedule). General research and video websites remain open."
                        isWebShield ->
                            "Online banking, banking institutions, forbidden bank searches, and learned bank login portals are blocked across VaultLock's Zero-Slowdown DNS-Only VPN, Link Guard, and Play Store third-party browsers (zero built-in browser). VaultLock learns banking habits in 1 try and blocks every repeat automatically."
                        isTamperShield ->
                            "Uninstalling VaultLock, deactivating Device Admin, force-stopping, and tamper-sensitive Android Settings are blocked during your 12-hourly lock term (starting Monday 9:00 PM). Installing apps, Software Updates, and Bluetooth remain open."
                        else ->
                            "Access to this banking institution, prepaid bank, or recovery email app is blocked during your 12-hourly vault window (starting Monday 9:00 PM). Installing apps remains allowed."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isCalAbleShield) {
                                "3-MONTH CALABLE & GOV SAVINGS UNIT • CYCLE #${config.calAbleLockCycleNumber}"
                            } else {
                                "12-HOURLY BANK & PREPAID LOCK (MON 9:00 PM)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldShield
                        )
                    }
                    Text(
                        text = if (remainingMs > 0L) {
                            if (daysLeft > 0L) {
                                "${daysLeft}d ${hoursLeft}h ${minsLeft}m remaining"
                            } else {
                                "${hoursLeft}h ${minsLeft}m remaining"
                            }
                        } else if (isCalAbleShield) {
                            "3-Month CalABLE Unit Complete"
                        } else {
                            "12-Hour Lock Term Complete"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (targetEndMillis > 0L) {
                        Text(
                            text = if (isCalAbleShield) {
                                "Auto-locks per 3 months until ${dateFormatter.format(Date(targetEndMillis))}"
                            } else {
                                "12h window (Mon 9:00 PM schedule) until ${dateFormatter.format(Date(targetEndMillis))}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (blockedPackage.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = blockedPackage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onGoHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("overlay_go_home_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldShield,
                    contentColor = ObsidianVoid
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Return to Safe Home",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onOpenExternalBrowser,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("overlay_open_external_browser_button"),
                border = BorderStroke(1.dp, EmeraldShield),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldShield)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = EmeraldShield
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Open Play Store Browser",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = onOpenGamesHub,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("overlay_open_games_hub_button"),
                border = BorderStroke(1.dp, SovereignGold),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SovereignGold)
            ) {
                Icon(
                    imageVector = Icons.Default.SportsEsports,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = SovereignGold
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Play Focus Games & Brain Training",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isTamperShield) {
                OutlinedButton(
                    onClick = onOpenAndroidUpdate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("overlay_open_android_update_button"),
                    border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = EmeraldShield,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Open Android Software Update in Settings",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldShield
                    )
                }

                OutlinedButton(
                    onClick = onOpenBluetoothSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("overlay_open_bluetooth_settings_button"),
                    border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bluetooth,
                        contentDescription = null,
                        tint = EmeraldShield,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Open Bluetooth Settings",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldShield
                    )
                }
            }

            if (isSealed) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CrimsonLock.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            isCalAbleShield && targetEndMillis > 0L ->
                                "3-MONTH CALABLE LOCK SEALED: Access to CalABLE & government savings portals/apps is blocked until ${dateFormatter.format(Date(targetEndMillis))} (auto-locks per 3 months)."
                            isCalAbleShield ->
                                "3-MONTH CALABLE LOCK SEALED: Access to CalABLE & government savings portals/apps is blocked for the full 3-month unit (auto-locks per 3 months)."
                            targetEndMillis > 0L ->
                                "12-HOUR LOCK SEALED: Unlocking blocked banking apps or uninstalling VaultLock is blocked until ${dateFormatter.format(Date(targetEndMillis))} (12-hourly schedule starting Mon 9:00 PM)."
                            else ->
                                "12-HOUR LOCK SEALED: Unlocking blocked banking apps or uninstalling VaultLock is blocked for the full 12-hour unit (starting Mon 9:00 PM)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonLock,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                OutlinedButton(
                    onClick = {
                        pinError = null
                        showPinDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("overlay_admin_override_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = SovereignGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Verify Separate In-App PIN",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showPinDialog && !isSealed) {
        PinChallengeDialog(
            title = "Verify Separate In-App PIN",
            subtitle = "Enter your Separate In-App PIN (cannot match your Vault Master PIN).",
            badgeLabel = "Separate In-App PIN",
            errorMessage = pinError,
            onDismiss = { showPinDialog = false },
            onPinSubmitted = { pin ->
                scope.launch {
                    val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        repository.securityPrefs.verifySeparateAppPin(pin)
                    }
                    when (result) {
                        SecurityPrefs.PinCheckResult.Success -> {
                            repository.logSecurityEvent(
                                eventType = VaultRepository.EVENT_ADMIN_OVERRIDE,
                                title = "Post-12-Hour Separate PIN Verified",
                                detail = "Separate In-App PIN verified after 12-hour lock completion for $blockedAppName.",
                                packageName = blockedPackage
                            )
                            showPinDialog = false
                            onAdminAuthorized()
                        }
                        SecurityPrefs.PinCheckResult.SamePinRejected -> {
                            pinError = "Enter your Separate In-App PIN (Vault Master PIN is not accepted here)."
                        }
                        SecurityPrefs.PinCheckResult.OneTimePinAlreadyConsumed -> {
                            pinError = "Unlocking is sealed during the 12-hour lock unit."
                        }
                        is SecurityPrefs.PinCheckResult.Invalid -> {
                            pinError = "Incorrect Separate PIN. ${result.remainingBeforeLockout} attempts before cooldown."
                        }
                        is SecurityPrefs.PinCheckResult.LockedOut -> {
                            pinError = "Too many failed attempts. Locked for ${result.remainingSeconds}s."
                        }
                    }
                }
            }
        )
    }
}
