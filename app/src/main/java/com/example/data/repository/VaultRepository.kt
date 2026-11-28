package com.example.data.repository

import android.content.Context
import com.example.blocker.HabitCategory
import com.example.data.catalog.BankingAppCatalog
import com.example.data.catalog.DeviceAppScanner
import com.example.data.catalog.GlobalBankDirectory
import com.example.data.catalog.InstalledBrowserApp
import com.example.data.catalog.InstalledDeviceApp
import com.example.data.db.BlockedAppEntity
import com.example.data.db.ForbiddenSiteEntity
import com.example.data.db.SavingsDepositEntity
import com.example.data.db.SecurityEventEntity
import com.example.data.db.VaultDao
import com.example.data.db.VaultDatabase
import com.example.data.network.InternetBankExplorer
import com.example.data.network.InternetExplorationResult
import com.example.security.SecurityPrefs
import com.example.security.VaultSecurityConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

class VaultRepository(
    private val context: Context,
    private val dao: VaultDao,
    val securityPrefs: SecurityPrefs
) {
    val securityConfig: StateFlow<VaultSecurityConfig> = securityPrefs.configFlow
    val blockedApps: Flow<List<BlockedAppEntity>> = dao.observeBlockedApps()
    val activeBlockedPackageNames: Flow<List<String>> = dao.observeActiveBlockedPackageNames()
    val deposits: Flow<List<SavingsDepositEntity>> = dao.observeDeposits()
    val totalSavedCents: Flow<Long> = dao.observeTotalSavedCents()
    val securityEvents: Flow<List<SecurityEventEntity>> = dao.observeSecurityEvents()
    val totalBlockedAttempts: Flow<Int> = dao.observeTotalBlockedAttempts()
    val forbiddenSites: Flow<List<ForbiddenSiteEntity>> = dao.observeForbiddenSites()
    val forbiddenSiteCount: Flow<Int> = dao.observeForbiddenSiteCount()
    val forbiddenSiteRules: Flow<List<String>> = dao.observeForbiddenSiteRules()

    suspend fun ensureSeeded() {
        dao.insertBlockedAppsIfMissing(BankingAppCatalog.toSeedEntities())
        dao.insertForbiddenSitesIfMissing(GlobalBankDirectory.toSeedForbiddenSites())
    }

    suspend fun getAllForbiddenSiteRules(): Set<String> = withContext(Dispatchers.IO) {
        dao.getAllForbiddenSiteRules().toSet()
    }

    suspend fun incrementForbiddenSiteBlockedCount(urlOrRule: String) = withContext(Dispatchers.IO) {
        val canonical = com.example.blocker.WebBlockFilter.extractCanonicalPortalRule(urlOrRule)
            ?: com.example.blocker.WebBlockFilter.extractHostFromUrl(urlOrRule).removePrefix("www.")
        if (canonical.isNotBlank()) {
            dao.incrementForbiddenSiteBlockedCount(canonical)
            val hostOnly = canonical.substringBefore('/')
            if (hostOnly != canonical && hostOnly.isNotBlank()) {
                dao.incrementForbiddenSiteBlockedCount(hostOnly)
            }
        }
    }

    suspend fun syncBanksFromInternetIfNeeded(): InternetExplorationResult? = withContext(Dispatchers.IO) {
        val existingFdic = dao.countForbiddenSitesBySource(GlobalBankDirectory.SRC_FDIC_API)
        if (existingFdic > 0) return@withContext null
        exploreAndBlockBanksOnInternet(query = "", fdicOffset = 0, wikidataOffset = 0)
    }

    suspend fun exploreAndBlockBanksOnInternet(
        query: String,
        fdicOffset: Int = 0,
        wikidataOffset: Int = 0
    ): InternetExplorationResult = withContext(Dispatchers.IO) {
        val result = InternetBankExplorer.exploreInternetForBanks(
            query = query,
            fdicOffset = fdicOffset,
            wikidataOffset = wikidataOffset
        )
        if (result.discoveredSites.isNotEmpty()) {
            dao.insertForbiddenSitesIfMissing(result.discoveredSites)
            result.discoveredSites.forEach { site ->
                securityPrefs.addCustomBlockedUrl(site.rule)
            }
            if (query.isNotBlank()) {
                securityPrefs.recordLearnedBankingHabit(
                    rawUrlOrPortal = result.discoveredSites.firstOrNull()?.rule,
                    rawQueryOrTitle = query
                )
            }
            logSecurityEvent(
                eventType = EVENT_INTERNET_BANK_SYNC,
                title = if (query.isBlank()) {
                    "Internet Bank Sync: ${result.discoveredSites.size} Bank Sites Blocked"
                } else {
                    "Internet Explorer (\"$query\"): ${result.discoveredSites.size} Bank Portal(s) Locked"
                },
                detail = "FDIC: ${result.fdicFetchedCount} (of ${result.fdicTotalAvailable} US banks), Global Wikidata: ${result.wikidataFetchedCount}, Live Probed: ${result.liveProbedCount}. Enforced across 24/7 DNS-only VPN & Link Guard (zero simulation)."
            )
        }
        result
    }

    suspend fun exploreAndBlockSingleUrlOnInternet(
        url: String,
        sourceOverride: String = GlobalBankDirectory.SRC_LINK_GUARD_LEARNED
    ): ForbiddenSiteEntity? = withContext(Dispatchers.IO) {
        val discovered = InternetBankExplorer.probeUnknownUrlIfBankingPortal(
            rawUrl = url,
            sourceOverride = sourceOverride
        ) ?: return@withContext null

        dao.upsertForbiddenSite(discovered)
        securityPrefs.recordLearnedBankingHabit(
            rawUrlOrPortal = url,
            rawQueryOrTitle = discovered.institutionName
        )
        logSecurityEvent(
            eventType = EVENT_PORTAL_LEARNED,
            title = "Live Internet Probe Blocked Portal: ${discovered.rule}",
            detail = "Detected live banking portal \"${discovered.institutionName}\" at $url and added it to Forbidden Bank Sites.",
            packageName = discovered.rule
        )
        discovered
    }

    suspend fun setAppBlocked(packageName: String, displayName: String, blocked: Boolean) {
        dao.setAppBlocked(packageName, blocked)
        dao.insertSecurityEvent(
            SecurityEventEntity(
                eventType = if (blocked) EVENT_RULE_ENABLED else EVENT_RULE_DISABLED,
                title = if (blocked) "Blocked $displayName" else "Unblocked $displayName",
                detail = if (blocked) {
                    "Access restricted under 2-year savings lock."
                } else {
                    "Administrator removed restriction via PIN verification."
                },
                packageName = packageName
            )
        )
    }

    suspend fun addCustomBlockedApp(packageName: String, displayName: String, category: String) {
        val cleanPkg = packageName.trim()
        val cleanName = displayName.trim().ifBlank { cleanPkg }
        dao.upsertBlockedApp(
            BlockedAppEntity(
                packageName = cleanPkg,
                displayName = cleanName,
                category = category,
                isBlocked = true,
                isCustom = true
            )
        )
        dao.insertSecurityEvent(
            SecurityEventEntity(
                eventType = EVENT_RULE_ENABLED,
                title = "Added custom block: $cleanName",
                detail = "Package $cleanPkg added to active blocklist.",
                packageName = cleanPkg
            )
        )
    }

    suspend fun removeCustomBlockedApp(app: BlockedAppEntity) {
        dao.deleteCustomBlockedApp(app.packageName)
        dao.insertSecurityEvent(
            SecurityEventEntity(
                eventType = EVENT_RULE_DISABLED,
                title = "Removed custom app: ${app.displayName}",
                detail = "Package ${app.packageName} removed by Administrator.",
                packageName = app.packageName
            )
        )
    }

    suspend fun recordBlockedAttempt(packageName: String, appLabel: String) {
        dao.incrementBlockAttempts(packageName)
        val title = "Blocked launch: $appLabel"
        val detail = "VaultLock shield intercepted $packageName."
        dao.insertSecurityEvent(
            SecurityEventEntity(
                eventType = EVENT_BLOCK_INTERCEPTED,
                title = title,
                detail = detail,
                packageName = packageName
            )
        )
        val pkgTokens = packageName.replace('.', ' ').replace('_', ' ')
        securityPrefs.recordLearnedBankingHabit(
            rawUrlOrPortal = null,
            rawQueryOrTitle = "$appLabel $pkgTokens"
        )
    }

    suspend fun logSecurityEvent(eventType: String, title: String, detail: String, packageName: String? = null) {
        dao.insertSecurityEvent(
            SecurityEventEntity(
                eventType = eventType,
                title = title,
                detail = detail,
                packageName = packageName
            )
        )
    }

    suspend fun learnAndBlockBankingPortal(
        url: String,
        habitTermHint: String? = null,
        habitCategory: HabitCategory = HabitCategory.WEB_PORTAL_LOGIN,
        sourceOverride: String = GlobalBankDirectory.SRC_LINK_GUARD_LEARNED
    ): String? = withContext(Dispatchers.IO) {
        val (learnedPortal, learnedHabit) = securityPrefs.recordLearnedBankingHabit(
            rawUrlOrPortal = url,
            rawQueryOrTitle = habitTermHint
        )
        val canonical = learnedPortal ?: return@withContext null
        val pattern = (habitTermHint?.takeIf { it.isNotBlank() } ?: learnedHabit ?: canonical).lowercase()
        val resolvedCategory = if (canonical.contains("chime") || pattern.contains("chime")) {
            HabitCategory.PREPAID_LOGIN
        } else {
            habitCategory
        }
        dao.insertForbiddenSitesIfMissing(
            listOf(
                ForbiddenSiteEntity(
                    rule = canonical,
                    institutionName = habitTermHint?.takeIf { it.isNotBlank() }?.take(64) ?: canonical,
                    category = if (resolvedCategory == HabitCategory.PREPAID_LOGIN) {
                        GlobalBankDirectory.CAT_PREPAID_LOGIN
                    } else {
                        GlobalBankDirectory.CAT_US_BANK
                    },
                    source = sourceOverride,
                    region = "LEARNED",
                    blockedCount = 1,
                    discoveredAt = System.currentTimeMillis()
                )
            )
        )
        val title = "Auto-Learned Bank Login Portal: $canonical"
        val detail = "VaultLock learned this ${resolvedCategory.name.lowercase().replace('_', ' ')} habit ($pattern) at $canonical ($url). Future attempts are blocked automatically across third-party browsers and portal APKs."
        logSecurityEvent(
            eventType = EVENT_PORTAL_LEARNED,
            title = title,
            detail = detail,
            packageName = canonical
        )
        canonical
    }

    suspend fun recordBankingHabitAttempt(
        targetLabel: String,
        urlOrPortal: String,
        habitCategory: HabitCategory,
        isSearchQuery: Boolean
    ) = withContext(Dispatchers.IO) {
        val (learnedPortal, learnedHabit) = securityPrefs.recordLearnedBankingHabit(
            rawUrlOrPortal = if (isSearchQuery) null else urlOrPortal,
            rawQueryOrTitle = targetLabel
        )
        val pattern = (learnedHabit ?: targetLabel.lowercase()).take(120)
        val portal = (learnedPortal ?: com.example.blocker.WebBlockFilter.extractHostFromUrl(urlOrPortal).ifBlank { pattern }).take(256)
        if (!isSearchQuery && portal.contains('.')) {
            dao.insertForbiddenSitesIfMissing(
                listOf(
                    ForbiddenSiteEntity(
                        rule = portal,
                        institutionName = targetLabel.take(64).ifBlank { portal },
                        category = if (habitCategory == HabitCategory.PREPAID_LOGIN) {
                            GlobalBankDirectory.CAT_PREPAID_LOGIN
                        } else {
                            GlobalBankDirectory.CAT_US_BANK
                        },
                        source = GlobalBankDirectory.SRC_LINK_GUARD_LEARNED,
                        region = "LEARNED",
                        blockedCount = 1,
                        discoveredAt = System.currentTimeMillis()
                    )
                )
            )
        }
        val title = if (isSearchQuery) {
            "Blocked & Learned Bank Habit: $targetLabel"
        } else {
            "Blocked Banking Login Portal: $portal"
        }
        val detail = "VaultLock recorded local habit pattern \"$pattern\" (${habitCategory.name.lowercase().replace('_', ' ')}) for $urlOrPortal and reinforced 2-year block."
        logSecurityEvent(
            eventType = EVENT_WEB_BLOCKED,
            title = title,
            detail = detail,
            packageName = portal
        )
    }

    suspend fun addSavingsDeposit(amountCents: Long, note: String, monthNumber: Int) {
        val cleanNote = note.trim().ifBlank { "Month $monthNumber savings deposit" }
        val safeMonth = monthNumber.coerceIn(1, 24)
        dao.insertDeposit(
            SavingsDepositEntity(
                amountCents = amountCents,
                note = cleanNote,
                monthNumber = safeMonth
            )
        )
        dao.insertSecurityEvent(
            SecurityEventEntity(
                eventType = EVENT_SAVINGS_LOGGED,
                title = "Logged entry",
                detail = "Recorded entry for Month $safeMonth."
            )
        )
    }

    suspend fun deleteSavingsDeposit(id: Long) {
        dao.deleteDepositById(id)
    }

    suspend fun getActiveBlockedPackages(): Set<String> {
        return dao.getActiveBlockedPackageNames().toSet()
    }

    suspend fun getAppDisplayName(packageName: String): String {
        return dao.getBlockedApp(packageName)?.displayName
            ?: BankingAppCatalog.friendlySystemAppName(packageName)
            ?: BankingAppCatalog.getCatalogMatch(packageName)?.displayName
            ?: packageName
    }

    suspend fun scanInstalledApps(): Pair<Set<String>, List<InstalledDeviceApp>> = withContext(Dispatchers.IO) {
        val installedLaunchers = DeviceAppScanner.getInstalledLauncherApps(context)
        val installedSet = installedLaunchers.map { it.packageName }.toMutableSet()
        for (known in BankingAppCatalog.knownBankingApps) {
            if (DeviceAppScanner.isPackageInstalled(context, known.packageName)) {
                installedSet.add(known.packageName)
            }
        }
        installedSet to installedLaunchers
    }

    suspend fun scanInstalledBrowsers(): List<InstalledBrowserApp> = withContext(Dispatchers.IO) {
        DeviceAppScanner.getInstalledThirdPartyBrowsers(context)
    }

    suspend fun autoDiscoverAndLockInstalledBanksAndMail(
        installedLaunchers: List<InstalledDeviceApp>,
        learnedHabitTerms: Set<String> = securityPrefs.getConfig().learnedHabitTerms,
        detectedBrowserPackages: Set<String> = DeviceAppScanner.getInstalledBrowserPackageSet(context)
    ): Int = withContext(Dispatchers.IO) {
        val existing = dao.getActiveBlockedPackageNames().toSet()
        val discovered = installedLaunchers
            .filter {
                BankingAppCatalog.isLikelyBankOrMailApp(
                    packageName = it.packageName,
                    displayName = it.displayName,
                    isNonBankCategory = it.isNonBankCategory,
                    learnedHabitTerms = learnedHabitTerms,
                    detectedBrowserPackages = detectedBrowserPackages
                )
            }
            .filter { dao.getBlockedApp(it.packageName) == null }
            .map { app ->
                val category = BankingAppCatalog.inferCategory(app.packageName, app.displayName)
                BlockedAppEntity(
                    packageName = app.packageName,
                    displayName = app.displayName,
                    category = category,
                    isBlocked = true,
                    isCustom = false
                )
            }
        if (discovered.isNotEmpty()) {
            dao.insertBlockedAppsIfMissing(discovered)
            dao.insertSecurityEvent(
                SecurityEventEntity(
                    eventType = EVENT_RULE_ENABLED,
                    title = "Auto-Locked ${discovered.size} Installed App(s)",
                    detail = discovered.joinToString(", ") { it.displayName }
                )
            )
        }
        discovered.count { !existing.contains(it.packageName) }
    }

    /**
     * Triggered in real time when Android broadcasts ACTION_PACKAGE_ADDED.
     * Allows non-bank apps (social media, games, video, research utilities) freely, while
     * immediately detecting, locking, and requesting uninstall for Chime, Yahoo Mail, or banking/prepaid apps.
     */
    suspend fun handleNewlyInstalledPackage(
        packageName: String,
        resolvedLabel: String? = null
    ): BlockedAppEntity? = withContext(Dispatchers.IO) {
        if (packageName.isBlank() || packageName == context.packageName) return@withContext null

        val catalogMatch = BankingAppCatalog.getCatalogMatch(packageName)
        val existing = dao.getBlockedApp(packageName)

        var isNonBankCategory = false
        val pmLabel = try {
            val pm = context.packageManager
            val appInfo = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(
                    packageName,
                    android.content.pm.PackageManager.ApplicationInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            isNonBankCategory = DeviceAppScanner.isNonBankSystemCategory(appInfo)
            pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }

        val displayName = resolvedLabel?.takeIf { it.isNotBlank() }
            ?: pmLabel
            ?: existing?.displayName
            ?: catalogMatch?.displayName
            ?: packageName

        val learnedHabits = securityPrefs.getConfig().learnedHabitTerms
        val detectedBrowsers = DeviceAppScanner.getInstalledBrowserPackageSet(context)
        val isRestrictedInstall = catalogMatch != null ||
            BankingAppCatalog.isLikelyBankOrMailApp(
                packageName = packageName,
                displayName = displayName,
                isNonBankCategory = isNonBankCategory,
                learnedHabitTerms = learnedHabits,
                detectedBrowserPackages = detectedBrowsers
            ) ||
            (existing?.isBlocked == true)

        if (!isRestrictedInstall) return@withContext null

        val category = existing?.category
            ?: BankingAppCatalog.inferCategory(packageName, displayName)

        val entity = BlockedAppEntity(
            packageName = packageName,
            displayName = displayName,
            category = category,
            isBlocked = true,
            isCustom = existing?.isCustom ?: false,
            blockAttemptsCount = existing?.blockAttemptsCount ?: 0
        )
        dao.upsertBlockedApp(entity)
        val title = "Forbidden Install Blocked & Uninstall Prompted: $displayName"
        val detail = "Detected installation of $displayName ($packageName), locked it under VaultLock, and triggered system uninstallation."
        dao.insertSecurityEvent(
            SecurityEventEntity(
                eventType = EVENT_INSTALL_BLOCKED,
                title = title,
                detail = detail,
                packageName = packageName
            )
        )
        val pkgTokens = packageName.replace('.', ' ').replace('_', ' ')
        securityPrefs.recordLearnedBankingHabit(
            rawUrlOrPortal = null,
            rawQueryOrTitle = "$displayName $pkgTokens"
        )
        try {
            val uninstallIntent = android.content.Intent(
                android.content.Intent.ACTION_DELETE,
                android.net.Uri.parse("package:$packageName")
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(uninstallIntent)
        } catch (_: Exception) {
        }
        entity
    }

    suspend fun lockDetectedForegroundBankIfUnlisted(packageName: String): String = withContext(Dispatchers.IO) {
        val existing = dao.getBlockedApp(packageName)
        if (existing != null) {
            if (!existing.isBlocked) {
                dao.setAppBlocked(packageName, true)
            }
            return@withContext existing.displayName
        }

        val resolvedLabel = try {
            val pm = context.packageManager
            val appInfo = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(
                    packageName,
                    android.content.pm.PackageManager.ApplicationInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        } ?: BankingAppCatalog.getCatalogMatch(packageName)?.displayName ?: packageName

        val entity = BlockedAppEntity(
            packageName = packageName,
            displayName = resolvedLabel,
            category = BankingAppCatalog.inferCategory(packageName, resolvedLabel),
            isBlocked = true,
            isCustom = false
        )
        dao.insertBlockedAppsIfMissing(listOf(entity))
        val pkgTokens = packageName.replace('.', ' ').replace('_', ' ')
        securityPrefs.recordLearnedBankingHabit(
            rawUrlOrPortal = null,
            rawQueryOrTitle = "$resolvedLabel $pkgTokens"
        )
        resolvedLabel
    }

    companion object {
        const val EVENT_BLOCK_INTERCEPTED = "BLOCK_INTERCEPTED"
        const val EVENT_TAMPER_ATTEMPT = "TAMPER_ATTEMPT"
        const val EVENT_INSTALL_BLOCKED = "INSTALL_BLOCKED"
        const val EVENT_WEB_BLOCKED = "WEB_BLOCKED"
        const val EVENT_RULE_ENABLED = "RULE_ENABLED"
        const val EVENT_RULE_DISABLED = "RULE_DISABLED"
        const val EVENT_ADMIN_OVERRIDE = "ADMIN_OVERRIDE"
        const val EVENT_PIN_CHANGED = "PIN_CHANGED"
        const val EVENT_SAVINGS_LOGGED = "SAVINGS_LOGGED"
        const val EVENT_LOCK_STARTED = "LOCK_STARTED"
        const val EVENT_ONE_TIME_PIN_USED = "ONE_TIME_PIN_USED"
        const val EVENT_SYSTEM_UPDATE_ALLOWED = "SYSTEM_UPDATE_ALLOWED"
        const val EVENT_PORTAL_LEARNED = "PORTAL_LEARNED"
        const val EVENT_INTERNET_BANK_SYNC = "INTERNET_BANK_SYNC"
        const val EVENT_GOOGLE_RESEARCH_BLOCKED = "GOOGLE_RESEARCH_BLOCKED"

        @Volatile
        private var INSTANCE: VaultRepository? = null

        fun getInstance(context: Context): VaultRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: VaultRepository(
                    context = context.applicationContext,
                    dao = VaultDatabase.getInstance(context).vaultDao(),
                    securityPrefs = SecurityPrefs(context)
                ).also { INSTANCE = it }
            }
        }

        fun formatCents(cents: Long): String {
            val whole = cents / 100
            val rem = kotlin.math.abs(cents % 100)
            return "${"%,d".format(whole)}.${"%02d".format(rem)}"
        }
    }
}
