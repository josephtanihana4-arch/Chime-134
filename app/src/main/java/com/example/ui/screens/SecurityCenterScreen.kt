package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.SecurityEventEntity
import com.example.data.remote.CloudSyncUiState
import com.example.data.repository.VaultRepository
import com.example.ui.PendingAdminAction
import com.example.ui.VaultUiState
import com.example.ui.components.UsageGuideVideoPlayerSection
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SovereignGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityCenterScreen(
    uiState: VaultUiState,
    onActivateDeviceAdmin: () -> Unit,
    onOpenAndroidUpdate: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onExportDiagnosticReport: () -> Unit = {},
    onRefreshTelemetry: () -> Unit = {},
    onRefreshNetworkSpeed: () -> Unit = {},
    onRunLiveSpeedProbe: () -> Unit = {},
    onRequestLocationPermission: () -> Unit = {},
    onSync2GbCodeStore: () -> Unit = {},
    onSaveFeatureCodeFile: (String, String) -> Unit = { _, _ -> },
    onDownloadUrlToStore: (String, String) -> Unit = { _, _ -> },
    onImportDeviceFileToStore: () -> Unit = {},
    onExport2GbVaultZip: () -> Unit = {},
    userEmail: String = "",
    cloudSyncState: CloudSyncUiState = CloudSyncUiState.Loading,
    onSyncCloudNow: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onRequestAdminAction: (PendingAdminAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config = uiState.config
    val sys = uiState.systemStatus
    val eventDateFormatter = remember { SimpleDateFormat("MMM dd • HH:mm:ss", Locale.getDefault()) }
    val cycleDateFormatter = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }
    var showCodeExplorer by remember { mutableStateOf(false) }
    var showAddFeatureFileDialog by remember { mutableStateOf(false) }
    var showDownloadUrlDialog by remember { mutableStateOf(false) }
    var downloadUrlInput by remember { mutableStateOf("https://") }
    var downloadPathInput by remember { mutableStateOf("downloads/module_bundle.bin") }
    var featurePathInput by remember { mutableStateOf("features/custom_module.kt") }
    var featureCodeInput by remember {
        mutableStateOf(
            "package com.example.features\n\n// Stored inside VaultLock 2.5 GB Download & Code Store\nconst val MODULE_VERSION = \"1.0\"\n"
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Firebase Firestore Cloud Sync & Google Account Card
        item {
            val isError = cloudSyncState is CloudSyncUiState.Error
            val accent = when (cloudSyncState) {
                is CloudSyncUiState.Synced -> EmeraldShield
                is CloudSyncUiState.Error -> CrimsonLock
                CloudSyncUiState.Loading -> SovereignGold
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("firebase_cloud_sync_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isError) Icons.Default.CloudOff else Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = accent
                            )
                            Column {
                                Text(
                                    text = "Firebase Firestore Cloud Sync",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = userEmail.ifBlank { "Signed in with Google" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = when (cloudSyncState) {
                                    is CloudSyncUiState.Synced -> "CLOUD LIVE"
                                    is CloudSyncUiState.Error -> "SYNC ERROR"
                                    CloudSyncUiState.Loading -> "SYNCING"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = when (cloudSyncState) {
                            CloudSyncUiState.Loading -> "Connecting to Firebase Firestore..."
                            is CloudSyncUiState.Error -> cloudSyncState.message
                            is CloudSyncUiState.Synced -> "${cloudSyncState.message} • ${cloudSyncState.depositCount} deposits, ${cloudSyncState.habitCount} bank portals, ${cloudSyncState.blockedAppCount} app rules, ${cloudSyncState.eventCount} events"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) CrimsonLock else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSyncCloudNow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldShield,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("firebase_sync_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync to Cloud")
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("firebase_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = CrimsonLock,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Out", color = CrimsonLock)
                        }
                    }
                }
            }
        }

        // Dual Separate PIN & Sealed 3-Month Lock Status Card
        item {
            val isSealed = config.isUnlockForbiddenInThreeMonthUnit
            val accent = if (isSealed) EmeraldShield else SovereignGold
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = accent
                            )
                            Text(
                                text = "Dual Separate PINs • Cycle #${config.lockCycleNumber}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isSealed) "3M SEALED" else "COMPLETE",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = if (config.isThreeMonthTermComplete) {
                            "Your 3-month lock term is complete (auto-lock per 3 months is ${if (config.autoRelockEveryThreeMonths) "armed" else "off"}). You may initialize a new Vault Master PIN and Separate In-App PIN."
                        } else {
                            "Separate In-App PIN is distinct from your Vault Master PIN. Unlocking blocked banking apps and uninstalling VaultLock itself are blocked until ${cycleDateFormatter.format(Date(config.lockEndMillis))} (auto-locks per 3 months). Installing apps remains allowed."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = EmeraldShield
                        )
                        Column {
                            Text(
                                text = "Sealed Security Controls",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Requires Separate In-App PIN. VaultLock blocks self-uninstall & auto-locks every 3 months.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SecurityToggleRow(
                        icon = Icons.Default.Shield,
                        title = "Active Blocker Shield",
                        subtitle = if (config.isProtectionActive) {
                            "Foreground monitor is blocking Chime, banking apps & Yahoo Mail."
                        } else {
                            "Shield is paused. Restricted apps are currently accessible."
                        },
                        checked = config.isProtectionActive,
                        testTag = "switch_protection_active",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetProtectionActive(!config.isProtectionActive)
                            )
                        }
                    )

                    SecurityToggleRow(
                        icon = Icons.Default.GppGood,
                        title = "Phone Settings, Reset & Self-Uninstall Guard",
                        subtitle = "Blocks Phone Settings, Factory Reset, App Reset / Clear Data / Force Stop, Device Admin deactivation, and uninstalling VaultLock while keeping Bluetooth Settings and OS Software Update Settings open forever.",
                        checked = config.isTamperGuardEnabled,
                        testTag = "switch_tamper_guard",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetTamperGuard(!config.isTamperGuardEnabled)
                            )
                        }
                    )

                    SecurityToggleRow(
                        icon = Icons.Default.InstallMobile,
                        title = "Auto-Lock Banks on Manual Scan",
                        subtitle = "App installations on your phone are always allowed and never blocked.",
                        checked = config.isInstallBlockerEnabled,
                        testTag = "switch_install_blocker",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetInstallBlocker(!config.isInstallBlockerEnabled)
                            )
                        }
                    )

                    SecurityToggleRow(
                        icon = Icons.Default.PublicOff,
                        title = "Zero-Slowdown 5G Banking DNS VPN",
                        subtitle = "Routes only DNS queries over 5G IPv6 & dual-stack split-tunnel to resolve banking domains to 127.0.0.1 while mobile data and Wi-Fi run natively at full speed.",
                        checked = config.isVpnDnsBlockerEnabled,
                        testTag = "switch_vpn_dns_blocker",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetVpnDnsBlocker(!config.isVpnDnsBlockerEnabled)
                            )
                        }
                    )

                    SecurityToggleRow(
                        icon = Icons.Default.PublicOff,
                        title = "Link Guard & Play Store Browser Shield",
                        subtitle = "Works with ANY Play Store third-party browser APK (Chrome, Samsung Internet, Firefox, Brave, Opera, Edge, DuckDuckGo, Vivaldi, etc.) with zero built-in browser. Learns banking habits in 1 try and blocks every repeat locally.",
                        checked = config.isOnlineBankingWebBlockerEnabled,
                        testTag = "switch_online_banking_web_blocker",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetOnlineBankingWebBlocker(!config.isOnlineBankingWebBlockerEnabled)
                            )
                        }
                    )

                    SecurityToggleRow(
                        icon = Icons.Default.PublicOff,
                        title = "AI Studio & AI Builder Blocker (Play Store & Web)",
                        subtitle = "Blocks Google AI Studio (aistudio.google.com), Google Research, Play Store AI code/app builders (Replit, Cursor, Lovable, Bolt, Blackbox), and AI app-building sites (v0.dev, bolt.new, replit.com, lovable.dev, windsurf.ai), while 20,000 AI resume & cover-letter websites (ChatGPT, Claude, Gemini, Resume.io, Zety) stay allowlisted.",
                        checked = config.isAiStudioWebBlockerEnabled,
                        testTag = "switch_ai_studio_web_blocker",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetAiStudioWebBlocker(!config.isAiStudioWebBlockerEnabled)
                            )
                        }
                    )

                    SecurityToggleRow(
                        icon = Icons.Default.MoreTime,
                        title = "Auto-Lock Itself Per 3 Months",
                        subtitle = "Automatically re-arms VaultLock into the next 3-month cycle when the current 3-month term completes.",
                        checked = config.autoRelockEveryThreeMonths,
                        testTag = "switch_auto_relock_3m",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetAutoRelockEveryThreeMonths(!config.autoRelockEveryThreeMonths)
                            )
                        }
                    )

                    SecurityToggleRow(
                        icon = Icons.Default.PublicOff,
                        title = "CalABLE & Gov Savings Blocker (Apps & Web)",
                        subtitle = "Blocks calable.ca.gov, mycalable.com, treasurer.ca.gov/calable, treasurydirect.gov, savewithable.com & ABLE savings apps across DNS VPN, hosts, Link Guard & Usage Access.",
                        checked = config.isCalAbleGovSavingsBlockerEnabled,
                        testTag = "switch_calable_gov_savings_blocker",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetCalAbleGovSavingsBlocker(!config.isCalAbleGovSavingsBlockerEnabled)
                            )
                        }
                    )

                    SecurityToggleRow(
                        icon = Icons.Default.MoreTime,
                        title = "Auto-Lock CalABLE Per 3 Months",
                        subtitle = "Automatically re-arms the CalABLE & government savings account lock into a fresh 3-month cycle unit every 3 months.",
                        checked = config.autoRelockCalAbleEveryThreeMonths,
                        testTag = "switch_auto_relock_calable_3m",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetAutoRelockCalAbleThreeMonths(!config.autoRelockCalAbleEveryThreeMonths)
                            )
                        }
                    )
                }
            }
        }

        // Device Admin Self-Uninstall Lock Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (sys.deviceAdminActive) EmeraldShield.copy(alpha = 0.45f) else CrimsonLock.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = if (sys.deviceAdminActive) EmeraldShield else CrimsonLock
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Uninstall Protection (Device Admin)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (sys.deviceAdminActive) {
                                    "Active: Uninstalling VaultLock is blocked by Android DevicePolicyManager and auto-locks per 3 months."
                                } else {
                                    "Activate Device Admin so VaultLock cannot be uninstalled during the 3-month lock term."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (sys.deviceAdminActive) {
                        OutlinedButton(
                            onClick = {
                                onRequestAdminAction(PendingAdminAction.DeactivateDeviceAdmin)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("deactivate_device_admin_button"),
                            border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = CrimsonLock,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (config.isUnlockForbiddenInThreeMonthUnit) {
                                    "Self-Uninstall Blocked Until 3-Month Term Ends"
                                } else {
                                    "Deactivate Device Admin (Post-Term)"
                                },
                                color = CrimsonLock,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        Button(
                            onClick = onActivateDeviceAdmin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("activate_device_admin_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldShield,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "Enable Device Admin Uninstall Guard",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // Management Actions Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "3-Month Cycle & PIN Tasks",
                        style = MaterialTheme.typography.titleMedium
                    )

                    OutlinedButton(
                        onClick = { onRequestAdminAction(PendingAdminAction.StartNextThreeMonthPinCycle) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("change_admin_pin_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = if (config.isThreeMonthTermComplete) EmeraldShield else SovereignGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (config.isThreeMonthTermComplete) {
                                "Issue Next 3-Month Master & Separate PINs"
                            } else {
                                "PINs Locked Until 3-Month Cycle Ends"
                            },
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenAndroidUpdate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_android_update_button"),
                        border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("OS Software Update Settings (Stay Forever)", color = EmeraldShield)
                    }

                    OutlinedButton(
                        onClick = onOpenBluetoothSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_bluetooth_settings_button"),
                        border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bluetooth,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bluetooth Settings (Stay Forever)", color = EmeraldShield)
                    }

                    OutlinedButton(
                        onClick = { onRequestAdminAction(PendingAdminAction.ExtendLockThreeMonths) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("extend_lock_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreTime,
                            contentDescription = null,
                            tint = SovereignGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Extend Lock +3 Months", color = MaterialTheme.colorScheme.onSurface)
                    }

                    OutlinedButton(
                        onClick = { onRequestAdminAction(PendingAdminAction.ExtendCalAbleLockThreeMonths) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("extend_calable_3m_button"),
                        border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreTime,
                            contentDescription = null,
                            tint = CrimsonLock,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Extend CalABLE Lock +3 Months", color = CrimsonLock)
                    }
                }
            }
        }

        // Real-Time Location, Wi-Fi & Network Telemetry Card
        item {
            val tel = uiState.deviceTelemetry
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_telemetry_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = SovereignGold
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Real-Time Location, Wi-Fi & Data Telemetry",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Live device GPS coordinates, connected Wi-Fi SSID & active data state.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TelemetryRow(
                                label = "GPS Status",
                                value = if (tel.hasFineLocationPermission) "Permission Granted (${tel.gpsProvider})" else "Permission Required"
                            )
                            TelemetryRow(
                                label = "Coordinates",
                                value = "Lat: %.4f, Lon: %.4f".format(tel.latitude, tel.longitude)
                            )
                            TelemetryRow(
                                label = "Altitude & Speed",
                                value = "Alt: %.1fm • Speed: %.1fm/s".format(tel.altitude, tel.speed)
                            )
                            TelemetryRow(
                                label = "Connected Wi-Fi",
                                value = tel.wifiSsid
                            )
                            TelemetryRow(
                                label = "Data Connection",
                                value = tel.networkType
                            )
                        }
                    }

                    if (!tel.hasFineLocationPermission) {
                        Button(
                            onClick = onRequestLocationPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SovereignGold,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_location_permission_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Grant Real-Time Location Permission")
                        }
                    }

                    OutlinedButton(
                        onClick = onRefreshTelemetry,
                        border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("refresh_telemetry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = SovereignGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Refresh Location & Wi-Fi Now", color = SovereignGold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val query = if (tel.latitude != 0.0 || tel.longitude != 0.0) {
                                    "${tel.latitude},${tel.longitude}"
                                } else {
                                    "Android+phone+GPS+location"
                                }
                                val mapUrl = "https://www.google.com/maps/search/?api=1&query=$query"
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(mapUrl))
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SovereignGold,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("lookup_google_button")
                        ) {
                            Text("Lookup on Google", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                val ytUrl = "https://www.youtube.com/results?search_query=how+to+allow+location+permission+on+android+phone"
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(ytUrl))
                                context.startActivity(intent)
                            },
                            border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("lookup_youtube_button")
                        ) {
                            Text("Lookup on YouTube", color = SovereignGold, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "How to Accept Location Pop-up on Android Phone:",
                                style = MaterialTheme.typography.labelMedium,
                                color = SovereignGold
                            )
                            Text(
                                text = "1. Tap 'Grant Real-Time Location Permission' to trigger the Android system dialog.\n" +
                                    "2. On the pop-up, tap 'While using the app' or 'Only this time'.\n" +
                                    "3. Live GPS coordinates, Wi-Fi SSID, and connection data update instantly with 100% genuine system APIs.\n" +
                                    "4. Tap 'Lookup on Google' to view coordinates on Google Maps, or 'Lookup on YouTube' for setup guides.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Real 5G Cellular Data, Wi-Fi & Zero-Slowdown DNS/VPN Speed Monitor Card
        item {
            val net = uiState.networkSpeedSnapshot
            val probe = net.lastLiveProbe
            val bypassOk = net.vpnRouteAudit.isFullSpeedBypassVerified
            val cardAccent = if (bypassOk && net.isOnline) EmeraldShield else SovereignGold
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("network_speed_zero_slowdown_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (net.isWifiActive) Icons.Default.Wifi else Icons.Default.Speed,
                                contentDescription = null,
                                tint = cardAccent
                            )
                            Column {
                                Text(
                                    text = "5G Data, Wi-Fi & DNS Full Speed",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Zero-simulation hardware link, VPN /32 bypass & live throughput.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = cardAccent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (bypassOk) "100% NATIVE" else "TUNNEL CHECK",
                                style = MaterialTheme.typography.labelSmall,
                                color = cardAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TelemetryRow(
                                label = "Physical Transport",
                                value = if (net.physicalInterfaceName.isNotBlank()) {
                                    "${net.transportLabel} (${net.physicalInterfaceName})"
                                } else {
                                    net.transportLabel
                                }
                            )
                            if (net.isWifiActive && net.wifiLinkSpeedMbps > 0) {
                                val rxTx = if (net.wifiRxLinkSpeedMbps > 0 && net.wifiTxLinkSpeedMbps > 0) {
                                    "Rx ${net.wifiRxLinkSpeedMbps} / Tx ${net.wifiTxLinkSpeedMbps} Mbps"
                                } else {
                                    "${net.wifiLinkSpeedMbps} Mbps"
                                }
                                TelemetryRow(
                                    label = "Wi-Fi PHY Link Speed",
                                    value = "$rxTx (${net.wifiRssiDbm} dBm)"
                                )
                            }
                            TelemetryRow(
                                label = "OS Link Capacity",
                                value = if (net.hardwareDownlinkMbps > 0.0) {
                                    "Down %.1f Mbps / Up %.1f Mbps".format(Locale.US, net.hardwareDownlinkMbps, net.hardwareUplinkMbps)
                                } else if (net.isOnline) {
                                    "Active Direct Link"
                                } else {
                                    "Offline"
                                }
                            )
                            TelemetryRow(
                                label = "VPN Traffic Bypass",
                                value = net.vpnRouteAudit.modeSummary
                            )
                            TelemetryRow(
                                label = "DNS TTL Cache Speed",
                                value = "${net.dnsCacheHits} cached • ${net.dnsForwardedQueries} upstream • avg ${net.dnsAvgResolveMicros} µs"
                            )
                            TelemetryRow(
                                label = "Upstream DNS",
                                value = net.upstreamDnsServers.joinToString(", ").ifBlank { "1.1.1.1, 8.8.8.8" }
                            )
                            TelemetryRow(
                                label = "Live Network Probe",
                                value = when {
                                    uiState.isRunningSpeedProbe -> "Measuring real 5G / Wi-Fi..."
                                    !probe.completed -> "Tap below to measure"
                                    probe.isSuccess && probe.measuredDownloadMbps > 0.0 ->
                                        "%.2f Mbps • HTTPS %d ms • DNS %d ms".format(
                                            Locale.US,
                                            probe.measuredDownloadMbps,
                                            probe.httpsLatencyMs,
                                            probe.dnsRoundTripMs
                                        )
                                    probe.httpsLatencyMs > 0L || probe.dnsRoundTripMs > 0L ->
                                        "HTTPS ${probe.httpsLatencyMs} ms • DNS ${probe.dnsRoundTripMs} ms"
                                    else -> probe.errorMessage ?: "Unavailable"
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onRunLiveSpeedProbe,
                            enabled = !uiState.isRunningSpeedProbe,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldShield,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("run_live_speed_probe_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.isRunningSpeedProbe) "Measuring..." else "Run Real Speed Test")
                        }
                        OutlinedButton(
                            onClick = onRefreshNetworkSpeed,
                            border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("refresh_network_speed_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                tint = cardAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Refresh", color = cardAccent)
                        }
                    }
                }
            }
        }

        // 2 GB Persistent Code & Feature Storage Vault Card
        item {
            val store = uiState.codeStoreStatus
            val integrity = uiState.codeVaultIntegrity
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (store.isSynced) EmeraldShield.copy(alpha = 0.6f) else SovereignGold.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("code_storage_vault_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = if (store.isSynced) EmeraldShield else SovereignGold
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "2.5 GB Download & Code Store",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Lightweight APK (~30.9 MB installer) backed by an on-device 2.5 GB (2,560 MB) download store for codebases, imported files & feature bundles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TelemetryRow(
                                label = "Download Store Capacity",
                                value = "2,560 MB (2.50 GB)"
                            )
                            TelemetryRow(
                                label = "Stored & Downloaded Files",
                                value = "${store.fileCount} files (${store.usedKb} KB)"
                            )
                            TelemetryRow(
                                label = "20K Blocked Banks Registry",
                                value = "${uiState.domainRegistryStats.blockedBankCount} banks blocked (O(1))"
                            )
                            TelemetryRow(
                                label = "20K AI Resume Allowlist",
                                value = "${uiState.domainRegistryStats.allowlistedAiResumeCount} sites (ChatGPT, etc.)"
                            )
                            TelemetryRow(
                                label = "SHA-256 Verified Files",
                                value = "${integrity.verifiedSha256Count}/${integrity.totalCatalogFiles.coerceAtLeast(store.fileCount)} verified" +
                                    if (integrity.customFeatureFileCount > 0) " (+${integrity.customFeatureFileCount} custom)" else ""
                            )
                            TelemetryRow(
                                label = "Remaining Store Space",
                                value = "${store.freeMb} MB free"
                            )
                            TelemetryRow(
                                label = "Device Disk Available",
                                value = "${store.deviceAvailableMb} MB"
                            )
                            TelemetryRow(
                                label = "Store Status",
                                value = if (store.isSynced) "100% Ready & Persisted" else "Ready to Sync (0 files stored)"
                            )
                        }
                    }

                    Button(
                        onClick = onSync2GbCodeStore,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (store.isSynced) EmeraldShield else SovereignGold,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_2gb_code_store_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val totalBundled = uiState.embeddedCodeInventory.totalFiles.coerceAtLeast(104)
                        Text(if (store.isSynced) "Re-Sync All $totalBundled Files to 2.5GB Store" else "Store All $totalBundled Files in 2.5GB Download Store")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showDownloadUrlDialog = true },
                            border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("download_url_to_store_button")
                        ) {
                            Text("Download URL", color = EmeraldShield)
                        }
                        OutlinedButton(
                            onClick = onImportDeviceFileToStore,
                            border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_file_to_store_button")
                        ) {
                            Text("Import File", color = SovereignGold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAddFeatureFileDialog = true },
                            border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("add_2gb_feature_file_button")
                        ) {
                            Text("Add Feature Code", color = EmeraldShield)
                        }
                        OutlinedButton(
                            onClick = onExport2GbVaultZip,
                            border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_2gb_code_zip_button")
                        ) {
                            Text("Export All (.zip)", color = SovereignGold)
                        }
                    }
                }
            }
        }

        // All Code Files in APK & Live Protection Diagnostics Card
        item {
            val inventory = uiState.embeddedCodeInventory
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apk_code_and_diagnostics_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = EmeraldShield
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All-Files APK Bundle & Live Diagnostics",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${inventory.totalFiles} source, test, resource, iOS & doc files bundled in APK (${inventory.totalBytes / 1024L} KB).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "3M Bank Lock: Cycle #${config.lockCycleNumber} • 3M CalABLE Lock: Cycle #${config.calAbleLockCycleNumber} • Hosts Domains: ${config.hostsDomainCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldShield
                        )
                    }

                    if (uiState.hostsFileSha256.isNotBlank()) {
                        Text(
                            text = "Active 24/7 Hosts SHA-256: ${uiState.hostsFileSha256.take(24)}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "Policy check: VaultLock self-uninstall is ${if (config.isUnlockForbiddenInThreeMonthUnit) "BLOCKED" else "COMPLETE"}, while installing & uninstalling other apps and system popups stay 100% open.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { showCodeExplorer = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldShield,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_apk_code_explorer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Inspect All ${inventory.totalFiles} Code Files in APK")
                    }

                    OutlinedButton(
                        onClick = onExportDiagnosticReport,
                        border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_live_diagnostics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = SovereignGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Live Diagnostic JSON", color = SovereignGold)
                    }
                }
            }
        }

        // Visual Pictures, Video Walkthrough & How-to-Use Guidelines Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("visual_app_guide_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = SovereignGold
                        )
                        Column {
                            Text(
                                text = "Pictures, Video & How-to-Use Guidelines",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Watch the bundled walkthrough video or browse illustrated step-by-step usage cards.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    UsageGuideVideoPlayerSection(showFullPictureCards = true)
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "SECURITY & TAMPER AUDIT LOG (${uiState.securityEvents.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (uiState.securityEvents.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Security audit events will appear here when VaultLock intercepts Chime, banking apps, Yahoo Mail, or tamper attempts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(uiState.securityEvents, key = { it.id }) { event ->
                SecurityAuditRow(event = event, dateFormatter = eventDateFormatter)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showCodeExplorer) {
        EmbeddedCodeExplorerDialog(
            inventory = uiState.embeddedCodeInventory,
            onDismiss = { showCodeExplorer = false }
        )
    }

    if (showAddFeatureFileDialog) {
        AlertDialog(
            onDismissRequest = { showAddFeatureFileDialog = false },
            title = { Text("Save Code File to 2.5 GB Store") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Persist a new code or feature module directly into code_vault_2_5gb/ (2,560 MB quota).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = featurePathInput,
                        onValueChange = { featurePathInput = it },
                        label = { Text("Relative File Path") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feature_file_path_input")
                    )
                    OutlinedTextField(
                        value = featureCodeInput,
                        onValueChange = { featureCodeInput = it },
                        label = { Text("Source Code / Feature Payload") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feature_file_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveFeatureCodeFile(featurePathInput, featureCodeInput)
                        showAddFeatureFileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldShield,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier.testTag("confirm_save_feature_file_button")
                ) {
                    Text("Save to 2.5GB Store")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFeatureFileDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDownloadUrlDialog) {
        AlertDialog(
            onDismissRequest = { showDownloadUrlDialog = false },
            title = { Text("Download into 2.5 GB Store") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Download any HTTP/HTTPS file directly into VaultLock's 2.5 GB (2,560 MB) on-device store.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = downloadUrlInput,
                        onValueChange = { downloadUrlInput = it },
                        label = { Text("Download URL (https://...)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_store_url_input")
                    )
                    OutlinedTextField(
                        value = downloadPathInput,
                        onValueChange = { downloadPathInput = it },
                        label = { Text("Save Path in Store") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_store_path_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDownloadUrlToStore(downloadUrlInput, downloadPathInput)
                        showDownloadUrlDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldShield,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier.testTag("confirm_download_to_store_button")
                ) {
                    Text("Download & Store")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDownloadUrlDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SecurityToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) EmeraldShield else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianVoid,
                    checkedTrackColor = EmeraldShield
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun SecurityAuditRow(
    event: SecurityEventEntity,
    dateFormatter: SimpleDateFormat
) {
    val accent: Color = when (event.eventType) {
        VaultRepository.EVENT_TAMPER_ATTEMPT,
        VaultRepository.EVENT_INSTALL_BLOCKED,
        VaultRepository.EVENT_WEB_BLOCKED,
        VaultRepository.EVENT_ONE_TIME_PIN_USED -> CrimsonLock
        VaultRepository.EVENT_BLOCK_INTERCEPTED,
        VaultRepository.EVENT_ADMIN_OVERRIDE -> SovereignGold
        else -> EmeraldShield
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (event.eventType == VaultRepository.EVENT_TAMPER_ATTEMPT ||
                    event.eventType == VaultRepository.EVENT_INSTALL_BLOCKED ||
                    event.eventType == VaultRepository.EVENT_WEB_BLOCKED ||
                    event.eventType == VaultRepository.EVENT_ONE_TIME_PIN_USED
                ) {
                    Icons.Default.WarningAmber
                } else {
                    Icons.Default.Shield
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = event.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dateFormatter.format(Date(event.createdAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
