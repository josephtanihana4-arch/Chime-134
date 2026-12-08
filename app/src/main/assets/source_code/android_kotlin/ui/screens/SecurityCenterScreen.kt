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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.SecurityEventEntity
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
    onSync1GbCodeStore: () -> Unit = {},
    onRequestAdminAction: (PendingAdminAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val config = uiState.config
    val sys = uiState.systemStatus
    val eventDateFormatter = remember { SimpleDateFormat("MMM dd • HH:mm:ss", Locale.getDefault()) }
    val cycleDateFormatter = remember { SimpleDateFormat("EEE MMM dd • h:mm a", Locale.getDefault()) }
    var showCodeExplorer by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Dual Separate PIN & Sealed 12-Hourly Lock Status Card
        item {
            val isSealed = config.isUnlockForbiddenInTwelveHourUnit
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
                                text = if (isSealed) "12H SEALED" else "COMPLETE",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = if (config.isTwelveHourTermComplete) {
                            "Your 12-hour lock window is complete (12-hourly auto-lock starting Monday 9:00 PM is ${if (config.autoRelockEveryTwelveHours) "armed" else "off"}). You may initialize a new Vault Master PIN and Separate In-App PIN."
                        } else {
                            "Separate In-App PIN is distinct from your Vault Master PIN. Unlocking blocked banking apps and uninstalling VaultLock itself are blocked until ${cycleDateFormatter.format(Date(config.lockEndMillis))} (12-hourly terms starting Monday 9:00 PM). Installing apps remains allowed."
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
                                text = "Requires Separate In-App PIN. VaultLock blocks self-uninstall & auto-locks every 12h (starting Monday 9:00 PM).",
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
                        title = "Self-Uninstall & Tamper Guard",
                        subtitle = "Blocks uninstalling VaultLock, Device Admin deactivation, and force-stopping during the 12-hourly lock (Monday 9:00 PM schedule) while keeping app installs, Software Updates, and Bluetooth open.",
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
                        subtitle = "Blocks Google AI Studio (aistudio.google.com), Google Research, Play Store AI building apps (ChatGPT, Claude, Replit, Cursor, Lovable, Bolt, Perplexity, etc.), and AI building websites (v0.dev, bolt.new, replit.com, lovable.dev, windsurf.ai, etc.) via DNS-Only VPN, 127.0.0.1 hosts, Usage Access & Link Guard.",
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
                        title = "Auto-Lock Itself Per 12 Hours (Mon 9 PM)",
                        subtitle = "Automatically re-arms VaultLock into the next 12-hour window starting 9:00 PM every Monday.",
                        checked = config.autoRelockEveryTwelveHours,
                        testTag = "switch_auto_relock_12h",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetAutoRelockEveryTwelveHours(!config.autoRelockEveryTwelveHours)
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
                                    "Active: Uninstalling VaultLock is blocked by Android DevicePolicyManager on your 12-hourly Monday 9:00 PM lock."
                                } else {
                                    "Activate Device Admin so VaultLock cannot be uninstalled during the 12-hourly lock term."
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
                                text = if (config.isUnlockForbiddenInTwelveHourUnit) {
                                    "Self-Uninstall Blocked Until 12-Hour Slot Ends"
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
                        text = "12-Hourly Cycle (Mon 9:00 PM) & PIN Tasks",
                        style = MaterialTheme.typography.titleMedium
                    )

                    OutlinedButton(
                        onClick = { onRequestAdminAction(PendingAdminAction.StartNextTwelveHourPinCycle) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("change_admin_pin_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = if (config.isTwelveHourTermComplete) EmeraldShield else SovereignGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (config.isTwelveHourTermComplete) {
                                "Issue Next 12-Hour Master & Separate PINs"
                            } else {
                                "PINs Locked Until 12-Hour Slot Ends"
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
                        Text("Check Android Software Update", color = EmeraldShield)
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
                        Text("Open Bluetooth Settings", color = EmeraldShield)
                    }

                    OutlinedButton(
                        onClick = { onRequestAdminAction(PendingAdminAction.ExtendLockTwelveHours) },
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
                        Text("Extend Lock +12 Hours", color = MaterialTheme.colorScheme.onSurface)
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

        // Real-Time Network & Wi-Fi Telemetry Card (Location-Free)
        item {
            val tel = uiState.deviceTelemetry
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("network_telemetry_card")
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
                                text = "Real-Time Network & Wi-Fi Telemetry",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Live ConnectivityManager status with zero GPS or personal location tracking.",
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
                                label = "Connection Type",
                                value = tel.networkType
                            )
                            TelemetryRow(
                                label = "Wi-Fi Link",
                                value = tel.wifiState
                            )
                            TelemetryRow(
                                label = "Internet Reachable",
                                value = if (tel.isConnected) "Active" else "Offline"
                            )
                            TelemetryRow(
                                label = "Metered Network",
                                value = if (tel.isMetered) "Yes (Cellular / Metered)" else "No (Unmetered)"
                            )
                            TelemetryRow(
                                label = "Personal Location",
                                value = "Disabled & Removed"
                            )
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
                        Text("Refresh Network Telemetry Now", color = SovereignGold)
                    }
                }
            }
        }

        // 1 GB Persistent Code Storage Vault Card
        item {
            val store = uiState.codeStoreStatus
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
                                text = "1 GB Persistent Code Storage Vault",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Stores full project codebase in high-capacity internal app storage.",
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
                                label = "Allocated Storage Capacity",
                                value = "1,024 MB (1.00 GB)"
                            )
                            TelemetryRow(
                                label = "Stored Code Files",
                                value = "${store.fileCount} files (${store.usedKb} KB)"
                            )
                            TelemetryRow(
                                label = "Remaining Store Capacity",
                                value = "${store.freeMb} MB free"
                            )
                            TelemetryRow(
                                label = "Storage Status",
                                value = if (store.isSynced) "100% Persisted On-Device" else "Ready to Sync (0 files stored)"
                            )
                        }
                    }

                    Button(
                        onClick = onSync1GbCodeStore,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (store.isSynced) EmeraldShield else SovereignGold,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_1gb_code_store_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val totalBundled = uiState.embeddedCodeInventory.totalFiles.coerceAtLeast(104)
                        Text(if (store.isSynced) "Re-Sync All $totalBundled Files to 1GB Store" else "Store All $totalBundled Files in 1GB Storage Vault")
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
                            text = "12H Bank Lock (Mon 9 PM): Cycle #${config.lockCycleNumber} • 3M CalABLE Lock: Cycle #${config.calAbleLockCycleNumber} • Hosts Domains: ${config.hostsDomainCount}",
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
                        text = "Policy check: VaultLock self-uninstall is ${if (config.isUnlockForbiddenInTwelveHourUnit) "BLOCKED" else "COMPLETE"}, while installing & uninstalling other apps and system popups stay 100% open.",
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
