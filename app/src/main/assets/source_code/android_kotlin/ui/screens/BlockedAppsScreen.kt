package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.catalog.BankingAppCatalog
import com.example.data.catalog.DomainListRegistry
import com.example.data.catalog.GlobalBankDirectory
import com.example.data.catalog.InstalledDeviceApp
import com.example.data.db.BlockedAppEntity
import com.example.data.db.ForbiddenSiteEntity
import com.example.ui.PendingAdminAction
import com.example.ui.VaultUiState
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SovereignGold

@Composable
fun BlockedAppsScreen(
    uiState: VaultUiState,
    onGrantUsageAccess: () -> Unit,
    onGrantOverlayAccess: () -> Unit,
    onScanInstalledBanks: () -> Unit,
    onSetPreferredBrowser: (String) -> Unit,
    onRequestDefaultLinkGuard: () -> Unit,
    onLaunchSafeBrowserInput: (String) -> Unit,
    onOpenExternalBrowser: () -> Unit,
    onExploreBanksOnInternet: (query: String, loadNextPage: Boolean) -> Unit,
    onActivateVpnDnsShield: () -> Unit = {},
    onSync24x7BankingHosts: () -> Unit = {},
    onExport24x7HostsFile: () -> Unit = {},
    onUninstallApp: (String) -> Unit,
    onRequestAdminAction: (PendingAdminAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTabIndex by remember { mutableIntStateOf(0) } // 0 = Apps & Browsers, 1 = Forbidden Bank Sites
    var searchQuery by remember { mutableStateOf("") }
    var externalBrowserInput by remember { mutableStateOf("") }
    var internetExplorerQuery by remember { mutableStateOf("") }
    var forbiddenSitesSearch by remember { mutableStateOf("") }
    var selectedSiteFilter by remember { mutableStateOf("All") }
    var selectedFilter by remember { mutableStateOf("All") }
    var showDevicePickerDialog by remember { mutableStateOf(false) }
    var showCustomPkgDialog by remember { mutableStateOf(false) }
    var showAddBlockedLinkDialog by remember { mutableStateOf(false) }
    var showHostsPreviewDialog by remember { mutableStateOf(false) }

    val filters = listOf(
        "All",
        "Installed",
        BankingAppCatalog.CAT_GOV_SAVINGS,
        BankingAppCatalog.CAT_AI_BUILDER,
        BankingAppCatalog.CAT_PREPAID,
        BankingAppCatalog.CAT_NEOBANK,
        BankingAppCatalog.CAT_BANK,
        BankingAppCatalog.CAT_MAIL,
        BankingAppCatalog.CAT_P2P,
        BankingAppCatalog.CAT_TRADING
    )

    val filteredApps = remember(uiState.blockedApps, uiState.installedPackageNames, searchQuery, selectedFilter) {
        uiState.blockedApps.filter { app ->
            val matchesQuery = searchQuery.isBlank() ||
                app.displayName.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (selectedFilter) {
                "All" -> true
                "Installed" -> uiState.installedPackageNames.contains(app.packageName)
                else -> app.category == selectedFilter
            }
            matchesQuery && matchesFilter
        }
    }

    val siteFilters = listOf(
        "All",
        "CalABLE & Gov Savings",
        "AI Studio & Builders",
        "Prepaid & Chime",
        "FDIC Internet",
        "Global Internet",
        "Auto-Learned"
    )

    val filteredForbiddenSites = remember(uiState.forbiddenSites, forbiddenSitesSearch, selectedSiteFilter) {
        uiState.forbiddenSites.filter { site ->
            val matchesQuery = forbiddenSitesSearch.isBlank() ||
                site.institutionName.contains(forbiddenSitesSearch, ignoreCase = true) ||
                site.rule.contains(forbiddenSitesSearch, ignoreCase = true) ||
                site.region.contains(forbiddenSitesSearch, ignoreCase = true)

            val matchesFilter = when (selectedSiteFilter) {
                "All" -> true
                "CalABLE & Gov Savings" -> site.category == GlobalBankDirectory.CAT_GOV_SAVINGS
                "AI Studio & Builders" -> site.category == GlobalBankDirectory.CAT_AI_BUILDER
                "Prepaid & Chime" -> site.category == GlobalBankDirectory.CAT_PREPAID_LOGIN ||
                    site.rule.contains("chime", ignoreCase = true) ||
                    site.institutionName.contains("chime", ignoreCase = true)
                "FDIC Internet" -> site.source == GlobalBankDirectory.SRC_FDIC_API
                "Global Internet" -> site.source == GlobalBankDirectory.SRC_WIKIDATA_GLOBAL ||
                    site.source == GlobalBankDirectory.SRC_INTERNET_EXPLORER ||
                    site.category == GlobalBankDirectory.CAT_GLOBAL_BANK
                "Auto-Learned" -> site.source == GlobalBankDirectory.SRC_LINK_GUARD_LEARNED ||
                    site.source == GlobalBankDirectory.SRC_CLIPBOARD_AUTO_LEARNED
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    val isEnforcementReady = uiState.config.isProtectionActive && uiState.systemStatus.isCoreBlockingReady

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = (if (isEnforcementReady) EmeraldShield else SovereignGold).copy(alpha = 0.12f),
                    border = BorderStroke(
                        1.dp,
                        if (isEnforcementReady) EmeraldShield.copy(alpha = 0.45f) else SovereignGold.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isEnforcementReady) {
                                "REAL-TIME BLOCKER ENFORCING"
                            } else {
                                "GRANT OS PERMISSIONS TO ENFORCE BLOCKLIST"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isEnforcementReady) EmeraldShield else SovereignGold
                        )
                        Text(
                            text = if (isEnforcementReady) {
                                "Usage Access, Overlay Shield, DNS-Only VPN & Link Guard are active. Google AI Studio, Play Store AI building apps & websites, banking institutions, prepaid banks (Chime, Netspend, Green Dot, GO2bank, Bluebird), and Yahoo Mail are blocked in real time—while ALL Play Store third-party browsers and non-restricted installs stay open."
                            } else {
                                "VaultLock requires Android Usage Access and Display Over Other Apps to intercept Google AI Studio, Play Store AI building apps & websites, banking institutions, prepaid banks & Yahoo Mail while leaving all Play Store third-party browsers open."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!uiState.systemStatus.usageStatsGranted || !uiState.systemStatus.overlayGranted) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!uiState.systemStatus.usageStatsGranted) {
                                    OutlinedButton(
                                        onClick = onGrantUsageAccess,
                                        border = BorderStroke(1.dp, SovereignGold),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Usage Access", color = SovereignGold)
                                    }
                                }
                                if (!uiState.systemStatus.overlayGranted) {
                                    OutlinedButton(
                                        onClick = onGrantOverlayAccess,
                                        border = BorderStroke(1.dp, SovereignGold),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Overlay Shield", color = SovereignGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section Toggle: Apps & Browsers vs Forbidden Bank Sites & Live Internet Explorer
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val appsSelected = activeTabIndex == 0
                        Button(
                            onClick = { activeTabIndex = 0 },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (appsSelected) EmeraldShield else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (appsSelected) ObsidianVoid else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("tab_apps_browsers")
                        ) {
                            Text(
                                text = "Apps & Browsers (${uiState.blockedApps.size})",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { activeTabIndex = 1 },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!appsSelected) CrimsonLock else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (!appsSelected) ObsidianVoid else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("tab_forbidden_sites")
                        ) {
                            Text(
                                text = "Forbidden Sites (${uiState.forbiddenSites.size})",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (activeTabIndex == 1) {
                item {
                    val domainCount = uiState.config.hostsDomainCount
                    val entryCount = uiState.config.hostsEntryCount
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hosts_24_7_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = EmeraldShield
                                    )
                                    Column {
                                        Text(
                                            text = "24/7 Banks & AI Studio Hosts Blocker (127.0.0.1)",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (entryCount > 0) {
                                                "$domainCount blocked domains • $entryCount 127.0.0.1 entries • 00:00–23:59"
                                            } else {
                                                "Tap Sync 24/7 to write 127.0.0.1 entries for banks, AI Studio & AI builders"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SovereignGold
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = EmeraldShield.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "24/7 RUN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldShield,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Resolves 20,000+ banking & credit union websites, Google AI Studio (aistudio.google.com), and AI app/code builders (v0.dev, bolt.new, replit.com, lovable.dev, cursor.com) & www. subdomains to 127.0.0.1 over VaultLock's Zero-Slowdown DNS-Only VPN (10.111.222.2/32) while 20,000 AI resume & cover-letter websites (including chatgpt.com, claude.ai, gemini.google.com, resume.io, zety.com) stay open at 100% Wi-Fi & 5G speed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = (if (uiState.isVpnDnsRunning) EmeraldShield else SovereignGold).copy(alpha = 0.12f),
                                border = BorderStroke(
                                    1.dp,
                                    (if (uiState.isVpnDnsRunning) EmeraldShield else SovereignGold).copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VpnKey,
                                            contentDescription = null,
                                            tint = if (uiState.isVpnDnsRunning) EmeraldShield else SovereignGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = if (uiState.isVpnDnsRunning) {
                                                    "DNS VPN Active • Full Data & Wi-Fi Speed"
                                                } else {
                                                    "Enable Zero-Slowdown Banking DNS VPN"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (uiState.isVpnDnsRunning) EmeraldShield else SovereignGold
                                            )
                                            val lastDns = uiState.config.lastBlockedDnsDomain
                                            Text(
                                                text = buildString {
                                                    append("DNS Blocked: ${uiState.config.vpnDnsQueriesBlocked} / ${uiState.config.vpnDnsQueriesHandled} queries")
                                                    if (lastDns.isNotBlank()) {
                                                        append(" • Last: $lastDns")
                                                    }
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "RCS Chat & Messaging: 100% Native Bypass (Google & Samsung Messages direct on carrier data)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldShield
                                            )
                                        }
                                    }
                                    if (!uiState.isVpnDnsRunning) {
                                        Button(
                                            onClick = onActivateVpnDnsShield,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = SovereignGold,
                                                contentColor = ObsidianVoid
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("start_vpn_dns_tab_button")
                                        ) {
                                            Text("Start VPN", style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        Text(
                                            text = "/32 LIVE",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmeraldShield
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showHostsPreviewDialog = true },
                                    border = BorderStroke(1.dp, SovereignGold),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("view_24_7_hosts_button")
                                ) {
                                    Text(
                                        text = "View 127.0.0.1",
                                        color = SovereignGold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                OutlinedButton(
                                    onClick = onExport24x7HostsFile,
                                    border = BorderStroke(1.dp, EmeraldShield),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("export_24_7_hosts_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        tint = EmeraldShield,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Export .hosts",
                                        color = EmeraldShield,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                Button(
                                    onClick = onSync24x7BankingHosts,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldShield,
                                        contentColor = ObsidianVoid
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(44.dp)
                                        .testTag("sync_24_7_hosts_tab_button")
                                ) {
                                    Text(
                                        text = "Sync 24/7",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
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
                                        imageVector = Icons.Default.Public,
                                        contentDescription = null,
                                        tint = CrimsonLock
                                    )
                                    Column {
                                        Text(
                                            text = "Live Internet Bank Explorer",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${uiState.forbiddenSites.size} verified bank sites blocked in DNS & Listen • Full Wi-Fi/Data Speed",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SovereignGold
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = CrimsonLock.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "BLOCKED IN LISTEN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrimsonLock,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Explores real bank & login portals directly on the internet via FDIC BankFind, Wikidata Global Financial SPARQL, DuckDuckGo & live HTTPS HTML probing (including Chime, Stride Bank, The Bancorp Bank, plus universal .bank / .creditunion & login portal enforcement across Link Guard, Clipboard Listener & Third-Party Browsers).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (uiState.fdicRegistryTotalAvailable > 0) {
                                Text(
                                    text = "Live FDIC US Institution Registry: ${uiState.fdicRegistryTotalAvailable} chartered banks indexed on-demand.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldShield
                                )
                            }

                            OutlinedTextField(
                                value = internetExplorerQuery,
                                onValueChange = { internetExplorerQuery = it },
                                placeholder = { Text("Explore any bank or portal on internet (e.g. chime, chase, credit union)...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search banks on internet"
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("internet_bank_query_input")
                            )

                            Button(
                                onClick = {
                                    onExploreBanksOnInternet(internetExplorerQuery, false)
                                },
                                enabled = !uiState.isExploringInternet,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonLock,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("explore_internet_banks_button")
                            ) {
                                if (uiState.isExploringInternet) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = ObsidianVoid
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Exploring Banks on Internet...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (internetExplorerQuery.isBlank()) {
                                            "Explore & Block Banks on Internet"
                                        } else {
                                            "Explore \"${internetExplorerQuery.trim()}\" & Block"
                                        },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        internetExplorerQuery = "chime"
                                        onExploreBanksOnInternet("chime", false)
                                    },
                                    enabled = !uiState.isExploringInternet,
                                    border = BorderStroke(1.dp, SovereignGold),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("explore_chime_internet_button")
                                ) {
                                    Text(
                                        text = "Explore Chime",
                                        color = SovereignGold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onExploreBanksOnInternet("", true) },
                                    enabled = !uiState.isExploringInternet,
                                    border = BorderStroke(1.dp, EmeraldShield),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("sync_more_fdic_wikidata_button")
                                ) {
                                    Text(
                                        text = "Sync More Banks",
                                        color = EmeraldShield,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            uiState.internetExplorationStatus?.let { statusText ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SovereignGold,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    val regStats = uiState.domainRegistryStats
                    var registryMode by remember { mutableIntStateOf(0) } // 0 = 20K Blocked Banks, 1 = 20K AI Resume Allowlist
                    val previewDomains = remember(registryMode, forbiddenSitesSearch, regStats) {
                        if (registryMode == 0) {
                            DomainListRegistry.searchBlockedBanks20k(forbiddenSitesSearch, limit = 8)
                        } else {
                            DomainListRegistry.searchAllowlistedAiResume20k(forbiddenSitesSearch, limit = 8)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (registryMode == 0) CrimsonLock.copy(alpha = 0.45f) else EmeraldShield.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("domain_registries_20k_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "20,000 Blocked Banks + 20,000 AI Resume Allowlist (O(1) HashSet)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${regStats.blockedBankCount} bank domains blocked • ${regStats.allowlistedAiResumeCount} AI resume & cover letter sites allowlisted (e.g. chatgpt.com, claude.ai, resume.io, zety.com) in 2.5 GB store with 0% Wi-Fi/5G slowdown.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = registryMode == 0,
                                    onClick = { registryMode = 0 },
                                    label = { Text("Blocked Banks (${regStats.blockedBankCount})") },
                                    modifier = Modifier.testTag("chip_registry_blocked_20k"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CrimsonLock.copy(alpha = 0.2f),
                                        selectedLabelColor = CrimsonLock
                                    )
                                )
                                FilterChip(
                                    selected = registryMode == 1,
                                    onClick = { registryMode = 1 },
                                    label = { Text("AI Resume Allowlist (${regStats.allowlistedAiResumeCount})") },
                                    modifier = Modifier.testTag("chip_registry_allowlist_20k"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldShield.copy(alpha = 0.2f),
                                        selectedLabelColor = EmeraldShield
                                    )
                                )
                            }
                            previewDomains.forEach { domain ->
                                Text(
                                    text = if (registryMode == 0) "• BLOCKED (127.0.0.1): $domain" else "• ALLOWED (Full 5G/Wi-Fi): $domain",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (registryMode == 0) CrimsonLock else EmeraldShield,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = forbiddenSitesSearch,
                        onValueChange = { forbiddenSitesSearch = it },
                        placeholder = { Text("Filter 20k banks, 20k AI resume sites (chatgpt.com)...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Filter forbidden bank sites"
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_forbidden_sites_input")
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(siteFilters) { filter ->
                            FilterChip(
                                selected = selectedSiteFilter == filter,
                                onClick = { selectedSiteFilter = filter },
                                label = { Text(filter) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonLock.copy(alpha = 0.2f),
                                    selectedLabelColor = CrimsonLock
                                )
                            )
                        }
                    }
                }

                if (filteredForbiddenSites.isEmpty()) {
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
                                Text(
                                    text = "No matching forbidden sites",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Clear filters or tap 'Explore & Block Banks on Internet' above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredForbiddenSites, key = { it.rule }) { site ->
                        ForbiddenSiteRow(site = site)
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            } else {
            // Play Store Third-Party Browser Guard Card (Zero Built-in Browser)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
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
                                    imageVector = Icons.Default.OpenInBrowser,
                                    contentDescription = null,
                                    tint = EmeraldShield
                                )
                                Column {
                                    Text(
                                        text = "Play Store Third-Party Browsers",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${uiState.installedBrowsers.size} third-party browser APK(s) accepted • Zero built-in browser",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SovereignGold
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = EmeraldShield.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "ALL ACCEPTED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldShield,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "VaultLock uses your Play Store & third-party browser APKs directly (Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, DuckDuckGo, Vivaldi, Kiwi, Via, Tor, etc.) discovered live via Android PackageManager. Banking links & habits are learned in 1 try and blocked before opening any external browser.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                val isAutoSelected = uiState.config.preferredBrowserPackage.isBlank()
                                FilterChip(
                                    selected = isAutoSelected,
                                    onClick = { onSetPreferredBrowser("") },
                                    label = { Text("Ask Any Browser") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldShield.copy(alpha = 0.2f),
                                        selectedLabelColor = EmeraldShield
                                    ),
                                    modifier = Modifier.testTag("browser_chip_auto")
                                )
                            }
                            items(uiState.installedBrowsers, key = { it.packageName }) { browser ->
                                val selected = uiState.config.preferredBrowserPackage == browser.packageName
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSetPreferredBrowser(browser.packageName) },
                                    label = { Text(browser.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldShield.copy(alpha = 0.2f),
                                        selectedLabelColor = EmeraldShield
                                    ),
                                    modifier = Modifier.testTag("browser_chip_${browser.packageName}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = externalBrowserInput,
                            onValueChange = { externalBrowserInput = it },
                            placeholder = { Text("Enter safe website or search query to open in Play Store browser...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = "Safe URL or search query"
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("external_browser_url_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onLaunchSafeBrowserInput(externalBrowserInput)
                                    externalBrowserInput = ""
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldShield,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("launch_external_browser_button")
                            ) {
                                Text(
                                    text = if (externalBrowserInput.isBlank()) "Open Browser" else "Screen & Open",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            OutlinedButton(
                                onClick = if (uiState.isDefaultLinkGuardActive) {
                                    onOpenExternalBrowser
                                } else {
                                    onRequestDefaultLinkGuard
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (uiState.isDefaultLinkGuardActive) EmeraldShield else SovereignGold
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("default_link_guard_button")
                            ) {
                                Text(
                                    text = if (uiState.isDefaultLinkGuardActive) {
                                        "Link Guard Active"
                                    } else {
                                        "Set Link Guard"
                                    },
                                    color = if (uiState.isDefaultLinkGuardActive) EmeraldShield else SovereignGold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = EmeraldShield
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Banks, Online & Prepaid Guard",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = if (uiState.config.isUnlockForbiddenInThreeMonthUnit) {
                                        "3-Month Unit Sealed — unlocking banking institutions, online banks, prepaid banks, or Yahoo Mail is forbidden until cycle ends. Adding apps uses your Separate In-App PIN."
                                    } else {
                                        "Blocks banking institutions, online banking, prepaid banks, and Yahoo Mail (managed via Separate In-App PIN)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { showDevicePickerDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pick_installed_app_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldShield,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Apps,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Apps & Uninstall", style = MaterialTheme.typography.labelLarge)
                            }

                            OutlinedButton(
                                onClick = { showCustomPkgDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("add_custom_package_button"),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = SovereignGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Custom ID",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onScanInstalledBanks,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("scan_device_banks_button"),
                            border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "Auto-Detect & Lock Installed Banks / Yahoo",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldShield
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "LEARNED BANK LOGIN PORTALS (${uiState.config.learnedBankPortals.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EmeraldShield
                                        )
                                        Text(
                                            text = "1-Time Learning • Blocks Every Repeat Locally",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SovereignGold
                                        )
                                    }
                                    TextButton(
                                        onClick = { showAddBlockedLinkDialog = true },
                                        modifier = Modifier.testTag("add_blocked_link_button")
                                    ) {
                                        Text("+ Learn & Lock", color = SovereignGold)
                                    }
                                }
                                Text(
                                    text = "VaultLock learns website banking login portals, prepaid portals (Chime, Netspend, Green Dot), and portal APKs in 1 attempt via Link Guard, external browser screening, and Usage Access—blocking every repeat on-device via Room & SecurityPrefs.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = uiState.config.learnedBankPortals.sorted().joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Psychology,
                                        contentDescription = null,
                                        tint = SovereignGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "PERSON BANKING HABITS (${uiState.config.learnedHabitTerms.size} keywords)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SovereignGold
                                    )
                                }

                                Text(
                                    text = uiState.config.learnedHabitTerms.sorted().joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (uiState.config.learnedHabitCounts.isNotEmpty()) {
                                    val summary = uiState.config.learnedHabitCounts.entries
                                        .sortedByDescending { it.value }
                                        .take(8)
                                        .joinToString(" • ") { "${it.key} (${it.value}x)" }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.testTag("local_learned_habits_summary")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = EmeraldShield,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EmeraldShield
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search Chime, Yahoo Mail, Chase, package ID...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search banking apps"
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_blocked_apps_input")
                        )
                    }
                }
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filters) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldShield.copy(alpha = 0.2f),
                                selectedLabelColor = EmeraldShield
                            )
                        )
                    }
                }
            }

            if (filteredApps.isEmpty()) {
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
                            Text(
                                text = "No matching apps",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Try clearing the filter or add any installed app from your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredApps, key = { it.packageName }) { app ->
                    val isInstalled = uiState.installedPackageNames.contains(app.packageName)
                    BlockedAppRow(
                        app = app,
                        isInstalled = isInstalled,
                        onToggleRequested = {
                            onRequestAdminAction(
                                PendingAdminAction.ToggleAppBlock(
                                    packageName = app.packageName,
                                    displayName = app.displayName,
                                    targetBlocked = !app.isBlocked
                                )
                            )
                        },
                        onRemoveRequested = {
                            onRequestAdminAction(PendingAdminAction.RemoveCustomApp(app))
                        },
                        onUninstallRequested = {
                            onUninstallApp(app.packageName)
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showDevicePickerDialog) {
        val existingPkgs = uiState.blockedApps.map { it.packageName }.toSet()
        InstalledAppsPickerDialog(
            installedApps = uiState.installedDeviceApps,
            alreadyListedPackages = existingPkgs,
            onDismiss = { showDevicePickerDialog = false },
            onSelectApp = { deviceApp ->
                showDevicePickerDialog = false
                onRequestAdminAction(
                    PendingAdminAction.AddCustomApp(
                        packageName = deviceApp.packageName,
                        displayName = deviceApp.displayName,
                        category = BankingAppCatalog.CAT_CUSTOM
                    )
                )
            },
            onUninstallApp = { pkg ->
                showDevicePickerDialog = false
                onUninstallApp(pkg)
            }
        )
    }

    if (showCustomPkgDialog) {
        AddCustomPackageDialog(
            onDismiss = { showCustomPkgDialog = false },
            onConfirm = { pkg, name ->
                showCustomPkgDialog = false
                onRequestAdminAction(
                    PendingAdminAction.AddCustomApp(
                        packageName = pkg,
                        displayName = name,
                        category = BankingAppCatalog.CAT_CUSTOM
                    )
                )
            }
        )
    }

    if (showAddBlockedLinkDialog) {
        AddCustomBlockedLinkDialog(
            onDismiss = { showAddBlockedLinkDialog = false },
            onConfirm = { url ->
                showAddBlockedLinkDialog = false
                onRequestAdminAction(PendingAdminAction.AddCustomBlockedLink(url))
            }
        )
    }

    if (showHostsPreviewDialog) {
        val previewContent = uiState.hostsFilePreview.ifBlank {
            "# 24/7 All-Banking Hosts file not yet synced.\n# Tap Sync 24/7 to generate 127.0.0.1 entries."
        }
        AlertDialog(
            onDismissRequest = { showHostsPreviewDialog = false },
            title = { Text("24/7 Banking Hosts (127.0.0.1)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Active 24/7 nonstop hosts blocklist (${uiState.config.hostsEntryCount} entries):",
                        style = MaterialTheme.typography.bodySmall,
                        color = SovereignGold
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                    ) {
                        Text(
                            text = previewContent,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showHostsPreviewDialog = false
                    onExport24x7HostsFile()
                }) {
                    Text("Export File")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHostsPreviewDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun ForbiddenSiteRow(site: ForbiddenSiteEntity) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("forbidden_site_card_${site.rule}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CrimsonLock.copy(alpha = 0.16f),
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null,
                    tint = CrimsonLock,
                    modifier = Modifier.padding(9.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = site.institutionName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = CrimsonLock.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "LISTEN BLOCKED",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonLock,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = site.rule,
                    style = MaterialTheme.typography.labelSmall,
                    color = SovereignGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${site.category} • ${site.region} • ${site.source}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (site.blockedCount > 0) {
                        Text(
                            text = "• ${site.blockedCount}x",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldShield
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedAppRow(
    app: BlockedAppEntity,
    isInstalled: Boolean,
    onToggleRequested: () -> Unit,
    onRemoveRequested: () -> Unit,
    onUninstallRequested: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (app.isBlocked) EmeraldShield.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocked_app_card_${app.packageName}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = (if (app.isBlocked) EmeraldShield else MaterialTheme.colorScheme.surfaceVariant)
                    .copy(alpha = if (app.isBlocked) 0.16f else 1f),
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = if (app.isBlocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = null,
                    tint = if (app.isBlocked) EmeraldShield else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isInstalled) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = EmeraldShield.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "INSTALLED",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldShield,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = app.category,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (app.blockAttemptsCount > 0) {
                        Text(
                            text = "• ${app.blockAttemptsCount} blocked",
                            style = MaterialTheme.typography.bodySmall,
                            color = SovereignGold
                        )
                    }
                }
            }

            if (app.isCustom) {
                IconButton(
                    onClick = onRemoveRequested,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remove custom app (requires PIN)",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isInstalled) {
                IconButton(
                    onClick = onUninstallRequested,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("uninstall_app_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Uninstall app from phone (real Android OS)",
                        tint = CrimsonLock
                    )
                }
            }

            Switch(
                checked = app.isBlocked,
                onCheckedChange = { onToggleRequested() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianVoid,
                    checkedTrackColor = EmeraldShield
                ),
                modifier = Modifier.testTag("toggle_app_${app.packageName}")
            )
        }
    }
}

@Composable
private fun InstalledAppsPickerDialog(
    installedApps: List<InstalledDeviceApp>,
    alreadyListedPackages: Set<String>,
    onDismiss: () -> Unit,
    onSelectApp: (InstalledDeviceApp) -> Unit,
    onUninstallApp: (String) -> Unit
) {
    var filterText by remember { mutableStateOf("") }
    val available = remember(installedApps, filterText) {
        installedApps.filter { app ->
            filterText.isBlank() ||
                app.displayName.contains(filterText, ignoreCase = true) ||
                app.packageName.contains(filterText, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Phone Apps & Uninstaller") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tap any unlocked app to lock it in VaultLock, or tap the red trash icon to uninstall any banking or non-banking app via Android OS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = filterText,
                    onValueChange = { filterText = it },
                    placeholder = { Text("Filter banking or non-banking apps...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (available.isEmpty()) {
                        item {
                            Text(
                                text = "No installed apps found matching your filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(available, key = { it.packageName }) { app ->
                            val isAlreadyInList = alreadyListedPackages.contains(app.packageName)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isAlreadyInList) { onSelectApp(app) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.displayName,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = if (isAlreadyInList) {
                                                "${app.packageName} • In VaultLock"
                                            } else {
                                                app.packageName
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUninstallApp(app.packageName) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("dialog_uninstall_app_${app.packageName}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Uninstall ${app.displayName}",
                                            tint = CrimsonLock
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun AddCustomPackageDialog(
    onDismiss: () -> Unit,
    onConfirm: (packageName: String, displayName: String) -> Unit
) {
    var packageName by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Bank Package") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter an Android package ID (for example: com.onedebit.chime) and verify your Administrator PIN to lock it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("App Name (e.g., Regional Credit Union)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it.trim() },
                    label = { Text("Package ID (e.g., com.bank.mobile)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(packageName, displayName) },
                enabled = packageName.contains(".") && packageName.length >= 5
            ) {
                Text("Verify PIN & Block")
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
private fun AddCustomBlockedLinkDialog(
    onDismiss: () -> Unit,
    onConfirm: (url: String) -> Unit
) {
    var linkUrl by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auto-Learn Bank Login Portal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter any bank or prepaid login portal URL (e.g., https://app.chime.com/login or https://portal.mybank.com). VaultLock will automatically learn this portal and register it under Link Guard & External Browser Guard, so next time anyone attempts to log in, it will be blocked immediately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = { linkUrl = it.trim() },
                    label = { Text("Website URL or Host (e.g. app.chime.com/login)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(linkUrl) },
                enabled = linkUrl.contains(".") && linkUrl.length >= 4
            ) {
                Text("Verify PIN & Learn Portal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
