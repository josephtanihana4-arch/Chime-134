package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCardOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.catalog.BankingAppCatalog
import com.example.data.db.SecurityEventEntity
import com.example.data.repository.VaultRepository
import com.example.security.SecurityPrefs
import com.example.ui.VaultUiState
import com.example.ui.components.UsageGuideFullModalDialog
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SovereignGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VaultDashboardScreen(
    uiState: VaultUiState,
    onGrantUsageAccess: () -> Unit,
    onGrantOverlayAccess: () -> Unit,
    onActivateDeviceAdmin: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestDefaultLinkGuard: () -> Unit = {},
    onOpenBatteryOptimization: () -> Unit = {},
    onActivateVpnDnsShield: () -> Unit = {},
    onSync24x7BankingHosts: () -> Unit = {},
    onLogPer24HourlySavings: (amountCents: Long, note: String, periodNumber: Int) -> Unit = { _, _, _ -> },
    onDeleteSavingsDeposit: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val config = uiState.config
    val sys = uiState.systemStatus
    var showLogDepositDialog by remember { mutableStateOf(false) }
    var showUsageGuideDialog by remember { mutableStateOf(false) }
    val totalWindowMs = (config.lockEndMillis - config.lockStartMillis).coerceAtLeast(1L)
    val elapsedMs = (uiState.nowMillis - config.lockStartMillis).coerceIn(0L, totalWindowMs)
    val remainingMs = (config.lockEndMillis - uiState.nowMillis).coerceAtLeast(0L)
    val timeProgress = (elapsedMs.toFloat() / totalWindowMs.toFloat()).coerceIn(0f, 1f)

    val daysLeft = remainingMs / (1000L * 60 * 60 * 24)
    val hoursLeft = (remainingMs / (1000L * 60 * 60)) % 24
    val minsLeft = (remainingMs / (1000L * 60)) % 60
    val secsLeft = (remainingMs / 1000L) % 60

    val activeBlockedCount = uiState.blockedApps.count { it.isBlocked }
    val bankInstitutionsCount = uiState.blockedApps.count {
        it.isBlocked && it.category == BankingAppCatalog.CAT_BANK
    }
    val prepaidBanksCount = uiState.blockedApps.count {
        it.isBlocked && it.category == BankingAppCatalog.CAT_PREPAID
    }
    val onlineNeobanksCount = uiState.blockedApps.count {
        it.isBlocked && it.category == BankingAppCatalog.CAT_NEOBANK
    }
    val mondayAnchorMillis = remember(uiState.nowMillis) {
        SecurityPrefs.mostRecentMonday9PmMillis(uiState.nowMillis)
    }
    val nextMonday9PmMillis = remember(uiState.nowMillis) {
        SecurityPrefs.nextMonday9PmMillis(uiState.nowMillis)
    }
    val currentSlotInWeek = remember(uiState.nowMillis, mondayAnchorMillis) {
        (((uiState.nowMillis - mondayAnchorMillis).coerceAtLeast(0L)) / (12L * 60 * 60 * 1000L))
            .toInt()
            .coerceIn(0, 13) + 1
    }
    val currentPeriod24hIndex = (((uiState.nowMillis - mondayAnchorMillis).coerceAtLeast(0L) / 86_400_000L).toInt() + 1)
        .coerceIn(1, 7)

    val dateFormatter = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }
    val slotDateTimeFormatter = remember { SimpleDateFormat("EEE MMM dd • h:mm a", Locale.getDefault()) }
    val slotTimeOnlyFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val eventFormatter = remember { SimpleDateFormat("MMM dd • HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Quick Access Pic & Video How-To Guidelines Banner
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayCircle,
                            contentDescription = null,
                            tint = SovereignGold,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Pictures, Video & How-to-Use Guide",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Watch the 25s walkthrough & 5 step-by-step usage pictures.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showUsageGuideDialog = true },
                        border = BorderStroke(1.dp, SovereignGold),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_open_video_guide_button")
                    ) {
                        Text("Watch & Read", color = SovereignGold)
                    }
                }
            }
        }

        // Hero 12-Hourly Monday 9:00 PM Vault Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_vault_banner),
                    contentDescription = "12-Hourly Bank and Prepaid Lock Header",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    ObsidianVoid.copy(alpha = 0.55f),
                                    ObsidianVoid.copy(alpha = 0.94f)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isFullyArmed = config.isProtectionActive && sys.isCoreBlockingReady && sys.deviceAdminActive
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = when {
                                isFullyArmed -> EmeraldShield.copy(alpha = 0.18f)
                                config.isProtectionActive -> SovereignGold.copy(alpha = 0.18f)
                                else -> CrimsonLock.copy(alpha = 0.18f)
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isFullyArmed -> EmeraldShield
                                    config.isProtectionActive -> SovereignGold
                                    else -> CrimsonLock
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFullyArmed) Icons.Default.Shield else Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = when {
                                        isFullyArmed -> EmeraldShield
                                        config.isProtectionActive -> SovereignGold
                                        else -> CrimsonLock
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when {
                                        isFullyArmed -> "ARMORED & LOCKED"
                                        config.isProtectionActive -> "FINISH OS PERMISSIONS"
                                        else -> "SHIELD PAUSED"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.08f)
                        ) {
                            Text(
                                text = "Cycle #${config.lockCycleNumber} • 12h #$currentSlotInWeek/14",
                                style = MaterialTheme.typography.labelMedium,
                                color = SovereignGold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (config.autoRelockEveryTwelveHours) {
                                "12-HOURLY LOCK • STARTS MONDAY 9:00 PM"
                            } else {
                                "12-HOUR BANK & PREPAID LOCK COUNTDOWN"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (remainingMs > 0L) {
                                if (daysLeft > 0L) {
                                    "${daysLeft}d  ${"%02d".format(hoursLeft)}h  ${"%02d".format(minsLeft)}m  ${"%02d".format(secsLeft)}s"
                                } else {
                                    "${"%02d".format(hoursLeft)}h  ${"%02d".format(minsLeft)}m  ${"%02d".format(secsLeft)}s"
                                }
                            } else {
                                "12-Hour Window Complete"
                            },
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        if (config.lockEndMillis > 0L) {
                            Text(
                                text = if (config.autoRelockEveryTwelveHours) {
                                    "Slot ends ${slotDateTimeFormatter.format(Date(config.lockEndMillis))} • Next Mon 9:00 PM reset"
                                } else {
                                    "Unlocks on ${slotDateTimeFormatter.format(Date(config.lockEndMillis))}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { timeProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = EmeraldShield,
                        trackColor = Color.White.copy(alpha = 0.14f),
                        strokeCap = StrokeCap.Round
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniPill(
                            label = "Locked Apps",
                            value = "$activeBlockedCount apps",
                            accent = EmeraldShield,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniPill(
                            label = "12-Hour Seal",
                            value = if (config.isUnlockForbiddenInTwelveHourUnit) "NO UNLOCK" else "TERM DONE",
                            accent = if (config.isUnlockForbiddenInTwelveHourUnit) CrimsonLock else EmeraldShield,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniPill(
                            label = "Stopped",
                            value = "${uiState.totalBlockedAttempts}x",
                            accent = SovereignGold,
                            modifier = Modifier.weight(0.85f)
                        )
                    }
                }
            }
        }

        // CalABLE & Government Savings 3-Month Lock Unit Card
        item {
            val calAbleTotalWindowMs = (config.calAbleLockEndMillis - config.calAbleLockStartMillis).coerceAtLeast(1L)
            val calAbleElapsedMs = (uiState.nowMillis - config.calAbleLockStartMillis).coerceIn(0L, calAbleTotalWindowMs)
            val calAbleRemainingMs = (config.calAbleLockEndMillis - uiState.nowMillis).coerceAtLeast(0L)
            val calAbleProgress = (calAbleElapsedMs.toFloat() / calAbleTotalWindowMs.toFloat()).coerceIn(0f, 1f)
            val calAbleDays = calAbleRemainingMs / (1000L * 60 * 60 * 24)
            val calAbleHours = (calAbleRemainingMs / (1000L * 60 * 60)) % 24
            val calAbleMins = (calAbleRemainingMs / (1000L * 60)) % 60
            val calAbleAppsCount = uiState.blockedApps.count {
                it.isBlocked && it.category == BankingAppCatalog.CAT_GOV_SAVINGS
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (config.isCalAbleGovSavingsBlockerEnabled || config.hasActiveCalAbleThreeMonthLock) {
                        CrimsonLock.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calable_3_month_lock_card")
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = CrimsonLock
                            )
                            Column {
                                Text(
                                    text = "CalABLE & Gov Savings Portal Lock",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Unit Per 3 Months • Auto-renews every 3 months",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = CrimsonLock.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "3M Cycle #${config.calAbleLockCycleNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonLock,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = if (calAbleRemainingMs > 0L) {
                            "${calAbleDays}d  ${"%02d".format(calAbleHours)}h  ${"%02d".format(calAbleMins)}m left in 3-month unit"
                        } else if (config.calAbleLockEndMillis > 0L) {
                            "3-Month CalABLE Unit Complete"
                        } else {
                            "3-Month Unit Armed (${calAbleAppsCount} ABLE apps + gov portals)"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )

                    if (config.calAbleLockEndMillis > 0L) {
                        LinearProgressIndicator(
                            progress = { calAbleProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = CrimsonLock,
                            trackColor = Color.White.copy(alpha = 0.12f),
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = if (config.autoRelockCalAbleEveryThreeMonths) {
                                "3M Cycle #${config.calAbleLockCycleNumber} ends ${dateFormatter.format(Date(config.calAbleLockEndMillis))} (auto-relocks 3m)"
                            } else {
                                "Locked until ${dateFormatter.format(Date(config.calAbleLockEndMillis))}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "Blocked portals & apps: calable.ca.gov, mycalable.com, treasurer.ca.gov/calable, treasurydirect.gov, savewithable.com, stableaccount.com & ${calAbleAppsCount} ABLE apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniPill(
                            label = "ABLE Apps",
                            value = "$calAbleAppsCount locked",
                            accent = CrimsonLock,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniPill(
                            label = "3-Month Seal",
                            value = if (config.isCalAbleUnlockForbiddenInThreeMonthUnit) "NO UNLOCK (3M)" else "ARMED",
                            accent = if (config.isCalAbleUnlockForbiddenInThreeMonthUnit) CrimsonLock else EmeraldShield,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Real Android OS Enforcement Readiness Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (sys.readinessCount == 4) EmeraldShield.copy(alpha = 0.4f) else SovereignGold.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isVpnActive = sys.vpnDnsPermissionGranted && uiState.isVpnDnsRunning
                    val totalLayers = sys.readinessCount +
                        (if (uiState.isDefaultLinkGuardActive) 1 else 0) +
                        (if (sys.ignoringBatteryOptimizations) 1 else 0) +
                        (if (isVpnActive) 1 else 0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Device & Browser Enforcement Guard",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "$totalLayers/7 OS, DNS VPN, browser & 24/7 layers active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (totalLayers == 7) EmeraldShield else SovereignGold
                        )
                    }

                    SystemPermissionRow(
                        icon = Icons.Default.VpnKey,
                        title = "5G IPv6 & Dual-Stack Banking DNS VPN",
                        subtitle = "Routes only DNS queries over 5G IPv6 & dual-stack split-tunnel to block all banks -> 127.0.0.1 while Wi-Fi & cellular data run at full speed.",
                        isGranted = isVpnActive,
                        actionLabel = if (sys.vpnDnsPermissionGranted) "Start VPN" else "Enable VPN",
                        testTag = "perm_vpn_dns_button",
                        onAction = onActivateVpnDnsShield
                    )

                    SystemPermissionRow(
                        icon = Icons.Default.Bolt,
                        title = "24/7 Unrestricted Battery (Doze Guard)",
                        subtitle = "Keeps the 24/7 banking hosts, DNS VPN & foreground daemon running nonstop without Android sleeping it.",
                        isGranted = sys.ignoringBatteryOptimizations,
                        actionLabel = "Unrestrict",
                        testTag = "perm_battery_unrestricted_button",
                        onAction = onOpenBatteryOptimization
                    )

                    SystemPermissionRow(
                        icon = Icons.Default.OpenInBrowser,
                        title = "Browser Link Guard Access (All Browsers)",
                        subtitle = "Screens links before Chrome, Firefox, Edge, Brave & Samsung Internet open them (zero simulation).",
                        isGranted = uiState.isDefaultLinkGuardActive,
                        actionLabel = "Grant",
                        testTag = "perm_browser_link_guard_button",
                        onAction = onRequestDefaultLinkGuard
                    )

                    SystemPermissionRow(
                        icon = Icons.Default.QueryStats,
                        title = "Usage Access (Banks, Online & Prepaid)",
                        subtitle = "Real-time foreground detection for banking institutions, prepaid banks & Yahoo Mail.",
                        isGranted = sys.usageStatsGranted,
                        actionLabel = "Grant",
                        testTag = "perm_usage_stats_button",
                        onAction = onGrantUsageAccess
                    )

                    SystemPermissionRow(
                        icon = Icons.Default.Layers,
                        title = "Display Over Other Apps",
                        subtitle = "Projects the instant lock shield over blocked banking & prepaid apps.",
                        isGranted = sys.overlayGranted,
                        actionLabel = "Enable",
                        testTag = "perm_overlay_button",
                        onAction = onGrantOverlayAccess
                    )

                    SystemPermissionRow(
                        icon = Icons.Default.AdminPanelSettings,
                        title = "Device Admin (Self-Uninstall Lock)",
                        subtitle = "Blocks uninstalling VaultLock during the 12-hourly lock term (starting Monday 9:00 PM).",
                        isGranted = sys.deviceAdminActive,
                        actionLabel = "Activate",
                        testTag = "perm_device_admin_button",
                        onAction = onActivateDeviceAdmin
                    )

                    SystemPermissionRow(
                        icon = Icons.Default.NotificationsActive,
                        title = "Background Guard Notification",
                        subtitle = "Keeps the foreground blocker service active across sessions.",
                        isGranted = sys.notificationsGranted,
                        actionLabel = "Allow",
                        testTag = "perm_notifications_button",
                        onAction = onRequestNotificationPermission
                    )
                }
            }
        }

        // 24/7 All-Banking Hosts Blocker & Background Watchdog Card
        item {
            val heartbeatText = if (config.last24x7HeartbeatMillis > 0L) {
                eventFormatter.format(Date(config.last24x7HeartbeatMillis))
            } else {
                "Waiting for 24/7 service start"
            }
            val hostsEntryLabel = if (config.hostsEntryCount > 0) {
                "${config.hostsEntryCount} hosts (127.0.0.1)"
            } else {
                "Syncing..."
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hosts_24_7_status_card")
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
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = EmeraldShield
                            )
                            Column {
                                Text(
                                    text = "24/7 All-Banking Hosts Daemon",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "00:00–23:59 Nonstop • Zero off-hours unblocking",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SovereignGold
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = (if (uiState.isMonitorServiceRunning) EmeraldShield else SovereignGold).copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (uiState.isMonitorServiceRunning) "24/7 LIVE" else "STANDBY",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.isMonitorServiceRunning) EmeraldShield else SovereignGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CoveragePill(
                            icon = Icons.Default.PublicOff,
                            label = "127.0.0.1 Hosts",
                            value = hostsEntryLabel,
                            accent = EmeraldShield,
                            modifier = Modifier.weight(1f)
                        )
                        CoveragePill(
                            icon = Icons.Default.History,
                            label = "Watchdog & Heartbeat",
                            value = "${if (uiState.isWatchdogScheduled) "Job OK" else "Pending"} • $heartbeatText",
                            accent = SovereignGold,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CoveragePill(
                            icon = Icons.Default.VpnKey,
                            label = "DNS VPN (/32 Fast)",
                            value = "${config.vpnDnsQueriesBlocked} blocked / ${config.vpnDnsQueriesHandled}",
                            accent = if (uiState.isVpnDnsRunning) EmeraldShield else SovereignGold,
                            modifier = Modifier.weight(1f)
                        )
                        val lastDnsLabel = config.lastBlockedDnsDomain.ifBlank { "Full Data & Wi-Fi Speed" }
                        CoveragePill(
                            icon = Icons.Default.Shield,
                            label = if (uiState.isVpnDnsRunning) "Tunnel Mode" else "VPN Status",
                            value = lastDnsLabel,
                            accent = EmeraldShield,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // RCS Chat & Carrier Messaging Split-Tunnel Status
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldShield.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rcs_messaging_bypass_dashboard_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldShield,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "RCS Chat & Messaging Bypass: Active (Google Messages & Carrier RCS direct on Wi-Fi / data)",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldShield
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!uiState.isVpnDnsRunning) {
                            Button(
                                onClick = onActivateVpnDnsShield,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldShield,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("start_vpn_dns_dashboard_button")
                            ) {
                                Text(
                                    text = "Start DNS VPN",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onSync24x7BankingHosts,
                            border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("sync_24_7_hosts_dashboard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                tint = EmeraldShield,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Sync 24/7 Hosts",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldShield
                            )
                        }
                    }
                }
            }
        }

        // Banking & Prepaid Block Coverage + 12-Hourly Monday 9:00 PM Weekly Schedule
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
                            imageVector = Icons.Default.CreditCardOff,
                            contentDescription = null,
                            tint = EmeraldShield
                        )
                        Column {
                            Text(
                                text = "Blocked Institutions & 12h Mon 9 PM Schedule",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Weekly anchor: Every Monday at 9:00 PM • 14 contiguous 12-hour cycles/week",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CoveragePill(
                            icon = Icons.Default.AccountBalance,
                            label = "Institutions",
                            value = "$bankInstitutionsCount locked",
                            accent = EmeraldShield,
                            modifier = Modifier.weight(1f)
                        )
                        CoveragePill(
                            icon = Icons.Default.CreditCardOff,
                            label = "Prepaid Banks",
                            value = "$prepaidBanksCount locked",
                            accent = SovereignGold,
                            modifier = Modifier.weight(1f)
                        )
                        CoveragePill(
                            icon = Icons.Default.PublicOff,
                            label = "Online Banks",
                            value = "$onlineNeobanksCount + Web",
                            accent = EmeraldShield,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val weekDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (row in 0..1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (col in 0..6) {
                                    val slotIdx = col * 2 + row + 1
                                    val isDone = slotIdx < currentSlotInWeek
                                    val isCurrent = slotIdx == currentSlotInWeek
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            isDone -> EmeraldShield.copy(alpha = 0.16f)
                                            isCurrent -> SovereignGold.copy(alpha = 0.16f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            when {
                                                isDone -> EmeraldShield
                                                isCurrent -> SovereignGold
                                                else -> MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = if (row == 0) "${weekDays[col]} 9P" else "${weekDays[(col + 1) % 7]} 9A",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    isDone -> EmeraldShield
                                                    isCurrent -> SovereignGold
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                            Text(
                                                text = when {
                                                    isDone -> "DONE"
                                                    isCurrent -> "LIVE"
                                                    else -> "12H"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 12-Hourly Per-24-Hourly Capital Accumulation Vault Card
        item {
            val startDateText = if (config.lockStartMillis > 0L) {
                slotDateTimeFormatter.format(Date(config.lockStartMillis))
            } else {
                "Mon 9:00 PM Window"
            }
            val unlockDateText = if (config.lockEndMillis > 0L) {
                slotDateTimeFormatter.format(Date(config.lockEndMillis))
            } else {
                slotTimeOnlyFormatter.format(Date(nextMonday9PmMillis))
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, SovereignGold.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("per24hourly_savings_unlock_card")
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
                                imageVector = Icons.Default.Savings,
                                contentDescription = null,
                                tint = SovereignGold
                            )
                            Column {
                                Text(
                                    text = "12-Hourly Lock • Per-24h Capital Vault",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Mon 9 PM Weekly Cycle • 12h Slot #$currentSlotInWeek/14 • Ends $unlockDateText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldShield
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SovereignGold.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "$${VaultRepository.formatCents(uiState.totalSavedCents)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = SovereignGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CoveragePill(
                            icon = Icons.Default.CalendarMonth,
                            label = "12h Window Start",
                            value = startDateText,
                            accent = EmeraldShield,
                            modifier = Modifier.weight(1f)
                        )
                        CoveragePill(
                            icon = Icons.Default.Lock,
                            label = "Next Mon 9 PM",
                            value = slotDateTimeFormatter.format(Date(nextMonday9PmMillis)),
                            accent = SovereignGold,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Capital One & Financial Institutions Guard Indicator
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldShield.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("capital_protection_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldShield,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Capital One, Texas Capital Bank, Chime & Yahoo Mail: Sealed per 12h (Mon 9:00 PM)",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldShield
                            )
                        }
                    }

                    Button(
                        onClick = { showLogDepositDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SovereignGold,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("log_per24hourly_saving_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Log 24-Hour #$currentPeriod24hIndex Capital Deposit",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (uiState.deposits.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.deposits.take(4).forEach { deposit ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Per 24h Period #${deposit.periodNumber} • $${VaultRepository.formatCents(deposit.amountCents)}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = EmeraldShield
                                            )
                                            Text(
                                                text = deposit.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteSavingsDeposit(deposit.id) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete deposit",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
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
                    text = "RECENT INTERCEPTIONS (${uiState.securityEvents.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (uiState.securityEvents.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Shield Ready",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Real-time app blocks, online banking web blocks, and prepaid bank intercepts will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.securityEvents.take(8), key = { it.id }) { event ->
                DashboardEventRow(event = event, dateFormatter = eventFormatter)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showLogDepositDialog) {
        LogPer24HourlySavingsDialog(
            currentPeriod24hIndex = currentPeriod24hIndex,
            onDismiss = { showLogDepositDialog = false },
            onConfirm = { amountCents, note ->
                showLogDepositDialog = false
                onLogPer24HourlySavings(amountCents, note, currentPeriod24hIndex)
            }
        )
    }

    if (showUsageGuideDialog) {
        UsageGuideFullModalDialog(
            onDismiss = { showUsageGuideDialog = false }
        )
    }
}

@Composable
private fun LogPer24HourlySavingsDialog(
    currentPeriod24hIndex: Int,
    onDismiss: () -> Unit,
    onConfirm: (amountCents: Long, note: String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    val parsedCents = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).toLong()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log 24h Period #$currentPeriod24hIndex Deposit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Track your per-24-hourly capital accumulation while banks & Capital One stay locked on your 12-hourly Monday 9:00 PM schedule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Capital Amount (USD, e.g. 33.00)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Capital Note (e.g. 24h Period #$currentPeriod24hIndex savings)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedCents, noteText) },
                enabled = parsedCents > 0L
            ) {
                Text("Save Capital Deposit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun StatMiniPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.07f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun CoveragePill(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SystemPermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = (if (isGranted) EmeraldShield else SovereignGold).copy(alpha = 0.15f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isGranted) Icons.Default.CheckCircle else icon,
                        contentDescription = null,
                        tint = if (isGranted) EmeraldShield else SovereignGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isGranted) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldShield.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldShield,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, SovereignGold),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(testTag)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = SovereignGold
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardEventRow(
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = event.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = dateFormatter.format(Date(event.createdAt)),
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}
