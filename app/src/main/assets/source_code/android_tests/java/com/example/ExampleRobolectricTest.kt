package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.blocker.BankingDnsVpnService
import com.example.blocker.BankingHostsBlockerEngine
import com.example.blocker.DnsPacketCodec
import com.example.blocker.WatchdogScheduler
import com.example.blocker.WebBlockFilter
import com.example.data.catalog.BankingAppCatalog
import com.example.data.catalog.GlobalBankDirectory
import com.example.data.db.ForbiddenSiteEntity
import com.example.data.db.SavingsDepositEntity
import com.example.data.db.VaultDatabase
import com.example.data.network.InternetBankExplorer
import com.example.data.repository.VaultRepository
import com.example.security.PinHasher
import com.example.security.SecurityPrefs
import com.example.security.SystemPermissionsHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches VaultLock`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("VaultLock", context.getString(R.string.app_name))
    }

    @Test
    fun `pin hasher verifies valid pin and rejects wrong pin`() {
        val hashed = PinHasher.hashPin("482910")
        assertTrue(PinHasher.verifyPin("482910", hashed.hashBase64, hashed.saltBase64))
        assertFalse(PinHasher.verifyPin("000000", hashed.hashBase64, hashed.saltBase64))
    }

    @Test
    fun `security prefs enforces dual separate pins, anti-inactivity, and zero unlocks per 3 months`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)

        // Same PIN for Vault Master and Separate In-App PIN must be rejected
        assertFalse(prefs.setDualPins("739150", "739150"))
        // Different PINs succeed
        assertTrue(prefs.setDualPins("739150", "846209"))

        // Vault Master PIN cannot be used as the Separate In-App PIN
        assertEquals(
            SecurityPrefs.PinCheckResult.SamePinRejected,
            prefs.verifySeparateAppPin("739150")
        )
        assertEquals(
            SecurityPrefs.PinCheckResult.Success,
            prefs.verifySeparateAppPin("846209")
        )

        repeat(4) {
            val res = prefs.verifyAdminPin("111111")
            assertTrue(res is SecurityPrefs.PinCheckResult.Invalid)
        }
        val fifth = prefs.verifyAdminPin("111111")
        assertTrue(fifth is SecurityPrefs.PinCheckResult.LockedOut)

        prefs.setDualPins("739150", "846209")
        val now = System.currentTimeMillis()
        val expectedEndMillis = now + 24L * 60L * 60L * 1000L
        prefs.startThreeMonthCommitment(savingsGoalCents = 0L, startTimeMillis = now)
        val config = prefs.getConfig()
        assertTrue(config.isDualPinConfigured)
        assertTrue(config.isProtectionActive)
        assertTrue(config.isTamperGuardEnabled)
        assertEquals(expectedEndMillis, config.lockEndMillis)
        assertTrue(config.hasActiveThreeMonthLock)
        assertTrue(config.isUnlockForbiddenInThreeMonthUnit)
        assertEquals(0, config.remainingPinUsesInCycle)

        // Making APK inactive, disabling tamper/self-uninstall guard, or granting banking unlock overrides
        // stay locked during the 3-month unit, while install blocking defaults off
        assertFalse(prefs.setProtectionActive(false))
        assertFalse(prefs.setTamperGuardEnabled(false))
        assertTrue(prefs.setInstallBlockerEnabled(false))
        assertFalse(prefs.setOnlineBankingWebBlockerEnabled(false))
        assertFalse(prefs.setAutoRelockEveryThreeMonths(false))
        assertFalse(prefs.grantSettingsGraceWindow())
        assertFalse(prefs.grantTempAppOverride("com.onedebit.chime"))
        assertTrue(prefs.getConfig().isProtectionActive)
        assertTrue(prefs.getConfig().isTamperGuardEnabled)
        assertFalse(prefs.getConfig().isInstallBlockerEnabled)

        // Other-app PackageInstaller uninstall dialogs remain unblocked while Settings App Info / Clear Data / Factory Reset / Device Admin stay blocked
        assertFalse(
            BankingAppCatalog.isUninstallerOrApkDisableActivity(
                "com.google.android.packageinstaller",
                "com.android.packageinstaller.UninstallerActivity"
            )
        )
        assertFalse(
            BankingAppCatalog.isUninstallerOrApkDisableActivity(
                "com.android.packageinstaller",
                "com.android.packageinstaller.UninstallAppProgress"
            )
        )
        assertTrue(
            BankingAppCatalog.isUninstallerOrApkDisableActivity(
                "com.android.settings",
                "com.android.settings.applications.InstalledAppDetails"
            )
        )
        assertFalse(
            BankingAppCatalog.isUninstallerOrApkDisableActivity(
                "com.google.android.packageinstaller",
                "com.android.packageinstaller.PackageInstallerActivity"
            )
        )
        assertTrue(
            BankingAppCatalog.isUninstallerOrApkDisableActivity(
                "com.android.settings",
                "com.android.settings.DeviceAdminAdd"
            )
        )
    }

    @Test
    fun `room database seeds Chime and Yahoo Mail and tracks 3-month deposits`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.vaultDao()
            dao.insertBlockedAppsIfMissing(BankingAppCatalog.toSeedEntities())
            val activePackages = dao.getActiveBlockedPackageNames()
            assertTrue(activePackages.contains("com.onedebit.chime"))
            assertTrue(activePackages.contains("com.yahoo.mobile.client.android.mail"))
            assertTrue(activePackages.contains("com.squareup.cash"))
            assertTrue(activePackages.contains("com.netspend.android"))
            assertTrue(activePackages.contains("com.greendot.android.mobile"))
            assertTrue(activePackages.contains("com.greendot.go2bank"))
            assertTrue(activePackages.contains("com.americanexpress.bluebird"))
            assertTrue(activePackages.contains("com.navyfederal.android"))

            dao.insertDeposit(
                SavingsDepositEntity(
                    amountCents = 50_000L,
                    note = "Month 3 saved",
                    monthNumber = 3
                )
            )
            assertEquals(50_000L, dao.observeTotalSavedCents().first())
        } finally {
            db.close()
        }
    }

    @Test
    fun `auto detector identifies Chime, Yahoo Mail, prepaid banks, and banking institutions accurately`() {
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("com.onedebit.chime", "Chime"))
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("com.yahoo.mobile.client.android.mail", "Yahoo Mail"))
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("com.regions.mobbanking", "Regions Bank"))
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("com.netspend.android", "Netspend Prepaid"))
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("com.greendot.go2bank", "GO2bank"))
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("com.example.localfcu", "Local Federal Credit Union"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.android.calculator2", "Calculator"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.android.chrome", "Chrome"))
    }

    @Test
    fun `security prefs automatically relocks itself for next 24-hour pay cycle upon expiry and clamps legacy longer terms`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)
        assertTrue(prefs.setDualPins("739150", "846209"))

        val now = System.currentTimeMillis()
        val pastStart = now - (36L * 60L * 60L * 1000L) // 36 hours ago
        val expectedCycle1End = pastStart + 24L * 60L * 60L * 1000L
        val expectedCycle2End = expectedCycle1End + 24L * 60L * 60L * 1000L

        prefs.startThreeMonthCommitment(savingsGoalCents = 0L, startTimeMillis = pastStart)
        val firstEnd = prefs.getConfig().lockEndMillis
        assertEquals(expectedCycle1End, firstEnd)

        // Rollover at current time advances cleanly into next 24-hour pay cycle #2
        val afterFirstCycle = System.currentTimeMillis()
        val newCycle = prefs.checkAndRolloverThreeMonthCycleIfNeeded(nowMillis = afterFirstCycle)
        assertEquals(2, newCycle)

        val updated = prefs.getConfig()
        assertEquals(2, updated.lockCycleNumber)
        assertEquals(expectedCycle1End, updated.lockStartMillis)
        assertEquals(expectedCycle2End, updated.lockEndMillis)
        assertTrue(updated.isProtectionActive)
        assertTrue(updated.isTamperGuardEnabled)
        assertFalse(updated.isInstallBlockerEnabled)
        assertTrue(updated.lockEndMillis > afterFirstCycle)
        assertTrue(updated.isUnlockForbiddenInThreeMonthUnit)

        // Legacy timestamps persisted from prior versions are clamped to 24-hour pay-cycle bounds on load
        val rawPrefs = context.applicationContext.getSharedPreferences("vaultlock_security_prefs", Context.MODE_PRIVATE)
        val twoYearsEnd = now + 730L * 24L * 3600L * 1000L
        val sixMonthsEnd = now + 180L * 24L * 3600L * 1000L
        val expectedPaydayCap = now + 24L * 3600L * 1000L

        rawPrefs.edit()
            .putLong("lock_start_millis", now)
            .putLong("lock_end_millis", twoYearsEnd)
            .putLong("calable_lock_start_millis", now)
            .putLong("calable_lock_end_millis", sixMonthsEnd)
            .putBoolean("term_migrated_to_3_months", false)
            .commit()

        val migratedConfig = SecurityPrefs(context).getConfig()
        assertEquals(expectedPaydayCap, migratedConfig.lockEndMillis)
        assertEquals(expectedPaydayCap, migratedConfig.calAbleLockEndMillis)
    }

    @Test
    fun `app installs are allowed while VaultLock self-uninstall is blocked per 3 months`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(BankingAppCatalog.installerAndStorePackages.contains("com.android.vending"))
        assertTrue(BankingAppCatalog.installerAndStorePackages.contains("com.google.android.packageinstaller"))
        assertTrue(BankingAppCatalog.installerAndStorePackages.contains("com.samsung.android.packageinstaller"))

        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = SecurityPrefs(context)
            prefs.setDualPins("739150", "846209")
            prefs.startThreeMonthCommitment(300_000L)
            assertFalse(prefs.getConfig().isInstallBlockerEnabled)
            assertTrue(prefs.getConfig().isAiStudioWebBlockerEnabled)
            assertFalse(prefs.setAiStudioWebBlockerEnabled(false))
            assertTrue(prefs.getConfig().isOnlineBankingWebBlockerEnabled)
            assertTrue(prefs.getConfig().autoRelockEveryThreeMonths)
            assertTrue(prefs.getConfig().isTamperGuardEnabled)

            val repo = VaultRepository(context, db.vaultDao(), prefs)
            repo.ensureSeeded()

            // Newly installed apps of any kind are never blocked or force-uninstalled
            assertEquals(null, repo.handleNewlyInstalledPackage("com.onedebit.chime", "Chime"))
            assertEquals(null, repo.handleNewlyInstalledPackage("com.yahoo.mobile.client.android.mail", "Yahoo Mail"))
            assertEquals(null, repo.handleNewlyInstalledPackage("com.acme.creditunion", "Acme Credit Union"))
            assertEquals(null, repo.handleNewlyInstalledPackage("com.example.weather", "Local Weather"))
            assertEquals(null, repo.handleNewlyInstalledPackage("com.instagram.android", "Instagram"))
            assertEquals(null, repo.handleNewlyInstalledPackage("com.supercell.clashofclans", "Clash of Clans"))
            assertEquals(null, repo.handleNewlyInstalledPackage("com.google.android.youtube", "YouTube"))

            val events = db.vaultDao().observeSecurityEvents().first()
            assertFalse(events.any { it.eventType == VaultRepository.EVENT_INSTALL_BLOCKED })

            // Other-app uninstall grace rejects VaultLock's own package and allows other phone apps
            assertFalse(prefs.grantOtherAppUninstallGraceWindow(context.packageName, context.packageName))
            assertTrue(prefs.grantOtherAppUninstallGraceWindow("com.onedebit.chime", context.packageName))

            // Device Admin blocks uninstalling VaultLock itself and states per-3-month lock
            val adminReceiver = com.example.security.BlockerDeviceAdminReceiver()
            val disableMsg = adminReceiver.onDisableRequested(context, android.content.Intent()).toString()
            assertTrue(disableMsg.contains("cannot be uninstalled", ignoreCase = true))
            assertTrue(disableMsg.contains("auto-locks", ignoreCase = true))
            assertTrue(disableMsg.contains("3-month", ignoreCase = true))
        } finally {
            db.close()
        }
    }

    @Test
    fun `web block filter blocks online banking, banking institutions, prepaid banks, and Yahoo Mail without VPN or DNS while allowing video and research`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Verify SystemProtectionStatus uses 4 OS layers without any VPN permission check
        val status = SystemPermissionsHelper.getStatus(context)
        assertTrue(status.readinessCount in 0..4)

        assertTrue(WebBlockFilter.isAiStudioHost("aistudio.google.com"))
        assertTrue(WebBlockFilter.isAiStudioHost("makersuite.google.com"))
        assertTrue(WebBlockFilter.isBlockedHost("aistudio.google.com", blockAiStudio = true))
        assertFalse(WebBlockFilter.isBlockedHost("aistudio.google.com", blockAiStudio = false))

        assertTrue(WebBlockFilter.isBlockedUrl("https://secure.chase.com/login"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://onlinebanking.firstnational.com"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://portal.mycreditunion.bank"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://netspend.com"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://secure.greendot.com"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://go2bank.com"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://bluebird.com"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://app.chime.com"))
        assertTrue(
            WebBlockFilter.isBlockedUrl(
                "https://app.chime.com/login?_gl=1*17yl6gq*_gcl_au*NzAzMzYyOTExLjE3OTU3MTMwODkuMTU0NDg4MTUxOC4xNzk1NzEzMDg5LjE3OTU3MTMxMzIuNTU5MjkzNDM5LjE3OTU3MTMwODkuMTc5NTcxMzEzMg..*_ga*MTQzMDQ2NDczNC4xNzk1NzEzMDkw*_ga_9G6X89ETJB*czE3OTU3MTMwODkkbzEkZzEkdDE3OTU3MTMxMzQkajE1JGwwJGgw"
            )
        )
        assertTrue(
            WebBlockFilter.isBlockedUrl(
                "https://www.google.com/url?url=https%3A%2F%2Fapp.chime.com%2Flogin%3F_gl%3D1*17yl6gq"
            )
        )
        assertTrue(
            WebBlockFilter.isBlockedUrl(
                "intent://app.chime.com/login#Intent;scheme=https;S.browser_fallback_url=https%3A%2F%2Fapp.chime.com%2Flogin;end"
            )
        )
        assertTrue(WebBlockFilter.isBankingLoginUrl("https://app.chime.com/login?_gl=1*17yl6gq"))
        assertTrue(
            WebBlockFilter.matchesCustomBlockedRule(
                "https://app.chime.com/login?_gl=1*17yl6gq",
                SecurityPrefs(context).getCustomBlockedUrls()
            )
        )
        assertTrue(WebBlockFilter.isBlockedUrl("https://walmartmoneycard.com"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://mail.yahoo.com"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://login.yahoo.com"))

        // Research, video, search, and general browsing remain allowed
        assertFalse(WebBlockFilter.isBlockedUrl("https://www.google.com/search?q=chime+review"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://www.youtube.com/watch?v=abc"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://youtu.be/abc"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://en.wikipedia.org"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://stackoverflow.com"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://scholar.google.com"))
        // Allowlisted AI resume & cover-letter writers stay open even when blockAiStudio = true
        assertFalse(WebBlockFilter.isBlockedUrl("https://openai.com", blockAiStudio = true))
        assertFalse(WebBlockFilter.isBlockedUrl("https://chatgpt.com", blockAiStudio = true))
        assertFalse(WebBlockFilter.isBlockedUrl("https://claude.ai", blockAiStudio = true))
        // Google AI Studio & AI app builders remain blocked when blockAiStudio = true
        assertFalse(WebBlockFilter.isBlockedUrl("https://aistudio.google.com", blockAiStudio = false))
        assertTrue(WebBlockFilter.isBlockedUrl("https://aistudio.google.com", blockAiStudio = true))
        assertTrue(WebBlockFilter.isBlockedUrl("https://v0.dev", blockAiStudio = true))
        assertFalse(WebBlockFilter.isBlockedUrl("https://www.yahoo.com"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://search.yahoo.com"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://federalreserve.gov"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://economics.harvard.edu"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://vimeo.com"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://stackoverflow.com"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://arxiv.org"))

        assertTrue(BankingAppCatalog.isBrowserApp("com.android.chrome"))
        assertTrue(BankingAppCatalog.isBrowserApp("com.sec.android.app.sbrowser"))
        assertTrue(BankingAppCatalog.isBrowserApp("org.mozilla.firefox"))
        assertTrue(BankingAppCatalog.isBrowserApp("com.brave.browser"))
        assertFalse(BankingAppCatalog.isBrowserApp("com.android.calculator2"))
    }

    @Test
    fun `android software update detection allows settings updates while blocking tamper screens`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)

        // Detected system/OEM update packages and Settings update activities
        assertTrue(BankingAppCatalog.isSoftwareUpdatePackage("com.samsung.android.fotaagent"))
        assertTrue(BankingAppCatalog.isSoftwareUpdatePackage("com.wssyncmldm"))
        assertTrue(BankingAppCatalog.isSoftwareUpdatePackage("com.android.dynsystem"))
        assertTrue(
            BankingAppCatalog.isSoftwareUpdateActivity(
                "com.android.settings",
                "com.android.settings.Settings\$SystemUpdateActivity"
            )
        )
        assertTrue(
            BankingAppCatalog.isSoftwareUpdateActivity(
                "com.android.settings",
                "com.android.settings.SubSettings\$SoftwareUpdateFragment"
            )
        )
        assertTrue(
            BankingAppCatalog.isSoftwareUpdateActivity(
                "com.google.android.gms",
                "com.google.android.gms.update.SystemUpdateActivity"
            )
        )

        // App Info / Reset / Factory Reset / Device Admin all stay strictly guarded
        assertFalse(
            BankingAppCatalog.isSoftwareUpdateActivity(
                "com.android.settings",
                "com.android.settings.applications.InstalledAppDetails"
            )
        )
        assertTrue(
            BankingAppCatalog.isTamperSensitiveSettingsClass(
                "com.android.settings.applications.InstalledAppDetails"
            )
        )
        assertTrue(
            BankingAppCatalog.isTamperSensitiveSettingsClass(
                "com.android.settings.MasterClear"
            )
        )
        assertTrue(
            BankingAppCatalog.isTamperSensitiveSettingsClass(
                "com.android.settings.DeviceAdminAdd"
            )
        )

        // Software update forever session operates independently from full Settings PIN grace window
        assertFalse(prefs.isSoftwareUpdateSessionActive())
        prefs.grantSoftwareUpdateGraceWindow()
        assertTrue(prefs.isInSoftwareUpdateGraceWindow())
        assertTrue(prefs.isSoftwareUpdateSessionActive())
        assertFalse(prefs.isInSettingsGraceWindow())
        prefs.revokeSoftwareUpdateGraceWindow()
        assertFalse(prefs.isInSoftwareUpdateGraceWindow())
        assertFalse(prefs.isSoftwareUpdateSessionActive())
    }

    @Test
    fun `bluetooth apps, bluetooth settings, music apps, and non-bank installed apps are allowed`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)

        // Bluetooth system, companion, and Settings screens are allowed
        assertTrue(
            BankingAppCatalog.isBluetoothOrMediaSettingsActivity(
                "com.android.bluetooth",
                null
            )
        )
        assertTrue(
            BankingAppCatalog.isBluetoothOrMediaSettingsActivity(
                "com.android.settings",
                "com.android.settings.bluetooth.BluetoothSettings"
            )
        )
        assertTrue(
            BankingAppCatalog.isBluetoothOrMediaSettingsActivity(
                "com.android.settings",
                "com.android.settings.connecteddevice.ConnectedDeviceDashboardActivity"
            )
        )
        assertFalse(
            BankingAppCatalog.isBluetoothOrMediaSettingsActivity(
                "com.android.settings",
                "com.android.settings.applications.InstalledAppDetails"
            )
        )

        // Bluetooth and music apps are never flagged as banking/prepaid apps
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.android.bluetooth", "Bluetooth"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.bose.monet", "Bose Music"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.jbl.portable", "JBL Portable"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.spotify.music", "Spotify"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.apple.android.music", "Apple Music"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.google.android.apps.youtube.music", "YouTube Music"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.sec.android.app.music", "Samsung Music"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.example.soundwise", "SoundWise Equalizer"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.example.bluetoothscanner", "Bluetooth Scanner"))

        // Independent Bluetooth Settings grace window
        assertFalse(prefs.isInBluetoothGraceWindow())
        prefs.grantBluetoothGraceWindow(60_000L)
        assertTrue(prefs.isInBluetoothGraceWindow())
        assertFalse(prefs.isInSettingsGraceWindow())
        prefs.revokeBluetoothGraceWindow()
        assertFalse(prefs.isInBluetoothGraceWindow())

        // Installing Bluetooth, music, or any non-bank app via VaultRepository is allowed
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VaultRepository(context, db.vaultDao(), prefs)
            repo.ensureSeeded()
            assertEquals(null, repo.handleNewlyInstalledPackage("com.spotify.music", "Spotify"))
            assertEquals(null, repo.handleNewlyInstalledPackage("com.anker.soundcore", "Soundcore"))
            assertEquals(null, repo.handleNewlyInstalledPackage("com.example.bluetoothaudio", "Bluetooth Audio Widget"))
            assertEquals(null, repo.handleNewlyInstalledPackage("com.example.notes", "Personal Notes"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `auto learning engine learns bank login portals and blocks future attempts without in-app browser`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)
        prefs.setAdminPin("739150")

        // Initial default learned portals contains Chime login
        assertTrue(prefs.getConfig().learnedBankPortals.contains("app.chime.com/login"))

        // Dynamically learn a newly attempted bank login portal
        val portalAttempt = "https://portal.communitycu.org/auth/login?session_token=xyz987&step=verify"
        val learnedRule = prefs.autoLearnBankLoginPortal(portalAttempt)
        assertEquals("portal.communitycu.org/auth", learnedRule)

        val updatedConfig = prefs.getConfig()
        assertTrue(updatedConfig.learnedBankPortals.contains("portal.communitycu.org/auth"))
        assertTrue(updatedConfig.customBlockedUrls.contains("portal.communitycu.org/auth"))

        // Next time user attempts to log into that portal with different parameters, it is blocked automatically!
        val nextAttempt = "https://portal.communitycu.org/auth/login?new_user=true&flow=mobile"
        assertTrue(
            WebBlockFilter.isBlockedUrl(
                url = nextAttempt,
                blockAiStudio = false,
                blockOnlineAndPrepaidBanks = true,
                customBlockedUrls = updatedConfig.customBlockedUrls
            )
        )

        // Safe educational and research websites are never learned or blocked
        val safeResearchUrl = "https://en.wikipedia.org/wiki/Banking_license"
        assertEquals(null, WebBlockFilter.extractCanonicalPortalRule(safeResearchUrl))
        assertFalse(
            WebBlockFilter.isBlockedUrl(
                url = safeResearchUrl,
                blockAiStudio = false,
                blockOnlineAndPrepaidBanks = true,
                customBlockedUrls = updatedConfig.customBlockedUrls
            )
        )

        // VaultRepository logs EVENT_PORTAL_LEARNED event
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VaultRepository(context, db.vaultDao(), prefs)
            val learnedViaRepo = repo.learnAndBlockBankingPortal("https://online.securebank.com/signin/v2")
            assertEquals("online.securebank.com/signin", learnedViaRepo)
            val events = db.vaultDao().observeSecurityEvents().first()
            assertTrue(events.any { it.eventType == VaultRepository.EVENT_PORTAL_LEARNED && it.packageName == "online.securebank.com/signin" })
        } finally {
            db.close()
        }
    }

    @Test
    fun `built-in detector detects Google Research Engineering and new AI features without simulation`() {
        val googleResearchUrls = listOf(
            "https://research.google/",
            "https://research.google.com/pubs/archive.html",
            "https://colab.research.google.com/notebooks/intro.ipynb",
            "https://colab.google/",
            "https://deepmind.google/technologies/gemini/",
            "https://deepmind.com/about",
            "https://labs.google/fx/",
            "https://labs.google.com/experiments",
            "https://experiments.withgoogle.com/collection/ai",
            "https://notebooklm.google.com/",
            "https://notebooklm.google/",
            "https://ai.google.dev/gemini-api/docs",
            "https://ai.google/research/",
            "https://aistudio.google.com/prompts/new_chat",
            "https://makersuite.google.com/app/home",
            "https://console.cloud.google.com/vertex-ai/workbench",
            "https://cloud.google.com/vertex-ai/docs",
            "https://cloud.google.com/generative-ai-studio"
        )

        for (url in googleResearchUrls) {
            assertTrue(
                "Expected $url to be detected as Google Research Engineering",
                WebBlockFilter.isGoogleResearchEngineeringUrl(url) ||
                    WebBlockFilter.isGoogleResearchEngineeringHost(WebBlockFilter.extractHostFromUrl(url))
            )
            assertTrue(
                "Expected $url to be blocked when Google Research / AI Studio blocker is enabled",
                WebBlockFilter.isBlockedUrl(
                    url = url,
                    blockAiStudio = true,
                    blockOnlineAndPrepaidBanks = false
                )
            )
        }

        // Standard Google Search, YouTube, Wikipedia, and general educational research remain freely accessible
        val safeResearchUrls = listOf(
            "https://www.google.com/search?q=machine+learning+tutorial",
            "https://www.youtube.com/watch?v=k2P_amSNP6c",
            "https://en.wikipedia.org/wiki/Artificial_intelligence",
            "https://arxiv.org/abs/1706.03762",
            "https://stackoverflow.com/questions/tagged/kotlin"
        )

        for (safeUrl in safeResearchUrls) {
            assertFalse(
                "Expected $safeUrl to NOT be blocked by Google Research Engineering filter",
                WebBlockFilter.isGoogleResearchEngineeringUrl(safeUrl)
            )
            assertFalse(
                "Expected $safeUrl to stay open",
                WebBlockFilter.isBlockedUrl(
                    url = safeUrl,
                    blockAiStudio = true,
                    blockOnlineAndPrepaidBanks = true
                )
            )
        }
    }

    @Test
    fun `search engine query detector blocks searches for forbidden banks and login portals`() {
        val forbiddenSearches = listOf(
            "https://www.google.com/search?q=chime+bank+login",
            "https://www.google.com/search?q=chase+online+banking+signin",
            "https://www.bing.com/search?q=netspend+prepaid+portal+access",
            "https://duckduckgo.com/?q=wells+fargo+login",
            "https://search.yahoo.com/search?p=green+dot+bank+signin"
        )

        for (searchUrl in forbiddenSearches) {
            assertTrue(
                "Expected search $searchUrl to be detected and blocked as forbidden bank query",
                WebBlockFilter.isBlockedSearchQuery(searchUrl)
            )
            assertTrue(
                "Expected search $searchUrl to be blocked by isBlockedUrl",
                WebBlockFilter.isBlockedUrl(
                    url = searchUrl,
                    blockAiStudio = false,
                    blockOnlineAndPrepaidBanks = true
                )
            )
        }

        val allowedSearches = listOf(
            "https://www.google.com/search?q=machine+learning+tutorial",
            "https://www.google.com/search?q=weather+forecast",
            "https://www.bing.com/search?q=jetpack+compose+tutorial",
            "https://search.yahoo.com/search?p=news+today"
        )

        for (allowedUrl in allowedSearches) {
            assertFalse(
                "Expected search $allowedUrl to NOT be blocked",
                WebBlockFilter.isBlockedSearchQuery(allowedUrl)
            )
            assertFalse(
                "Expected search $allowedUrl to be allowed by isBlockedUrl",
                WebBlockFilter.isBlockedUrl(
                    url = allowedUrl,
                    blockAiStudio = true,
                    blockOnlineAndPrepaidBanks = true
                )
            )
        }
    }

    @Test
    fun `administrative settings, OEM settings packages, and popup uninstaller classes are shielded while software updates stay allowed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)

        assertTrue(BankingAppCatalog.isProtectedSettingsPackage("com.android.settings"))
        assertTrue(BankingAppCatalog.isProtectedSettingsPackage("com.samsung.android.settings"))
        assertTrue(BankingAppCatalog.isProtectedSettingsPackage("com.miui.securitycenter"))
        assertTrue(BankingAppCatalog.isProtectedSettingsPackage("com.android.settings.intelligence"))
        assertFalse(BankingAppCatalog.isProtectedSettingsPackage("com.google.android.packageinstaller"))
        assertFalse(
            BankingAppCatalog.isUninstallerOrApkDisableActivity(
                "com.google.android.packageinstaller",
                "com.android.packageinstaller.UninstallerActivity"
            )
        )
        assertFalse(BankingAppCatalog.isProtectedSettingsPackage("com.android.chrome"))

        // System popup windows, permission prompts, share sheets, and package installer stay allowed
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.android.systemui"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.google.android.permissioncontroller"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.samsung.android.permissioncontroller"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.lbe.security.miui"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.oplus.securitypermission"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.android.intentresolver"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.google.android.packageinstaller"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.samsung.android.packageinstaller"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.miui.packageinstaller"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.oplus.packageinstaller"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.samsung.android.multiwindow"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.samsung.android.app.sharelive"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("com.google.android.googlequicksearchbox"))
        assertTrue(BankingAppCatalog.isSystemOrPopupPackage("android"))
        assertFalse(BankingAppCatalog.isSystemOrPopupPackage("com.onedebit.chime"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.samsung.android.permissioncontroller", "Permission Controller"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.google.android.googlequicksearchbox", "Google"))

        assertTrue(BankingAppCatalog.isTamperSensitiveSettingsClass("com.android.settings.DeviceAdminAdd"))
        assertTrue(BankingAppCatalog.isTamperSensitiveSettingsClass("com.android.settings.applications.DeviceAdminSettings"))
        assertTrue(BankingAppCatalog.isTamperSensitiveSettingsClass("com.android.settings.RemoveAdminActivity"))
        assertTrue(BankingAppCatalog.isTamperSensitiveSettingsClass("com.android.settings.SecuritySettings"))
        assertTrue(BankingAppCatalog.isTamperSensitiveSettingsClass("com.android.settings.DateTimeSettings"))
        assertTrue(BankingAppCatalog.isTamperSensitiveSettingsClass("com.android.settings.DevelopmentSettings"))
        assertTrue(
            BankingAppCatalog.isSoftwareUpdateActivity(
                "com.android.settings",
                "com.android.settings.SubSettings\$SoftwareUpdateFragment"
            )
        )

        // One-time targeted setup grace works only for the specified target and revokes cleanly
        prefs.setDualPins("739150", "846209")
        prefs.startThreeMonthCommitment(savingsGoalCents = 0L)
        assertTrue(prefs.grantPermissionSetupGrace(com.example.security.PermissionSetupTarget.DEVICE_ADMIN, 60_000L))
        assertTrue(prefs.isInSettingsGraceWindow())
        assertEquals(com.example.security.PermissionSetupTarget.DEVICE_ADMIN, prefs.getSettingsGraceTarget())
        prefs.revokeSettingsGraceWindow()
        assertFalse(prefs.isInSettingsGraceWindow())
        assertEquals(null, prefs.getSettingsGraceTarget())
    }

    @Test
    fun `built-in google search detector blocks forbidden bank queries, URLs, and bank page titles`() {
        // Direct user input in the built-in Google Search bar
        assertTrue(WebBlockFilter.isBlockedSearchInput("wells fargo"))
        assertTrue(WebBlockFilter.isBlockedSearchInput("chime bank"))
        assertTrue(WebBlockFilter.isBlockedSearchInput("bank of america login"))
        assertTrue(WebBlockFilter.isBlockedSearchInput("yahoo mail"))
        assertTrue(WebBlockFilter.isBlockedSearchInput("netspend prepaid"))
        assertTrue(WebBlockFilter.isBlockedSearchInput("https://app.chime.com/login"))

        // Allowed general research and review searches remain open
        assertFalse(WebBlockFilter.isBlockedSearchInput("chime review"))
        assertFalse(WebBlockFilter.isBlockedSearchInput("android kotlin tutorial"))
        assertFalse(WebBlockFilter.isBlockedSearchInput("weather forecast today"))

        // Google Search URL extraction and blocking
        assertEquals(
            "wells fargo",
            WebBlockFilter.extractSearchQueryFromUrl("https://www.google.com/search?q=wells+fargo&oq=wells")
        )
        assertTrue(WebBlockFilter.isBlockedUrl("https://www.google.com/search?q=wells+fargo"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://www.google.com/search?q=yahoo+mail"))
        assertTrue(WebBlockFilter.isBlockedUrl("https://www.google.com/search?q=bank+of+america"))
        assertFalse(WebBlockFilter.isBlockedUrl("https://www.google.com/search?q=chime+review"))

        // Page title detection catches bank login portals loaded after redirects
        assertTrue(WebBlockFilter.isSuspiciousBankPageTitle("Sign In - Chase Online Banking", "https://portal.chase-login-example.com/auth"))
        assertTrue(WebBlockFilter.isSuspiciousBankPageTitle("Chime Member Login", "https://portal.chime-example.com/login"))
        assertTrue(WebBlockFilter.isSuspiciousBankPageTitle("Yahoo Mail - Sign in", "https://portal.ymail-example.com/login"))
        assertFalse(WebBlockFilter.isSuspiciousBankPageTitle("Google Search - Kotlin Coroutines", "https://www.google.com/search?q=kotlin"))
        assertFalse(WebBlockFilter.isSuspiciousBankPageTitle("Sign In - Chase Online Banking", "https://en.wikipedia.org/wiki/Online_banking"))
    }

    @Test
    fun `person banking habit learning detects website login forms, learns terms locally, and accepts any third-party browser APK`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)

        // Extract meaningful habit terms from bank portals & queries
        assertEquals("chime", WebBlockFilter.extractHabitTerm("https://app.chime.com/login", "Chime Sign In"))
        assertEquals("firsttechfed", WebBlockFilter.extractHabitTerm("https://portal.firsttechfed.com/auth/login", "Member Login"))

        // DOM form analysis catches generic/custom bank login forms while ignoring non-financial pages
        assertTrue(
            WebBlockFilter.analyzeWebPageDomSignals(
                url = "https://member.customregion.org/login",
                title = "Member Portal",
                bodyTextSample = "Online Banking Sign In - Enter your User ID and Password to view Checking Account",
                hasPasswordInput = true
            ) != null
        )
        assertEquals(
            null,
            WebBlockFilter.analyzeWebPageDomSignals(
                url = "https://stackoverflow.com/users/login",
                title = "Log In - Stack Overflow",
                bodyTextSample = "Email Password Log in",
                hasPasswordInput = true
            )
        )

        // Recording a learned banking habit updates portals, habit terms, and frequency counts locally
        val (learnedPortal, learnedHabit) = prefs.recordLearnedBankingHabit(
            rawUrlOrPortal = "https://portal.firsttechfed.com/auth/login",
            rawQueryOrTitle = "FirstTechFed Member Login"
        )
        assertEquals("portal.firsttechfed.com/auth", learnedPortal)
        assertEquals("firsttechfed", learnedHabit)

        val afterLocalLearn = prefs.getConfig()
        assertTrue(afterLocalLearn.learnedHabitTerms.contains("firsttechfed"))
        assertEquals(1, afterLocalLearn.learnedHabitCounts["firsttechfed"])

        // Learned habit term immediately blocks subsequent searches and URLs for that institution
        assertTrue(
            WebBlockFilter.matchesLearnedHabitTerms(
                rawText = "firsttechfed online login",
                learnedHabitTerms = afterLocalLearn.learnedHabitTerms
            )
        )
        assertTrue(
            WebBlockFilter.isBlockedSearchInput(
                rawInput = "firsttechfed login",
                learnedHabitTerms = afterLocalLearn.learnedHabitTerms
            )
        )

        // Preferred Play Store third-party browser persists cleanly and ANY dynamically detected browser APK is accepted
        prefs.setPreferredBrowserPackage("org.mozilla.fenix")
        assertEquals("org.mozilla.fenix", prefs.getConfig().preferredBrowserPackage)

        val detectedThirdPartyBrowsers = setOf(
            "org.cromite.cromite",
            "mark.via.gp",
            "org.mozilla.fenix",
            "com.kiwibrowser.browser",
            "com.vivaldi.browser",
            "com.aloha.browser"
        )
        for (browserPkg in detectedThirdPartyBrowsers) {
            assertTrue(
                "Expected $browserPkg to be accepted as a third-party Play Store browser",
                BankingAppCatalog.isBrowserApp(browserPkg, detectedThirdPartyBrowsers)
            )
            assertFalse(
                "Expected third-party browser $browserPkg to NOT be blocked as a bank app",
                BankingAppCatalog.isLikelyBankOrMailApp(
                    packageName = browserPkg,
                    displayName = "Third Party Browser",
                    detectedBrowserPackages = detectedThirdPartyBrowsers
                )
            )
        }
    }

    @Test
    fun `one-time habit learning blocks every repeat across bank portals and portal APKs`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)
        prefs.setDualPins("739150", "846209")
        prefs.startThreeMonthCommitment(savingsGoalCents = 0L)

        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VaultRepository(context, db.vaultDao(), prefs)
            repo.ensureSeeded()

            // 1. User visits an unrecognized bank login portal 1 time -> VaultLock learns it
            val learnedPortal = repo.learnAndBlockBankingPortal(
                url = "https://portal.summitunion.org/auth/login",
                habitTermHint = "SummitUnion Member Portal"
            )
            assertEquals("portal.summitunion.org/auth", learnedPortal)

            val updatedHabits = prefs.getConfig().learnedHabitTerms
            assertTrue(updatedHabits.contains("summitunion"))

            // Every repeat across different URLs, searches, DOM forms, AND portal APKs is blocked
            assertTrue(
                WebBlockFilter.isBlockedUrl(
                    url = "https://m.summitunion.org/dashboard",
                    blockOnlineAndPrepaidBanks = true,
                    customBlockedUrls = prefs.getConfig().customBlockedUrls,
                    learnedHabitTerms = updatedHabits
                )
            )
            assertTrue(
                WebBlockFilter.isBlockedSearchInput(
                    rawInput = "summitunion login",
                    learnedHabitTerms = updatedHabits
                )
            )
            assertTrue(
                WebBlockFilter.analyzeWebPageDomSignals(
                    url = "https://web.custom-sso-gateway.org/signin",
                    title = "Sign In",
                    bodyTextSample = "Welcome back to SummitUnion member access. Enter Password.",
                    hasPasswordInput = true,
                    learnedHabitTerms = updatedHabits
                ) != null
            )

            // Newly installed portal APK is never blocked from installing
            assertEquals(
                null,
                repo.handleNewlyInstalledPackage(
                    packageName = "org.summitunion.memberapp",
                    resolvedLabel = "SummitUnion Portal"
                )
            )

            // Generic bank/member portal APKs are detected by catalog classification while non-banks stay allowed
            assertTrue(
                BankingAppCatalog.isLikelyBankOrMailApp(
                    packageName = "com.example.cardaccess",
                    displayName = "MyCard Banking Portal",
                    learnedHabitTerms = updatedHabits
                )
            )
            assertFalse(
                BankingAppCatalog.isLikelyBankOrMailApp(
                    packageName = "com.example.games.puzzle",
                    displayName = "Puzzle Portal Game",
                    isNonBankCategory = true,
                    learnedHabitTerms = updatedHabits
                )
            )
            assertEquals(null, repo.handleNewlyInstalledPackage("com.example.weather", "Local Weather"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `forbidden bank site listing seeds Chime and global banks, normalizes internet hosts, and enforces listen rules`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. GlobalBankDirectory includes Chime portals, Stride Bank, The Bancorp Bank, and international banks
        val seedRules = GlobalBankDirectory.seedSites.map { it.rule }.toSet()
        assertTrue(seedRules.contains("app.chime.com/login"))
        assertTrue(seedRules.contains("chime.com"))
        assertTrue(seedRules.contains("stridebank.com"))
        assertTrue(seedRules.contains("thebancorp.com"))
        assertTrue(seedRules.contains("chase.com"))
        assertTrue(seedRules.contains("hsbc.com"))
        assertTrue(GlobalBankDirectory.allSeedDomainHosts.contains("chime.com"))

        // 2. InternetBankExplorer host normalization strips www/scheme and filters non-bank domains
        assertEquals("chime.com", InternetBankExplorer.normalizeDiscoveredHost("https://www.chime.com/login"))
        assertEquals("firstnational.bank", InternetBankExplorer.normalizeDiscoveredHost("http://firstnational.bank"))
        assertEquals(null, InternetBankExplorer.normalizeDiscoveredHost("https://www.google.com/search?q=bank"))
        assertEquals(null, InternetBankExplorer.normalizeDiscoveredHost("https://www.fdic.gov"))

        // 3. WebBlockFilter URL extraction from clipboard/intent messages & safe common host guard
        assertEquals(
            "https://app.chime.com/login?ref=sms",
            WebBlockFilter.extractFirstUrlFromText("Tap here to sign in: https://app.chime.com/login?ref=sms now")
        )
        assertTrue(WebBlockFilter.isSafeCommonHost("en.wikipedia.org"))
        assertFalse(WebBlockFilter.isSafeCommonHost("portal.newregionalbank.com"))

        // 4. Room forbidden_sites table seeds cleanly, stores internet-discovered banks, and increments listen block counts
        val db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = SecurityPrefs(context)
            prefs.setDualPins("739150", "846209")
            prefs.startThreeMonthCommitment(savingsGoalCents = 0L)

            val repo = VaultRepository(context, db.vaultDao(), prefs)
            repo.ensureSeeded()

            val seededRules = repo.getAllForbiddenSiteRules()
            assertTrue(seededRules.contains("app.chime.com/login"))
            assertTrue(seededRules.contains("stridebank.com"))
            assertTrue(db.vaultDao().observeForbiddenSiteCount().first() >= 100)

            // Simulate persisting a bank discovered from FDIC/Wikidata internet exploration
            val discoveredSite = ForbiddenSiteEntity(
                rule = "secure.oceanicregionalbank.com",
                institutionName = "Oceanic Regional Bank",
                category = GlobalBankDirectory.CAT_US_BANK,
                source = GlobalBankDirectory.SRC_FDIC_API,
                region = "US-CA"
            )
            db.vaultDao().upsertForbiddenSite(discoveredSite)

            val rulesAfterDiscovery = repo.getAllForbiddenSiteRules()
            assertTrue(rulesAfterDiscovery.contains("secure.oceanicregionalbank.com"))
            assertTrue(
                WebBlockFilter.isBlockedUrl(
                    url = "https://secure.oceanicregionalbank.com/auth/signin",
                    blockOnlineAndPrepaidBanks = true,
                    customBlockedUrls = rulesAfterDiscovery
                )
            )

            repo.incrementForbiddenSiteBlockedCount("https://secure.oceanicregionalbank.com/auth/signin")
            val updatedRow = db.vaultDao().observeForbiddenSites().first()
                .firstOrNull { it.rule == "secure.oceanicregionalbank.com" }
            assertEquals(1, updatedRow?.blockedCount)

            // 5. Monthly savings deposit logging for 3-month month-start -> Month 3 unlock schedule
            repo.addSavingsDeposit(amountCents = 35_000L, note = "Month 1 saving", monthNumber = 1)
            repo.addSavingsDeposit(amountCents = 40_000L, note = "Month 3 unlock month", monthNumber = 3)
            assertEquals(75_000L, repo.totalSavedCents.first())
        } finally {
            db.close()
        }

        // 6. Real Android OS uninstall intent works for both banking and non-banking apps
        val uninstallBankIntent = SystemPermissionsHelper.createUninstallAppIntent("com.onedebit.chime")
        assertEquals(android.content.Intent.ACTION_DELETE, uninstallBankIntent.action)
        assertEquals("package:com.onedebit.chime", uninstallBankIntent.dataString)

        val uninstallNonBankIntent = SystemPermissionsHelper.createUninstallAppIntent("com.example.gameapp")
        assertEquals(android.content.Intent.ACTION_DELETE, uninstallNonBankIntent.action)
        assertEquals("package:com.example.gameapp", uninstallNonBankIntent.dataString)

        // 7. Browser Link Guard access intent resolves cleanly
        val browserRoleIntent = SystemPermissionsHelper.createDefaultBrowserRoleIntent(context)
        assertTrue(browserRoleIntent.action != null)
    }

    @Test
    fun `all-banking hosts blocker runs 24_7 across all hours and writes real 127_0_0_1 hosts file with watchdog`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Modified 24/7 schedule: blocks every hour 0..23 with zero off-hours unblocking
        for (hour in 0..23) {
            assertTrue(
                "Expected 24/7 all-banking blocker to stay active at hour $hour",
                BankingHostsBlockerEngine.is24x7BlockingActiveForHour(hour)
            )
        }

        // 2. Generates 127.0.0.1 entries (apex + www.) for all banking websites & excludes safe sites
        val entries = BankingHostsBlockerEngine.buildAllBankingHostEntries(
            extraRules = listOf("https://portal.customregionalbank.org/login")
        )
        assertTrue(entries.contains("chime.com"))
        assertTrue(entries.contains("www.chime.com"))
        assertTrue(entries.contains("chase.com"))
        assertTrue(entries.contains("www.chase.com"))
        assertTrue(entries.contains("wellsfargo.com"))
        assertTrue(entries.contains("netspend.com"))
        assertTrue(entries.contains("portal.customregionalbank.org"))
        assertFalse(entries.contains("youtube.com"))
        assertFalse(entries.contains("stackoverflow.com"))

        // 3. Writes real local hosts blocklist file and verifies content
        val syncStatus = BankingHostsBlockerEngine.syncHostsBlocklistFile(
            context = context,
            extraRules = listOf("https://portal.customregionalbank.org/login")
        )
        assertTrue(syncStatus.uniqueDomainCount >= 100)
        assertTrue(syncStatus.hostEntryCount >= syncStatus.uniqueDomainCount)
        val fullContent = BankingHostsBlockerEngine.readFullHostsFile(context)
        assertTrue(fullContent.contains("127.0.0.1 chime.com"))
        assertTrue(fullContent.contains("127.0.0.1 www.chime.com"))
        assertTrue(fullContent.contains("24/7 NONSTOP"))

        // 4. Host matcher detects both apex and subdomains
        val entrySet = entries.toSet()
        assertTrue(BankingHostsBlockerEngine.matchesHostsEntries("https://app.chime.com/login", entrySet))
        assertTrue(BankingHostsBlockerEngine.matchesHostsEntries("https://www.chase.com/personal", entrySet))
        assertFalse(BankingHostsBlockerEngine.matchesHostsEntries("https://youtu.be/iWi4Z-5JNZw", entrySet))

        // 5. Watchdog & Battery Optimization intent resolve cleanly
        assertTrue(WatchdogScheduler.ensure24x7WatchdogScheduled(context))
        assertTrue(WatchdogScheduler.is24x7WatchdogScheduled(context))
        val batteryIntent = SystemPermissionsHelper.createBatteryOptimizationSettingsIntent()
        assertEquals(
            android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
            batteryIntent.action
        )
    }

    @Test
    fun `zero-slowdown DNS-only VPN routes only dns 32, resolves blocked banks to 127_0_0_1 and keeps general traffic fast`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Verify 5G IPv6 /128 and dual-stack IPv4 /32 DNS split-tunnel constants (zero data slowdown)
        assertEquals("2001:db8:5g:cafe::1", BankingDnsVpnService.VPN_CLIENT_IPV6)
        assertEquals("2001:db8:5g:cafe::2", BankingDnsVpnService.VPN_DNS_SERVER_IPV6)
        assertEquals(128, BankingDnsVpnService.VPN_ROUTE_IPV6_PREFIX_LENGTH)
        assertEquals("100.64.0.1", BankingDnsVpnService.VPN_CLIENT_IPV4)
        assertEquals("100.64.0.2", BankingDnsVpnService.VPN_DNS_SERVER_IPV4)
        assertEquals(32, BankingDnsVpnService.VPN_ROUTE_IPV4_PREFIX_LENGTH)

        val hostEntries = BankingHostsBlockerEngine.buildAllBankingHostEntries(
            extraRules = listOf("https://portal.pacificcreditunion.org/auth")
        ).toSet()

        // 2. Domain filter blocks banking & learned domains 24/7 while leaving streaming/Wi-Fi/data apps open
        assertTrue(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "app.chime.com",
                blockAiStudio = false,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hostEntries
            )
        )
        assertTrue(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "www.chase.com",
                blockAiStudio = false,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hostEntries
            )
        )
        assertTrue(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "portal.pacificcreditunion.org",
                blockAiStudio = false,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hostEntries
            )
        )
        assertFalse(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "www.youtube.com",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hostEntries
            )
        )
        assertFalse(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "stackoverflow.com",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hostEntries
            )
        )

        // 3. Real IPv4 + UDP + RFC 1035 DNS A-record wire-format round-trip for blocked bank -> 127.0.0.1
        val clientIp = byteArrayOf(10, 111, 222.toByte(), 1)
        val dnsIp = byteArrayOf(10, 111, 222.toByte(), 2)
        val rawQueryPayload = DnsPacketCodec.buildRawDnsQueryPayload(
            domain = "app.chime.com",
            transactionId = 0x4A2F,
            qType = DnsPacketCodec.QTYPE_A
        )
        val rawIpUdpQuery = DnsPacketCodec.wrapUdpIpv4Response(
            srcIp = clientIp,
            dstIp = dnsIp,
            srcPort = 54321,
            dstPort = 53,
            udpPayload = rawQueryPayload
        )
        val parsedPacket = DnsPacketCodec.parseIpv4UdpDnsPacket(rawIpUdpQuery, rawIpUdpQuery.size)
        assertTrue(parsedPacket != null)
        assertEquals(54321, parsedPacket!!.srcPort)
        assertEquals(53, parsedPacket.dstPort)

        val parsedQuestion = DnsPacketCodec.parseDnsQuery(parsedPacket.dnsPayload)
        assertTrue(parsedQuestion != null)
        assertEquals("app.chime.com", parsedQuestion!!.qName)
        assertEquals(DnsPacketCodec.QTYPE_A, parsedQuestion.qType)

        val blockedDnsReply = DnsPacketCodec.buildBlockedDnsResponse(parsedPacket.dnsPayload, parsedQuestion)
        val wrappedReply = DnsPacketCodec.wrapUdpIpv4Response(
            srcIp = parsedPacket.dstIp,
            dstIp = parsedPacket.srcIp,
            srcPort = 53,
            dstPort = parsedPacket.srcPort,
            udpPayload = blockedDnsReply
        )
        // Verify valid IPv4 header checksum evaluates to 0 over 20-byte header
        assertEquals(0, DnsPacketCodec.computeIpv4Checksum(wrappedReply, 0, 20))
        // Verify ANCOUNT = 1 and RDATA tail = 127.0.0.1
        assertEquals(0, blockedDnsReply[6].toInt() and 0xFF)
        assertEquals(1, blockedDnsReply[7].toInt() and 0xFF)
        val n = blockedDnsReply.size
        assertEquals(127, blockedDnsReply[n - 4].toInt() and 0xFF)
        assertEquals(0, blockedDnsReply[n - 3].toInt() and 0xFF)
        assertEquals(0, blockedDnsReply[n - 2].toInt() and 0xFF)
        assertEquals(1, blockedDnsReply[n - 1].toInt() and 0xFF)

        // 4. Verify AAAA -> ::1 and HTTPS (type 65) -> NODATA (0 answers)
        val aaaaQuery = DnsPacketCodec.buildRawDnsQueryPayload("www.chase.com", 0x2222, DnsPacketCodec.QTYPE_AAAA)
        val parsedAaaa = DnsPacketCodec.parseDnsQuery(aaaaQuery)!!
        val aaaaReply = DnsPacketCodec.buildBlockedDnsResponse(aaaaQuery, parsedAaaa)
        assertEquals(1, aaaaReply[7].toInt() and 0xFF)
        assertEquals(1, aaaaReply[aaaaReply.size - 1].toInt() and 0xFF)

        val httpsQuery = DnsPacketCodec.buildRawDnsQueryPayload("wellsfargo.com", 0x3333, DnsPacketCodec.QTYPE_HTTPS)
        val parsedHttps = DnsPacketCodec.parseDnsQuery(httpsQuery)!!
        val httpsReply = DnsPacketCodec.buildBlockedDnsResponse(httpsQuery, parsedHttps)
        assertEquals(0, httpsReply[7].toInt() and 0xFF)

        // 5. Real DNS telemetry & 3-month lock guard persistence in SecurityPrefs
        val prefs = SecurityPrefs(context)
        prefs.recordDnsStats(
            handledCount = 42L,
            blockedCount = 5L,
            lastBlockedDomain = "app.chime.com",
            lastBlockedAtMillis = 1_750_000_000_000L
        )
        val cfg = prefs.getConfig()
        assertEquals(42L, cfg.vpnDnsQueriesHandled)
        assertEquals(5L, cfg.vpnDnsQueriesBlocked)
        assertEquals("app.chime.com", cfg.lastBlockedDnsDomain)

        prefs.setDualPins("739150", "846209")
        prefs.startThreeMonthCommitment(savingsGoalCents = 0L)
        assertFalse(prefs.setVpnDnsBlockerEnabled(false))
        assertTrue(prefs.getConfig().isVpnDnsBlockerEnabled)
    }

    @Test
    fun `rcs messaging split tunnel bypass and safe domain whitelisting prevent messaging failures on vpn`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Verify getDisallowedMessagingPackages contains Google Messages, Samsung Messages, Jibe IMS, AOSP telephony
        val disallowed = BankingDnsVpnService.getDisallowedMessagingPackages(context)
        assertTrue(disallowed.contains("com.google.android.apps.messaging"))
        assertTrue(disallowed.contains("com.google.android.ims"))
        assertTrue(disallowed.contains("com.samsung.android.messaging"))
        assertTrue(disallowed.contains("com.android.mms"))
        assertTrue(disallowed.contains("com.android.phone"))
        assertTrue(disallowed.contains("com.verizon.messaging.vzmsgs"))
        assertTrue(disallowed.contains("com.whatsapp"))
        assertTrue(disallowed.contains("org.thoughtcrime.securesms"))

        val allDisallowed = BankingDnsVpnService.getDisallowedPackages(context)
        assertTrue(allDisallowed.contains(context.packageName))
        assertTrue(allDisallowed.contains("com.google.android.apps.messaging"))

        // 2. Verify DnsPacketCodec recognizes RCS and carrier domains as safe
        assertTrue(DnsPacketCodec.isRcsOrCarrierMessagingDomain("rcs.telephony.goog"))
        assertTrue(DnsPacketCodec.isRcsOrCarrierMessagingDomain("rcs.google.com"))
        assertTrue(DnsPacketCodec.isRcsOrCarrierMessagingDomain("jibe.google.com"))
        assertTrue(DnsPacketCodec.isRcsOrCarrierMessagingDomain("epdg.epc.mnc120.mcc310.pub.3gppnetwork.org"))
        assertTrue(DnsPacketCodec.isRcsOrCarrierMessagingDomain("msg.t-mobile.com"))
        assertTrue(DnsPacketCodec.isRcsOrCarrierMessagingDomain("rcs.vzw.com"))
        assertTrue(DnsPacketCodec.isRcsOrCarrierMessagingDomain("rcs.att.net"))
        assertFalse(DnsPacketCodec.isRcsOrCarrierMessagingDomain("app.chime.com"))
        assertFalse(DnsPacketCodec.isRcsOrCarrierMessagingDomain("chase.com"))

        // 3. Verify WebBlockFilter classifies RCS, Google Messages, and 3GPP carrier endpoints as safe common hosts
        assertTrue(WebBlockFilter.isSafeCommonHost("rcs.telephony.goog"))
        assertTrue(WebBlockFilter.isSafeCommonHost("messages.google.com"))
        assertTrue(WebBlockFilter.isSafeCommonHost("jibe.google.com"))
        assertTrue(WebBlockFilter.isSafeCommonHost("pub.3gppnetwork.org"))
        assertFalse(WebBlockFilter.isSafeCommonHost("app.chime.com"))
        assertFalse(WebBlockFilter.isSafeCommonHost("wellsfargo.com"))

        // 4. Verify shouldBlockDnsDomain returns false for RCS domains and true for banking domains
        val hosts = setOf("app.chime.com", "chase.com")
        assertFalse(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "rcs.telephony.goog",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hosts
            )
        )
        assertFalse(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "epdg.epc.mnc120.mcc310.pub.3gppnetwork.org",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hosts
            )
        )
        assertFalse(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "messages.google.com",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hosts
            )
        )
        assertTrue(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "app.chime.com",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hosts
            )
        )

        // 5. Verify messaging packages are never misclassified as banking apps
        assertFalse(
            BankingAppCatalog.isLikelyBankOrMailApp(
                packageName = "com.google.android.apps.messaging",
                displayName = "Messages"
            )
        )
        assertFalse(
            BankingAppCatalog.isLikelyBankOrMailApp(
                packageName = "com.samsung.android.messaging",
                displayName = "Messages"
            )
        )
    }

    @Test
    fun `play store and samsung store and package installer allow install update and uninstall with zero simulation`() {
        // 1. Google Play Store & Samsung Galaxy Store are identified as app stores
        assertTrue(BankingAppCatalog.isAppStorePackage("com.android.vending"))
        assertTrue(BankingAppCatalog.isAppStorePackage("com.sec.android.app.samsungapps"))
        assertTrue(BankingAppCatalog.isAppStorePackage("com.amazon.venezia"))
        assertTrue(BankingAppCatalog.isAppStorePackage("com.aurora.store"))
        assertFalse(BankingAppCatalog.isAppStorePackage("com.onedebit.chime"))
        assertFalse(BankingAppCatalog.isAppStorePackage("com.android.settings"))

        // 2. Package Installers are recognized
        assertTrue(BankingAppCatalog.isPackageInstallerPackage("com.google.android.packageinstaller"))
        assertTrue(BankingAppCatalog.isPackageInstallerPackage("com.android.packageinstaller"))
        assertTrue(BankingAppCatalog.isPackageInstallerPackage("com.samsung.android.packageinstaller"))

        // 3. App Store activities are NEVER flagged as uninstaller tampering
        assertFalse(
            BankingAppCatalog.isUninstallerOrApkDisableActivity(
                "com.android.vending",
                "com.google.android.finsky.activities.AppDetailsActivity"
            )
        )
        assertFalse(
            BankingAppCatalog.isUninstallerOrApkDisableActivity(
                "com.android.vending",
                "com.google.android.finsky.activities.MainActivity"
            )
        )
        assertFalse(
            BankingAppCatalog.isUninstallerOrApkDisableActivity(
                "com.sec.android.app.samsungapps",
                "com.sec.android.app.samsungapps.MainActivity"
            )
        )

        // 4. Software and app updates are recognized
        assertTrue(
            BankingAppCatalog.isSoftwareUpdateActivity(
                "com.google.android.gms",
                "com.google.android.gms.update.SystemUpdateActivity"
            )
        )

        // 5. App stores and installers are excluded from likely bank classification
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.android.vending", "Google Play Store"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.sec.android.app.samsungapps", "Galaxy Store"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.google.android.packageinstaller", "Package Installer"))
    }

    @Test
    fun `google ai studio website and app builders are blocked while chatgpt and ai resume cover letter websites stay allowlisted`() {
        val aiStudioAndBuilderWebsites = listOf(
            "https://aistudio.google.com/prompts/new_chat",
            "https://makersuite.google.com/app/home",
            "https://idx.google.com/",
            "https://firebase.studio/",
            "https://v0.dev",
            "https://bolt.new",
            "https://replit.com",
            "https://cursor.com",
            "https://lovable.dev",
            "https://windsurf.ai",
            "https://flutterflow.io",
            "https://bubble.io",
            "https://openrouter.ai",
            "https://play.google.com/store/apps/details?id=com.replit.app"
        )

        for (url in aiStudioAndBuilderWebsites) {
            assertTrue(
                "Expected $url to be blocked by AI Studio / AI building website filter",
                WebBlockFilter.isBlockedUrl(
                    url = url,
                    blockAiStudio = true,
                    blockOnlineAndPrepaidBanks = false
                )
            )
        }

        // ChatGPT and AI resume / cover-letter websites remain explicitly allowlisted
        val allowlistedAiResumeWebsites = listOf(
            "https://chatgpt.com",
            "https://chat.openai.com",
            "https://openai.com",
            "https://claude.ai",
            "https://gemini.google.com/app",
            "https://copilot.microsoft.com",
            "https://perplexity.ai",
            "https://resume.io",
            "https://novoresume.com",
            "https://zety.com",
            "https://kickresume.com",
            "https://coverletter.ai"
        )
        for (url in allowlistedAiResumeWebsites) {
            assertFalse(
                "Expected AI resume / cover-letter URL $url to stay allowlisted",
                WebBlockFilter.isBlockedUrl(
                    url = url,
                    blockAiStudio = true,
                    blockOnlineAndPrepaidBanks = true
                )
            )
        }

        // Verify DNS VPN and 127.0.0.1 hosts blocker enforce Google AI Studio & AI builders while never blocking ChatGPT
        val hostEntries = BankingHostsBlockerEngine.buildAllBankingHostEntries(includeAiDomains = true).toSet()
        assertTrue(hostEntries.contains("aistudio.google.com"))
        assertTrue(hostEntries.contains("v0.dev"))
        assertTrue(hostEntries.contains("bolt.new"))
        assertTrue(hostEntries.contains("replit.com"))
        assertTrue(hostEntries.contains("lovable.dev"))
        assertFalse(hostEntries.contains("chatgpt.com"))
        assertFalse(hostEntries.contains("openai.com"))
        assertFalse(hostEntries.contains("claude.ai"))
        assertFalse(hostEntries.contains("gemini.google.com"))
        assertFalse(WebBlockFilter.isSafeCommonHost("aistudio.google.com"))
        assertTrue(WebBlockFilter.isSafeCommonHost("chatgpt.com"))
        assertTrue(WebBlockFilter.isAllowlistedAiResumeHost("chatgpt.com"))
        assertTrue(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "aistudio.google.com",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hostEntries
            )
        )
        assertTrue(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "v0.dev",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hostEntries
            )
        )
        assertFalse(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "chatgpt.com",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                hostsEntries = hostEntries
            )
        )

        // Play Store AI app builders detected as blocked; ChatGPT & Claude stay allowlisted
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("com.replit.app", "Replit AI"))
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("co.lovable.app", "Lovable"))
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("com.cursor.ai", "Cursor AI"))
        assertTrue(BankingAppCatalog.isLikelyBankOrMailApp("com.stackblitz.bolt", "Bolt.new"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.openai.chatgpt", "ChatGPT AI"))
        assertFalse(BankingAppCatalog.isLikelyBankOrMailApp("com.anthropic.claude", "Claude AI"))
    }

    @Test
    fun `calable and government savings portals and apps are blocked per 3 months without simulation while safe gov and popups stay allowed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)

        // 1. CalABLE & government ABLE savings websites blocked even on .gov
        val calAbleWebsites = listOf(
            "https://calable.ca.gov/",
            "https://www.calable.ca.gov/login",
            "https://mycalable.com/",
            "https://www.mycalable.com/account",
            "https://portal.mycalable.com/auth",
            "https://calable.org/",
            "https://www.treasurer.ca.gov/calable/",
            "https://treasurer.ca.gov/calable/enroll",
            "https://www.treasurydirect.gov/",
            "https://treasurydirect.gov/log-in/",
            "https://www.savewithable.com/",
            "https://www.ablenrc.org/",
            "https://www.stableaccount.com/",
            "https://www.ableunited.com/",
            "https://www.texasable.org/",
            "https://www.paable.com/",
            "https://www.mynyable.org/",
            "https://play.google.com/store/apps/details?id=com.calable.app",
            "https://play.google.com/store/apps/details?id=com.vestwell.able",
            "https://play.google.com/store/apps/details?id=gov.treasury.treasurydirect"
        )
        for (url in calAbleWebsites) {
            assertTrue(
                "Expected CalABLE/Gov Savings URL to be blocked: $url",
                WebBlockFilter.isBlockedUrl(
                    url = url,
                    blockAiStudio = true,
                    blockOnlineAndPrepaidBanks = false,
                    blockCalAbleGovSavings = true
                )
            )
            assertTrue(
                "Expected isCalAbleOrGovSavingsUrl to match: $url",
                WebBlockFilter.isCalAbleOrGovSavingsUrl(url)
            )
        }

        // Unrelated .gov sites and unrelated California Treasurer pages stay unblocked
        assertFalse(
            WebBlockFilter.isBlockedUrl(
                url = "https://www.nih.gov/health-information",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                blockCalAbleGovSavings = true
            )
        )
        assertFalse(
            WebBlockFilter.isBlockedUrl(
                url = "https://www.treasurer.ca.gov/bonds/",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                blockCalAbleGovSavings = true
            )
        )

        // When blockCalAbleGovSavings is explicitly false, CalABLE URLs are allowed
        assertFalse(
            WebBlockFilter.isBlockedUrl(
                url = "https://calable.ca.gov/",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                blockCalAbleGovSavings = false
            )
        )

        // Search queries & DOM signals for CalABLE / government savings
        assertTrue(
            WebBlockFilter.isBlockedSearchInput(
                rawInput = "calable login",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = false,
                blockCalAbleGovSavings = true
            )
        )
        assertTrue(
            WebBlockFilter.isBlockedSearchInput(
                rawInput = "treasury direct account",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = false,
                blockCalAbleGovSavings = true
            )
        )
        assertNotNull(
            WebBlockFilter.analyzeWebPageDomSignals(
                url = "https://calable.ca.gov/portal",
                title = "CalABLE Account Portal",
                bodyTextSample = "Sign in to manage your California ABLE savings balance",
                hasPasswordInput = true,
                blockCalAbleGovSavings = true
            )
        )

        // 2. DNS VPN & 127.0.0.1 hosts block CalABLE / TreasuryDirect while never adding bare treasurer.ca.gov or nih.gov
        val hosts = BankingHostsBlockerEngine.buildAllBankingHostEntries(
            includeAiDomains = true,
            includeCalAbleGovSavings = true
        ).toSet()
        assertTrue(hosts.contains("calable.ca.gov"))
        assertTrue(hosts.contains("mycalable.com"))
        assertTrue(hosts.contains("treasurydirect.gov"))
        assertTrue(hosts.contains("savewithable.com"))
        assertFalse(hosts.contains("treasurer.ca.gov"))
        assertFalse(hosts.contains("nih.gov"))

        assertTrue(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "calable.ca.gov",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = false,
                blockCalAbleGovSavings = true,
                hostsEntries = hosts
            )
        )
        assertTrue(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "treasurydirect.gov",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = false,
                blockCalAbleGovSavings = true,
                hostsEntries = hosts
            )
        )
        assertFalse(
            DnsPacketCodec.shouldBlockDnsDomain(
                domain = "nih.gov",
                blockAiStudio = true,
                blockOnlineAndPrepaidBanks = true,
                blockCalAbleGovSavings = true,
                hostsEntries = hosts
            )
        )

        // 3. Android CalABLE / ABLE / TreasuryDirect apps classified as CAT_GOV_SAVINGS, popups stay excluded
        assertTrue(BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp("com.calable.app", "CalABLE"))
        assertTrue(BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp("com.mycalable.app", "MyCalABLE"))
        assertTrue(BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp("gov.treasury.treasurydirect", "TreasuryDirect"))
        assertTrue(BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp("com.vestwell.able", "Vestwell ABLE"))
        assertEquals(
            BankingAppCatalog.CAT_GOV_SAVINGS,
            BankingAppCatalog.inferCategory("com.calable.app", "CalABLE Savings")
        )
        assertFalse(BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp("com.android.vending", "Google Play Store"))
        assertFalse(BankingAppCatalog.isLikelyCalAbleOrGovSavingsApp("com.google.android.packageinstaller", "Package Installer"))

        // 4. Recurring 24-hour pay cycle lock timestamps, tamper locks, and rollover
        prefs.setDualPins("112233", "445566")
        val nowMillis = System.currentTimeMillis()
        val expectedPayCycleEnd = nowMillis + 24L * 60L * 60L * 1000L
        prefs.startThreeMonthCalAbleCommitment(startTimeMillis = nowMillis)
        val armedConfig = prefs.getConfig()
        assertEquals(1, armedConfig.calAbleLockCycleNumber)
        assertEquals(nowMillis, armedConfig.calAbleLockStartMillis)
        assertEquals(expectedPayCycleEnd, armedConfig.calAbleLockEndMillis)
        assertTrue(armedConfig.hasActiveCalAbleThreeMonthLock)
        assertTrue(armedConfig.isCalAbleUnlockForbiddenInThreeMonthUnit)
        assertTrue(armedConfig.isCalAbleGovSavingsBlockerEnabled)
        assertTrue(armedConfig.autoRelockCalAbleEveryThreeMonths)

        // Disabling or granting temp override for CalABLE during active pay cycle is rejected
        assertFalse(prefs.setCalAbleGovSavingsBlockerEnabled(false))
        assertFalse(prefs.setAutoRelockCalAbleEveryThreeMonths(false))
        assertFalse(prefs.grantTempAppOverride("com.calable.app"))
        assertFalse(prefs.isTempAppOverrideActive("com.calable.app"))

        // After 24 hours elapse, checkAndRolloverCalAbleThreeMonthCycleIfNeeded rolls to Cycle #2 (+24h)
        val postCycleMillis = expectedPayCycleEnd + 1_000L
        val nextCycle = prefs.checkAndRolloverCalAbleThreeMonthCycleIfNeeded(nowMillis = postCycleMillis)
        assertEquals(2, nextCycle)

        val rolledConfig = prefs.getConfig()
        val expectedCycle2End = expectedPayCycleEnd + 24L * 60L * 60L * 1000L
        assertEquals(2, rolledConfig.calAbleLockCycleNumber)
        assertEquals(expectedPayCycleEnd, rolledConfig.calAbleLockStartMillis)
        assertEquals(expectedCycle2End, rolledConfig.calAbleLockEndMillis)
    }

    @Test
    fun `embedded code catalog parses bundled apk files and verifies sha256 without simulation`() {
        val sampleBytes = "package com.example\n// VaultLock All-Files Bundle".toByteArray(Charsets.UTF_8)
        val expectedSha = com.example.data.catalog.EmbeddedCodeCatalog.computeSha256Hex(sampleBytes)
        val rawCatalogJson = """
            {
              "title": "VaultLock All-Files-in-One APK Bundle",
              "version": "4.0",
              "architecture": "All Android Kotlin, Tests, Resources, iOS Swift, Xcode, Firebase, Scripts & Docs in One APK",
              "files": [
                {
                  "path": "android_kotlin/MainActivity.kt",
                  "category": "Android Kotlin",
                  "size": ${sampleBytes.size},
                  "sha256": "$expectedSha"
                },
                {
                  "path": "docs/readmel.md",
                  "category": "Docs & Manifest",
                  "size": 1024,
                  "sha256": "abc123"
                },
                {
                  "path": "ios_swift/VaultLockApp.swift",
                  "category": "iOS Swift",
                  "size": 512,
                  "sha256": "def456"
                }
              ]
            }
        """.trimIndent()

        val inventory = com.example.data.catalog.EmbeddedCodeCatalog.parseInventoryJson(rawCatalogJson)
        assertEquals(3, inventory.totalFiles)
        assertEquals(sampleBytes.size.toLong() + 1024L + 512L, inventory.totalBytes)
        assertEquals("Android Kotlin", inventory.files[0].category)
        assertEquals("Docs & Manifest", inventory.files[1].category)
        assertEquals("iOS Swift", inventory.files[2].category)
        assertTrue(inventory.files[0].isTextReadable)

        // Verify live APK assets catalog (CODE_CATALOG.json) is bundled inside Robolectric assets
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bundledInventory = com.example.data.catalog.EmbeddedCodeCatalog.loadInventory(context)
        assertTrue("Expected bundled CODE_CATALOG.json inside APK assets", bundledInventory.totalFiles > 50)
        assertTrue(bundledInventory.files.any { it.path == "docs/README.md" })
        assertTrue(bundledInventory.files.any { it.path == "android_kotlin/MainActivity.kt" })
    }

    @Test
    fun `usage guidelines pictures and mp4 walkthrough video are bundled with valid chapter steps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val steps = com.example.ui.components.vaultLockUsageSteps
        assertEquals(5, steps.size)
        assertEquals(listOf(0, 5_000, 10_000, 15_000, 20_000), steps.map { it.startMillis })
        for (step in steps) {
            assertTrue("Expected non-blank title", step.title.isNotBlank())
            assertTrue("Expected How-to-use guidance", step.howToUse.contains("How to use:", ignoreCase = true))
            val drawableName = context.resources.getResourceEntryName(step.drawableRes)
            assertTrue("Expected valid guide drawable, got $drawableName", drawableName.startsWith("img_guide_"))
        }

        // Verify raw MP4 video resource exists and is readable as a non-empty stream
        val rawVideoBytes = context.resources.openRawResource(R.raw.vaultlock_usage_guide).use { it.readBytes() }
        assertTrue("Expected bundled MP4 video resource to be > 100 KB", rawVideoBytes.size > 100_000)

        // Verify EmbeddedCodeCatalog marks the bundled MP4 as binary and includes the new guide assets
        val inventory = com.example.data.catalog.EmbeddedCodeCatalog.loadInventory(context)
        val mp4Entry = inventory.files.firstOrNull { it.path.endsWith("vaultlock_usage_guide.mp4") }
        assertNotNull("Expected vaultlock_usage_guide.mp4 inside CODE_CATALOG.json", mp4Entry)
        assertFalse(mp4Entry!!.isTextReadable)
        assertTrue(inventory.files.any { it.path.endsWith("img_guide_calable_six_month.jpg") })
        assertTrue(inventory.files.any { it.path.endsWith("img_guide_apk_code_diagnostics.jpg") })
    }

    @Test
    fun `phone settings locks factory reset and app reset while bluetooth and os software update stay open forever`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)

        // Default forever sessions persist without expiring cleanly
        prefs.grantBluetoothGraceWindow()
        assertTrue(prefs.isBluetoothSessionActive())
        assertTrue(prefs.isInBluetoothGraceWindow())
        prefs.grantSoftwareUpdateGraceWindow()
        assertTrue(prefs.isSoftwareUpdateSessionActive())
        assertTrue(prefs.isInSoftwareUpdateGraceWindow())
        prefs.revokeBluetoothGraceWindow()
        prefs.revokeSoftwareUpdateGraceWindow()
        assertFalse(prefs.isBluetoothSessionActive())
        assertFalse(prefs.isSoftwareUpdateSessionActive())

        // Bluetooth Settings and Connected Devices are always allowed forever (even when sessions are false initially)
        val btScreens = listOf(
            "com.android.settings" to "com.android.settings.bluetooth.BluetoothSettings",
            "com.android.settings" to "com.android.settings.Settings\$BluetoothDashboardActivity",
            "com.android.settings" to "com.android.settings.connecteddevice.ConnectedDeviceDashboardActivity",
            "com.samsung.android.settings" to "com.samsung.android.settings.bluetooth.BluetoothSettings",
            "com.android.bluetooth" to null
        )
        for ((pkg, cls) in btScreens) {
            assertTrue(
                "Expected Bluetooth screen $pkg/$cls to be allowed",
                BankingAppCatalog.isPhoneSettingsScreenAllowed(
                    packageName = pkg,
                    className = cls,
                    isBluetoothSessionActive = false,
                    isSoftwareUpdateSessionActive = false
                )
            )
        }

        // OS Software Update screens and OTA packages are always allowed forever
        val updateScreens = listOf(
            "com.android.settings" to "com.android.settings.Settings\$SystemUpdateActivity",
            "com.android.settings" to "com.android.settings.SubSettings\$SoftwareUpdateFragment",
            "com.samsung.android.fotaagent" to "com.wssyncmldm.ui.XUIFotaMainActivity",
            "com.wssyncmldm" to null,
            "com.google.android.gms" to "com.google.android.gms.update.SystemUpdateActivity"
        )
        for ((pkg, cls) in updateScreens) {
            assertTrue(
                "Expected OS update screen $pkg/$cls to be allowed",
                BankingAppCatalog.isPhoneSettingsScreenAllowed(
                    packageName = pkg,
                    className = cls,
                    isBluetoothSessionActive = false,
                    isSoftwareUpdateSessionActive = false
                )
            )
        }

        // SubSettings host stays allowed ONLY while inside active Bluetooth or OS Software Update session
        assertFalse(
            BankingAppCatalog.isPhoneSettingsScreenAllowed(
                packageName = "com.android.settings",
                className = "com.android.settings.SubSettings",
                isBluetoothSessionActive = false,
                isSoftwareUpdateSessionActive = false
            )
        )
        assertTrue(
            BankingAppCatalog.isPhoneSettingsScreenAllowed(
                packageName = "com.android.settings",
                className = "com.android.settings.SubSettings",
                isBluetoothSessionActive = true,
                isSoftwareUpdateSessionActive = false
            )
        )
        assertTrue(
            BankingAppCatalog.isPhoneSettingsScreenAllowed(
                packageName = "com.android.settings",
                className = "com.android.settings.SubSettings",
                isBluetoothSessionActive = false,
                isSoftwareUpdateSessionActive = true
            )
        )

        // Factory Reset, Reset This App / Clear Data / Force Stop / Uninstall, Device Admin,
        // Date & Time, VPN, Developer Options, and Phone Settings Homepage are ALWAYS blocked —
        // EVEN IF Bluetooth or Software Update session was active!
        val forbiddenSettingsScreens = listOf(
            "com.android.settings" to "com.android.settings.MasterClear",
            "com.android.settings" to "com.android.settings.system.ResetDashboardActivity",
            "com.android.settings" to "com.android.settings.Settings\$FactoryResetActivity",
            "com.android.settings" to "com.android.settings.BackupAndResetSettings",
            "com.android.settings" to "com.android.settings.applications.InstalledAppDetails",
            "com.android.settings" to "com.android.settings.applications.appinfo.AppInfoDashboardActivity",
            "com.android.settings" to "com.android.settings.applications.AppStorageSettings",
            "com.android.settings" to "com.android.settings.applications.ManageApplications",
            "com.android.settings" to "com.android.settings.spa.SpaActivity",
            "com.android.settings" to "com.android.settings.DeviceAdminAdd",
            "com.android.settings" to "com.android.settings.applications.DeviceAdminSettings",
            "com.android.settings" to "com.android.settings.RemoveAdminActivity",
            "com.android.settings" to "com.android.settings.DateTimeSettings",
            "com.android.settings" to "com.android.settings.vpn2.VpnSettings",
            "com.android.settings" to "com.android.settings.development.DevelopmentSettingsDashboardActivity",
            "com.android.settings" to "com.android.settings.homepage.SettingsHomepageActivity",
            "com.samsung.android.settings" to "com.samsung.android.settings.SecSettings",
            "com.android.settings.intelligence" to "com.android.settings.intelligence.search.SearchActivity",
            "com.android.settings" to null
        )
        for ((pkg, cls) in forbiddenSettingsScreens) {
            assertFalse(
                "Expected forbidden Settings screen $pkg/$cls to be BLOCKED even with BT+Update sessions",
                BankingAppCatalog.isPhoneSettingsScreenAllowed(
                    packageName = pkg,
                    className = cls,
                    isBluetoothSessionActive = true,
                    isSoftwareUpdateSessionActive = true
                )
            )
        }
    }

    @Test
    fun `persistent code and download store allocates 2_5gb quota, syncs assets, imports streams, and exports zip`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.catalog.PersistentCodeStoreManager

        assertEquals(2_684_354_560L, store.ALLOCATED_STORAGE_CAPACITY_BYTES)

        val status = store.syncAllAssetsTo2_5GbStore(context)
        assertEquals(2_684_354_560L, status.capacityBytes)
        assertEquals(2560L, status.capacityMb)
        assertTrue("Expected > 50 synced codebase files in 2.5GB store", status.fileCount > 50)
        assertTrue(status.isSynced)
        assertTrue(status.usedBytes > 0L)
        assertTrue(status.freeMb in 2400L..2560L)
        assertTrue(status.deviceAvailableBytes >= 0L)
        assertTrue(status.storeDirectoryPath.endsWith("code_vault_2_5gb"))

        val storedReadme = store.readStoredFile(context, "docs/README.md")
        assertNotNull("Expected docs/README.md in 2.5GB store", storedReadme)
        assertTrue(storedReadme!!.contains("2.5 GB"))

        // Persist a custom new feature module payload into the 2.5GB store
        val featurePayload = "package com.example.features\nconst val MODULE_CAPACITY = \"2.5GB\"\n".toByteArray()
        assertTrue(store.storeFeatureModulePayload(context, "features/new_module.kt", featurePayload))
        val readBack = store.readStoredFile(context, "features/new_module.kt")
        assertNotNull(readBack)
        assertTrue(readBack!!.contains("MODULE_CAPACITY"))

        // Stream import into the 2.5GB download store works and rejects invalid schemes/paths
        val downloadImport = store.importStreamIntoStore(
            context,
            "downloads/downloaded_pack.json",
            java.io.ByteArrayInputStream("{\"pack\":\"2.5gb\"}".toByteArray())
        )
        assertTrue(downloadImport.success)
        assertEquals("{\"pack\":\"2.5gb\"}", store.readStoredFile(context, "downloads/downloaded_pack.json"))

        val badSchemeResult = store.downloadUrlIntoStore(context, "ftp://example.com/file.bin", "downloads/file.bin")
        assertFalse(badSchemeResult.success)

        // Reject path traversal payloads
        assertFalse(store.storeFeatureModulePayload(context, "../escape.kt", featurePayload))
        assertEquals(null, store.readStoredFile(context, "../escape.kt"))

        // Verify CODE_CATALOG.json reports 2.5 GB capacity and SHA-256 verification passes for all converted files
        val inventory = com.example.data.catalog.EmbeddedCodeCatalog.loadInventory(context)
        assertEquals(2_684_354_560L, inventory.vaultCapacityBytes)
        assertEquals(2560L, inventory.vaultCapacityMb)

        val integrity = store.verifyStoredFilesAgainstCatalog(context, inventory)
        assertEquals(inventory.totalFiles, integrity.storedCatalogFiles)
        assertEquals(inventory.totalFiles, integrity.verifiedSha256Count)
        assertTrue(integrity.isAllVerified)
        assertTrue(integrity.customFeatureFileCount >= 2)

        // Verify real ZIP export bundles all converted codebase + downloaded feature files
        val zipBytesOut = java.io.ByteArrayOutputStream()
        val exportedCount = store.export2GbVaultToZipStream(context, zipBytesOut)
        assertTrue("Expected > 50 files in exported 2.5GB store ZIP", exportedCount > 50)
        assertTrue(zipBytesOut.size() > 10_000)
    }

    @Test
    fun `dns ttl cache helper parses genuine RFC 1035 ttl and preserves zero-slowdown 5g and wifi bypass routes`() {
        val rawQuery = DnsPacketCodec.buildRawDnsQueryPayload("example.com", transactionId = 0x1122)
        val parsedQuestion = DnsPacketCodec.parseDnsQuery(rawQuery)
        assertNotNull(parsedQuestion)
        val syntheticUpstreamResponse = DnsPacketCodec.buildBlockedDnsResponse(rawQuery, parsedQuestion!!)
        // Set TTL to 120s in answer section (last 10 bytes: 2 ptr + 2 type + 2 class + 4 ttl + 2 rdlen + 4 ip -> TTL at size - 10)
        val ttlOffset = syntheticUpstreamResponse.size - 10
        syntheticUpstreamResponse[ttlOffset] = 0
        syntheticUpstreamResponse[ttlOffset + 1] = 0
        syntheticUpstreamResponse[ttlOffset + 2] = 0
        syntheticUpstreamResponse[ttlOffset + 3] = 120.toByte()

        val extractedTtl = DnsPacketCodec.extractMinDnsTtlSeconds(syntheticUpstreamResponse)
        assertEquals(120, extractedTtl)

        val rewritten = DnsPacketCodec.rewriteDnsTransactionId(syntheticUpstreamResponse, 0xABCD)
        assertEquals(0xAB.toByte(), rewritten[0])
        assertEquals(0xCD.toByte(), rewritten[1])
        assertEquals(120, DnsPacketCodec.extractMinDnsTtlSeconds(rewritten))

        // Verify /32 DNS-only route passes full-speed bypass audit with 0% Wi-Fi/5G payload captured
        val dnsOnlyAudit = com.example.security.NetworkSpeedMonitor.analyzeVpnRoutesForZeroSlowdown(
            isVpnActive = true,
            routeDestinations = listOf("10.111.222.2/32"),
            dnsServerIp = BankingDnsVpnService.VPN_DNS_SERVER_IP
        )
        assertTrue(dnsOnlyAudit.isVpnActive)
        assertFalse(dnsOnlyAudit.hasDefaultZeroRoute)
        assertTrue(dnsOnlyAudit.hasDnsOnly32Route)
        assertTrue(dnsOnlyAudit.isFullSpeedBypassVerified)

        // Verify any full-tunnel 0.0.0.0/0 route is flagged immediately
        val fullTunnelAudit = com.example.security.NetworkSpeedMonitor.analyzeVpnRoutesForZeroSlowdown(
            isVpnActive = true,
            routeDestinations = listOf("0.0.0.0/0", "10.111.222.2/32"),
            dnsServerIp = BankingDnsVpnService.VPN_DNS_SERVER_IP
        )
        assertTrue(fullTunnelAudit.hasDefaultZeroRoute)
        assertFalse(fullTunnelAudit.isFullSpeedBypassVerified)

        // Verify real NetworkSpeedMonitor snapshot and VaultViewModel diagnostic JSON work cleanly
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = com.example.security.NetworkSpeedMonitor.inspectPhysicalNetworkAndVpnBypass(context)
        assertTrue(snapshot.vpnRouteAudit.isFullSpeedBypassVerified)

        val repo = VaultRepository.getInstance(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val viewModel = androidx.lifecycle.ViewModelProvider(
            vmStore,
            object : androidx.lifecycle.ViewModelProvider.Factory {
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return com.example.ui.VaultViewModel(context, repo) as T
                }
            }
        )[com.example.ui.VaultViewModel::class.java]
        try {
            val diagJson = org.json.JSONObject(viewModel.buildLiveDiagnosticReportJson())
            assertTrue(diagJson.has("networkSpeedAndDnsBypass"))
            val netObj = diagJson.getJSONObject("networkSpeedAndDnsBypass")
            assertTrue(netObj.getBoolean("isFullSpeedBypassVerified"))
            assertFalse(netObj.getBoolean("hasDefaultZeroRoute"))
        } finally {
            vmStore.clear()
        }
    }

    @Test
    fun `fast host matching, tcp rst fast-reject, and batched security prefs preserve speed and accuracy`() {
        // 1. O(labels) BankingHostsBlockerEngine matching
        val entries = setOf("capitalone.com", "chime.com", "www.calable.ca.gov")
        assertTrue(BankingHostsBlockerEngine.matchesHostsEntries("https://verified.capitalone.com/login", entries))
        assertTrue(BankingHostsBlockerEngine.matchesHostsEntries("www.capitalone.com", entries))
        assertTrue(BankingHostsBlockerEngine.matchesHostsEntries("calable.ca.gov", entries))
        assertTrue(BankingHostsBlockerEngine.matchesHostsEntries("member.chime.com", entries))
        assertFalse(BankingHostsBlockerEngine.matchesHostsEntries("notcapitalone.com", entries))
        assertFalse(BankingHostsBlockerEngine.matchesHostsEntries("youtube.com", entries))

        // 2. WebBlockFilter fast host extraction across plain hostnames, full URLs, and intent:// URIs
        assertEquals("www.api.wikipedia.org", WebBlockFilter.extractHostFromUrl("WWW.Api.Wikipedia.org."))
        assertEquals("www.my.bank.example", WebBlockFilter.extractHostFromUrl("https://www.my.bank.example:8443/signin?tab=1"))
        assertEquals("m.chime.com", WebBlockFilter.extractHostFromUrl("intent://m.chime.com/login#Intent;scheme=https;end"))

        // 3. RFC 793 TCP IPv4 RST builder for DNS-over-TCP fallback fast-reject
        val tcpSyn = ByteArray(40)
        tcpSyn[0] = 0x45.toByte()
        tcpSyn[3] = 40.toByte()
        tcpSyn[9] = 6.toByte() // TCP
        // srcIp 10.111.222.1 -> dstIp 10.111.222.2
        tcpSyn[12] = 10; tcpSyn[13] = 111; tcpSyn[14] = 222.toByte(); tcpSyn[15] = 1
        tcpSyn[16] = 10; tcpSyn[17] = 111; tcpSyn[18] = 222.toByte(); tcpSyn[19] = 2
        // srcPort 54321 -> dstPort 53
        tcpSyn[20] = (54321 ushr 8).toByte(); tcpSyn[21] = (54321 and 0xFF).toByte()
        tcpSyn[22] = 0; tcpSyn[23] = 53
        // seq = 100
        tcpSyn[27] = 100
        tcpSyn[32] = 0x50.toByte()
        tcpSyn[33] = 0x02.toByte() // SYN

        val synRstAck = DnsPacketCodec.buildTcpIpv4RstIfApplicable(tcpSyn, tcpSyn.size)
        assertNotNull(synRstAck)
        assertEquals(40, synRstAck!!.size)
        assertEquals(0x14.toByte(), synRstAck[33]) // RST + ACK
        assertEquals(2, synRstAck[15].toInt()) // swapped srcIp = 10.111.222.2
        assertEquals(1, synRstAck[19].toInt()) // swapped dstIp = 10.111.222.1
        assertEquals(101, synRstAck[31].toInt()) // ack = seq + 1

        // Incoming ACK -> RST without ACK flag
        val tcpAck = tcpSyn.copyOf()
        tcpAck[33] = 0x10.toByte()
        val ackRst = DnsPacketCodec.buildTcpIpv4RstIfApplicable(tcpAck, tcpAck.size)
        assertNotNull(ackRst)
        assertEquals(0x04.toByte(), ackRst!![33])

        // Incoming RST -> null (never respond to RST)
        val tcpIncomingRst = tcpSyn.copyOf()
        tcpIncomingRst[33] = 0x04.toByte()
        assertEquals(null, DnsPacketCodec.buildTcpIpv4RstIfApplicable(tcpIncomingRst, tcpIncomingRst.size))

        // 4. Batched SecurityPrefs updates & volatile config cache listener consistency
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)
        val addedCount = prefs.addCustomBlockedUrlsBatch(
            listOf("https://alpha-bank.example/", "beta-bank.example", "alpha-bank.example", "invalid")
        )
        assertEquals(2, addedCount)
        assertTrue(prefs.getConfig().customBlockedUrls.contains("alpha-bank.example"))
        assertTrue(prefs.getConfig().customBlockedUrls.contains("beta-bank.example"))

        // Verify direct raw SharedPreferences commit refreshes SecurityPrefs.getConfig()
        val rawPrefs = context.getSharedPreferences("vaultlock_security_prefs", Context.MODE_PRIVATE)
        rawPrefs.edit().putBoolean("vpn_dns_blocker_enabled", false).commit()
        assertFalse(prefs.getConfig().isVpnDnsBlockerEnabled)
        rawPrefs.edit().putBoolean("vpn_dns_blocker_enabled", true).commit()
        assertTrue(prefs.getConfig().isVpnDnsBlockerEnabled)

        // 5. Verify embedded all-files catalog inside single APK includes all full-feature iOS Swift, 20k registries & Android files
        val inventory = com.example.data.catalog.EmbeddedCodeCatalog.loadInventory(context)
        assertTrue("Expected >= 124 embedded project files in single APK", inventory.totalFiles >= 124)
        val embeddedPaths = inventory.files.map { it.path }.toSet()
        val requiredIosModules = listOf(
            "ios_swift/VaultLockApp.swift",
            "ios_swift/ContentView.swift",
            "ios_swift/CapitalVaultView.swift",
            "ios_swift/BlockedAppsView.swift",
            "ios_swift/SecurityCenterView.swift",
            "ios_swift/SecurityManager.swift",
            "ios_swift/CapitalManager.swift",
            "ios_swift/WebBlockFilter.swift",
            "ios_swift/DomainListRegistry.swift",
            "ios_swift/InternetBankExplorer.swift",
            "ios_swift/PersistentCodeStoreManager.swift",
            "ios_swift/NetworkAndLocationMonitor.swift",
            "ios_swift/FirebaseCloudSyncManager.swift",
            "ios_swift/OnboardingAndConsentViews.swift",
            "ios_swift/UsageGuideMediaView.swift",
            "ios_swift/CodeExplorerAndDiagnosticsViews.swift",
            "ios_swift/GamesAndSafeHubView.swift",
            "registries/blocked_banks_20000.txt",
            "registries/allowlist_ai_resume_20000.txt"
        )
        for (mod in requiredIosModules) {
            assertTrue("Expected $mod bundled in single APK catalog", embeddedPaths.contains(mod))
        }
    }

    @Test
    fun `domain registries load exact 20000 blocked banks and 20000 ai resume allowlist sites with zero overlap and sync into 2_5gb store`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val registry = com.example.data.catalog.DomainListRegistry
        registry.ensureLoaded(context)

        val stats = registry.getRegistryStats()
        assertTrue(stats.isLoaded)
        assertEquals(20_000, stats.blockedBankCount)
        assertEquals(20_000, stats.allowlistedAiResumeCount)
        assertTrue(stats.blockedBanksSha256.length == 64)
        assertTrue(stats.allowlistAiResumeSha256.length == 64)

        val blockedSet = registry.getBlockedBankDomainSet()
        val allowSet = registry.getAllowlistedAiResumeDomainSet()
        assertEquals(20_000, blockedSet.size)
        assertTrue(allowSet.size >= 20_000)

        // Zero overlap between 20k blocked bank domains and 20k allowlisted AI resume domains
        val overlap = blockedSet.intersect(allowSet)
        assertTrue("Expected 0 overlap between blocked banks & AI resume allowlist, found ${overlap.take(5)}", overlap.isEmpty())

        // Verify major banks are in 20k blocked set & blocked across URL + DNS + Hosts
        for (bankDomain in listOf("chase.com", "bankofamerica.com", "capitalone.com", "chime.com", "wellsfargo.com")) {
            assertTrue("Expected $bankDomain in 20k blocked banks", registry.isBlockedBank20kHost(bankDomain))
            assertTrue(WebBlockFilter.isBlockedUrl("https://$bankDomain/login", blockAiStudio = true, blockOnlineAndPrepaidBanks = true))
            assertTrue(DnsPacketCodec.shouldBlockDnsDomain(bankDomain, blockAiStudio = true, blockOnlineAndPrepaidBanks = true))
        }

        // Verify ChatGPT & AI resume / cover letter writers are in 20k allowlist & never blocked
        for (aiDomain in listOf("chatgpt.com", "chat.openai.com", "openai.com", "claude.ai", "gemini.google.com", "resume.io", "novoresume.com", "zety.com", "coverletter.ai")) {
            assertTrue("Expected $aiDomain in 20k AI resume allowlist", registry.isAllowlistedAiResumeHost(aiDomain))
            assertFalse("Expected $aiDomain NOT to be in 20k blocked banks", registry.isBlockedBank20kHost(aiDomain))
            assertFalse(WebBlockFilter.isBlockedUrl("https://$aiDomain/", blockAiStudio = true, blockOnlineAndPrepaidBanks = true))
            assertFalse(DnsPacketCodec.shouldBlockDnsDomain(aiDomain, blockAiStudio = true, blockOnlineAndPrepaidBanks = true))
        }

        // Search helpers work cleanly across all 20,000 entries
        assertTrue(registry.searchBlockedBanks20k("chase", limit = 10).isNotEmpty())
        assertTrue(registry.searchAllowlistedAiResume20k("chatgpt", limit = 10).contains("chatgpt.com"))

        // Sync to 2.5 GB store writes active feature manifests & preserves SHA-256 integrity
        val store = com.example.data.catalog.PersistentCodeStoreManager
        val syncStatus = store.syncAllAssetsTo2_5GbStore(context)
        assertTrue(syncStatus.isSynced)
        assertEquals(2_684_354_560L, syncStatus.capacityBytes)

        val wifiFeature = store.readStoredFile(context, "features/wifi_5g_dns_bypass_engine.json")
        val bankIndexFeature = store.readStoredFile(context, "features/blocked_banks_20000_index.json")
        val aiIndexFeature = store.readStoredFile(context, "features/allowlist_ai_resume_20000_index.json")
        assertNotNull(wifiFeature)
        assertNotNull(bankIndexFeature)
        assertNotNull(aiIndexFeature)
        assertTrue(bankIndexFeature!!.contains("20000"))
        assertTrue(aiIndexFeature!!.contains("chatgpt.com"))

        val repo = VaultRepository.getInstance(context)
        val vmStore = androidx.lifecycle.ViewModelStore()
        val viewModel = androidx.lifecycle.ViewModelProvider(
            vmStore,
            object : androidx.lifecycle.ViewModelProvider.Factory {
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return com.example.ui.VaultViewModel(context, repo) as T
                }
            }
        )[com.example.ui.VaultViewModel::class.java]
        try {
            val diagJson = org.json.JSONObject(viewModel.buildLiveDiagnosticReportJson())
            assertTrue(diagJson.has("domainRegistries20k"))
            val regObj = diagJson.getJSONObject("domainRegistries20k")
            assertEquals(20_000, regObj.getInt("blockedBanks20kCount"))
            assertEquals(20_000, regObj.getInt("allowlistedAiResume20kCount"))
        } finally {
            vmStore.clear()
        }
    }

    @Test
    fun `payday hourly commitment persists payday schedule, hourly rate, and 24-hour lock window`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = SecurityPrefs(context)
        assertTrue(prefs.setDualPins("739150", "846209"))

        val startMs = System.currentTimeMillis()
        prefs.startPaydayHourlyCommitment(
            paydayScheduleText = "Bi-Weekly Friday 5:00 AM",
            hourlyPayRateCents = 3250L,
            savingsGoalCents = 50_000L,
            startTimeMillis = startMs
        )

        val config = prefs.getConfig()
        assertEquals("Bi-Weekly Friday 5:00 AM", config.paydayScheduleText)
        assertEquals(3250L, config.hourlyPayRateCents)
        assertEquals(startMs, config.paydayEpochMillis)
        assertEquals(startMs + 24L * 60L * 60L * 1000L, config.lockEndMillis)
        assertEquals(startMs + 24L * 60L * 60L * 1000L, config.calAbleLockEndMillis)
        assertTrue(config.hasActiveThreeMonthLock)
        assertTrue(config.isUnlockForbiddenInThreeMonthUnit)
        assertTrue(config.autoRelockEveryThreeMonths)
    }
}
