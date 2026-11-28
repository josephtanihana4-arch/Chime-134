package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.SecurityEventEntity
import com.example.data.repository.VaultRepository
import com.example.ui.PendingAdminAction
import com.example.ui.VaultUiState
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
    onUninstallVaultLock: () -> Unit = {},
    onRequestAdminAction: (PendingAdminAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val config = uiState.config
    val sys = uiState.systemStatus
    val eventDateFormatter = remember { SimpleDateFormat("MMM dd • HH:mm:ss", Locale.getDefault()) }
    val cycleDateFormatter = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Dual Separate PIN & Sealed 2-Year Lock Status Card
        item {
            val isSealed = config.isUnlockForbiddenInTwoYearUnit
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
                                text = if (isSealed) "2Y SEALED" else "COMPLETE",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = if (config.isTwoYearTermComplete) {
                            "Your 2-year lock term is complete. You may initialize a new Vault Master PIN and Separate In-App PIN."
                        } else {
                            "Separate In-App PIN is distinct from your Vault Master PIN. Unlocking blocked banking apps is locked until ${cycleDateFormatter.format(Date(config.lockEndMillis))}. Installing and uninstalling apps on your phone remains allowed."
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
                                text = "Requires Separate In-App PIN for banking lock controls. Installing and uninstalling apps stays allowed.",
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
                        title = "Banking Shield & Admin Guard",
                        subtitle = "Protects against blocked banking apps while keeping Android Settings, Device Admin deactivation, App Info, and installer/uninstaller popups open.",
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
                        title = "Zero-Slowdown Banking DNS VPN (/32)",
                        subtitle = "Routes only DNS queries (10.111.222.2/32) to resolve banking domains to 127.0.0.1 while mobile data and Wi-Fi run natively at full speed.",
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
                        title = "Google Research Engineering & AI Studio Blocker",
                        subtitle = "Blocks Google Research (research.google, colab), DeepMind, Labs, AI Studio, and Vertex AI links routed through DNS-Only VPN, Link Guard & Play Store browsers with zero simulation.",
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
                        title = "Auto-Lock Itself Per 2 Years",
                        subtitle = "Automatically re-arms VaultLock into the next 2-year cycle when the current 2-year term completes.",
                        checked = config.autoRelockEveryTwoYears,
                        testTag = "switch_auto_relock_2y",
                        onToggle = {
                            onRequestAdminAction(
                                PendingAdminAction.SetAutoRelockEveryTwoYears(!config.autoRelockEveryTwoYears)
                            )
                        }
                    )
                }
            }
        }

        // Device Admin & Real Android OS Uninstall Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (sys.deviceAdminActive) EmeraldShield.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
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
                            tint = if (sys.deviceAdminActive) EmeraldShield else SovereignGold
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Device Admin & App Uninstall",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (sys.deviceAdminActive) {
                                    "Device Admin is active. You can deactivate Device Admin or uninstall VaultLock anytime via Android OS."
                                } else {
                                    "Device Admin is inactive. You can uninstall VaultLock anytime via Android Settings or the button below."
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
                            border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = SovereignGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Deactivate Device Admin",
                                color = SovereignGold,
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
                                text = "Enable Device Admin (Optional)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onUninstallVaultLock,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("uninstall_vaultlock_button"),
                        border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.6f)),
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
                            text = "Uninstall VaultLock from Phone",
                            color = CrimsonLock,
                            style = MaterialTheme.typography.labelLarge
                        )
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
                        text = "2-Year Cycle & PIN Tasks",
                        style = MaterialTheme.typography.titleMedium
                    )

                    OutlinedButton(
                        onClick = { onRequestAdminAction(PendingAdminAction.StartNextTwoYearPinCycle) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("change_admin_pin_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = if (config.isTwoYearTermComplete) EmeraldShield else SovereignGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (config.isTwoYearTermComplete) {
                                "Issue Next 2-Year Master & Separate PINs"
                            } else {
                                "PINs Locked Until 2-Year Cycle Ends"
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
                        onClick = { onRequestAdminAction(PendingAdminAction.ExtendLockTwoYears) },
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
                        Text("Extend Lock +2 Years", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        // Visual App Guide Card (Bundled APK Guide Pictures)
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
                            imageVector = Icons.Default.MenuBook,
                            contentDescription = null,
                            tint = SovereignGold
                        )
                        Column {
                            Text(
                                text = "Visual App & README Guide",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Step-by-step illustrated architecture built directly into VaultLock.apk.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    GuidePictureStep(
                        drawableRes = R.drawable.img_guide_setup_shield,
                        title = "1. Setup & 2-Year Sealed Shield",
                        caption = "Arm separate Master & In-App PINs, Usage Access, Overlay Shield, and Device Admin to seal banking protection."
                    )
                    GuidePictureStep(
                        drawableRes = R.drawable.img_guide_internet_explorer,
                        title = "2. Internet Bank Explorer & Third-Party Browsers",
                        caption = "Explores FDIC, Wikidata & live HTTPS portals (including Chime) into Forbidden Sites without DNS/VPN, routing safe traffic to any Play Store browser."
                    )
                    GuidePictureStep(
                        drawableRes = R.drawable.img_guide_habit_learning,
                        title = "3. Zero-Paste Clipboard & 1-Time Habit Lock",
                        caption = "Detects copied or opened bank login portals once, blocks repeats across links & APKs, and syncs habits via Firebase."
                    )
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
private fun GuidePictureStep(
    drawableRes: Int,
    title: String,
    caption: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = SovereignGold
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
