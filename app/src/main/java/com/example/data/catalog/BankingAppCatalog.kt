package com.example.data.catalog

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.data.db.BlockedAppEntity

data class CatalogBankApp(
    val packageName: String,
    val displayName: String,
    val category: String,
    val defaultBlocked: Boolean = true
)

data class InstalledDeviceApp(
    val packageName: String,
    val displayName: String,
    val isNonBankCategory: Boolean = false
)

data class InstalledBrowserApp(
    val packageName: String,
    val displayName: String,
    val isDefaultHandler: Boolean = false
)

object BankingAppCatalog {
    const val CAT_NEOBANK = "Neobank & Online"
    const val CAT_PREPAID = "Prepaid Banks"
    const val CAT_BANK = "Bank Institutions"
    const val CAT_P2P = "P2P & Wallets"
    const val CAT_MAIL = "Email & Recovery"
    const val CAT_TRADING = "Investing & Crypto"
    const val CAT_GOV_SAVINGS = "CalABLE & Gov Savings"
    const val CAT_AI_BUILDER = "AI Studio & Builders"
    const val CAT_CUSTOM = "Custom App"

    val knownBankingApps: List<CatalogBankApp> = listOf(
        // Online & Neobanks
        CatalogBankApp("com.onedebit.chime", "Chime Finance", CAT_NEOBANK, true),
        CatalogBankApp("com.sofi.mobile", "SoFi Online Banking", CAT_NEOBANK, true),
        CatalogBankApp("com.ally.MobileBanking", "Ally Online Bank", CAT_NEOBANK, true),
        CatalogBankApp("com.varo.bank", "Varo Bank", CAT_NEOBANK, true),
        CatalogBankApp("com.current.app", "Current", CAT_NEOBANK, true),
        CatalogBankApp("com.dave", "Dave Banking", CAT_NEOBANK, true),
        CatalogBankApp("com.moneylion", "MoneyLion", CAT_NEOBANK, true),
        CatalogBankApp("com.hellobrigit.app", "Brigit", CAT_NEOBANK, true),
        CatalogBankApp("com.onefinance.one", "One Finance", CAT_NEOBANK, true),
        CatalogBankApp("com.onepay", "OnePay", CAT_NEOBANK, true),
        CatalogBankApp("com.revolut.revolut", "Revolut", CAT_NEOBANK, true),
        CatalogBankApp("com.transferwise.android", "Wise", CAT_NEOBANK, true),
        CatalogBankApp("com.gs.marcus", "Marcus by Goldman Sachs", CAT_NEOBANK, true),

        // Prepaid Banks & Reloadable Cards
        CatalogBankApp("com.netspend.android", "Netspend Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.greendot.android.mobile", "Green Dot Prepaid Bank", CAT_PREPAID, true),
        CatalogBankApp("com.greendot.go2bank", "GO2bank Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.gobank", "GoBank Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.americanexpress.bluebird", "Bluebird Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.americanexpress.serve", "Amex Serve Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.greendot.walmart", "Walmart MoneyCard", CAT_PREPAID, true),
        CatalogBankApp("com.netspend.brinks", "Brink's Money Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.netspend.aceflare", "ACE Flare Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.payfare.android", "Payfare Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.unirush.rushcard", "RushCard Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.hrblock.spruce", "Spruce Prepaid Bank", CAT_PREPAID, true),
        CatalogBankApp("com.step.app", "Step Prepaid", CAT_PREPAID, true),
        CatalogBankApp("com.payoneer.android", "Payoneer", CAT_PREPAID, true),

        // Major Banking Institutions & Credit Unions
        CatalogBankApp("com.chase.sig.android", "Chase Mobile", CAT_BANK, true),
        CatalogBankApp("com.infonow.bofa", "Bank of America", CAT_BANK, true),
        CatalogBankApp("com.wf.wellsfargomobile", "Wells Fargo", CAT_BANK, true),
        CatalogBankApp("com.konylabs.capitalone", "Capital One", CAT_BANK, true),
        CatalogBankApp("com.citi.citimobile", "Citi Mobile", CAT_BANK, true),
        CatalogBankApp("com.discover.mobile", "Discover Mobile", CAT_BANK, true),
        CatalogBankApp("com.usbank.mobilebanking", "U.S. Bank", CAT_BANK, true),
        CatalogBankApp("com.pnc.ecommerce.mobile", "PNC Mobile", CAT_BANK, true),
        CatalogBankApp("com.tdbank", "TD Bank", CAT_BANK, true),
        CatalogBankApp("com.truist.mobile", "Truist Mobile", CAT_BANK, true),
        CatalogBankApp("com.regions.mobbanking", "Regions Bank", CAT_BANK, true),
        CatalogBankApp("com.fifththird.mobile", "Fifth Third Bank", CAT_BANK, true),
        CatalogBankApp("com.huntington.m", "Huntington Mobile", CAT_BANK, true),
        CatalogBankApp("com.key.android", "KeyBank Mobile", CAT_BANK, true),
        CatalogBankApp("com.mtb.mbanking", "M&T Mobile Banking", CAT_BANK, true),
        CatalogBankApp("com.citizensbank.androidapp", "Citizens Bank", CAT_BANK, true),
        CatalogBankApp("com.bmo.mobile", "BMO Digital Banking", CAT_BANK, true),
        CatalogBankApp("com.usaa.mobile.android.usaa", "USAA", CAT_BANK, true),
        CatalogBankApp("com.navyfederal.android", "Navy Federal Credit Union", CAT_BANK, true),
        CatalogBankApp("com.syf.mysynchrony", "Synchrony Bank", CAT_BANK, true),
        CatalogBankApp("com.barclays.us.mobile", "Barclays US", CAT_BANK, true),
        CatalogBankApp("com.americanexpress.android.acctsvcs.us", "American Express", CAT_BANK, true),

        // Email & Recovery
        CatalogBankApp("com.yahoo.mobile.client.android.mail", "Yahoo Mail", CAT_MAIL, true),
        CatalogBankApp("com.yahoo.mobile.client.android.mail.lite", "Yahoo Mail Lite", CAT_MAIL, true),

        // P2P & Wallets
        CatalogBankApp("com.squareup.cash", "Cash App", CAT_P2P, true),
        CatalogBankApp("com.venmo", "Venmo", CAT_P2P, true),
        CatalogBankApp("com.paypal.android.p2pmobile", "PayPal", CAT_P2P, true),
        CatalogBankApp("com.zellepay.zelle", "Zelle", CAT_P2P, true),

        // Investing & Brokerage Institutions
        CatalogBankApp("com.robinhood.android", "Robinhood", CAT_TRADING, true),
        CatalogBankApp("com.coinbase.android", "Coinbase", CAT_TRADING, true),
        CatalogBankApp("com.schwab.mobile", "Charles Schwab", CAT_TRADING, true),
        CatalogBankApp("com.fidelity.android", "Fidelity", CAT_TRADING, true),

        // CalABLE & Government Savings Account Apps (3-Month Unit Lock)
        CatalogBankApp("com.calable.app", "CalABLE Account", CAT_GOV_SAVINGS, true),
        CatalogBankApp("com.mycalable.app", "MyCalABLE Portal", CAT_GOV_SAVINGS, true),
        CatalogBankApp("com.vestwell.able", "Vestwell ABLE Savings", CAT_GOV_SAVINGS, true),
        CatalogBankApp("com.sumday.able", "Sumday ABLE Savings", CAT_GOV_SAVINGS, true),
        CatalogBankApp("com.ascensus.able", "Ascensus ABLE Savings", CAT_GOV_SAVINGS, true),
        CatalogBankApp("gov.treasury.treasurydirect", "TreasuryDirect", CAT_GOV_SAVINGS, true),

        // Google AI Studio & Play Store AI Building / Coding / Assistant Apps
        CatalogBankApp("com.google.android.apps.bard", "Google Gemini", CAT_AI_BUILDER, true),
        CatalogBankApp("com.openai.chatgpt", "ChatGPT", CAT_AI_BUILDER, true),
        CatalogBankApp("com.anthropic.claude", "Claude by Anthropic", CAT_AI_BUILDER, true),
        CatalogBankApp("ai.perplexity.app.android", "Perplexity AI", CAT_AI_BUILDER, true),
        CatalogBankApp("com.replit.app", "Replit App Builder", CAT_AI_BUILDER, true),
        CatalogBankApp("com.quora.poe", "Poe AI", CAT_AI_BUILDER, true),
        CatalogBankApp("com.microsoft.copilot", "Microsoft Copilot", CAT_AI_BUILDER, true),
        CatalogBankApp("com.deepseek.chat", "DeepSeek AI", CAT_AI_BUILDER, true),
        CatalogBankApp("ai.x.grok", "Grok AI", CAT_AI_BUILDER, true),
        CatalogBankApp("com.huggingface.chat", "HuggingChat", CAT_AI_BUILDER, true),
        CatalogBankApp("co.lovable.app", "Lovable AI Builder", CAT_AI_BUILDER, true),
        CatalogBankApp("com.cursor.ai", "Cursor AI", CAT_AI_BUILDER, true),
        CatalogBankApp("com.stackblitz.bolt", "Bolt.new AI Builder", CAT_AI_BUILDER, true),
        CatalogBankApp("com.character.ai", "Character.AI", CAT_AI_BUILDER, true),
        CatalogBankApp("com.blackbox.ai", "Blackbox AI Code", CAT_AI_BUILDER, true),
        CatalogBankApp("io.elevenlabs.app", "ElevenLabs AI", CAT_AI_BUILDER, true),
        CatalogBankApp("com.midjourney.app", "Midjourney AI", CAT_AI_BUILDER, true),
        CatalogBankApp("com.civitai.app", "Civitai", CAT_AI_BUILDER, true)
    )

    /**
     * System Settings is guarded by Anti-Tamper so VaultLock cannot be bypassed, while
     * Play Store, Galaxy Store, and Package Installers stay open so social, games, and
     * all non-bank apps can be installed freely.
     */
    val protectedSystemPackages: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.wm.shell",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.samsung.android.permissioncontroller",
        "com.lbe.security.miui",
        "com.oplus.securitypermission",
        "com.android.intentresolver",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.app.cocktailbarservice",
        "com.samsung.android.mdx",
        "com.samsung.android.app.sharelive",
        "com.samsung.android.app.smartcapture",
        "com.samsung.android.app.clipboardedge",
        "com.samsung.android.app.taskbar",
        "com.samsung.android.multiwindow",
        "com.sec.android.desktopmode.uiservice",
        "com.samsung.android.honeyboard",
        "com.google.android.inputmethod.latin",
        "com.touchtype.swiftkey",
        "com.swiftkey.swiftkey",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.ext.services",
        "com.google.android.captiveportallogin",
        "com.google.android.googlequicksearchbox",
        "com.android.companiondevicemanager",
        "com.google.android.as"
    )

    fun isSystemOrPopupPackage(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        val lower = packageName.lowercase()
        return protectedSystemPackages.contains(lower) ||
            isAppStorePackage(lower) ||
            isPackageInstallerPackage(lower) ||
            isFileOrDownloadManager(lower) ||
            isSoftwareUpdatePackage(lower) ||
            bluetoothAndMediaSystemPackages.contains(lower) ||
            isLauncherPackage(lower) ||
            lower.contains("permissioncontroller") ||
            lower.contains("intentresolver") ||
            lower.contains("systemui") ||
            lower.startsWith("com.android.providers.") ||
            lower.startsWith("com.google.android.providers.") ||
            lower == "com.android.externalstorage" ||
            lower == "com.android.wallpapercropper"
    }

    val protectedSettingsPackages: Set<String> = setOf(
        "com.android.settings",
        "com.samsung.android.settings",
        "com.miui.securitycenter",
        "com.oplus.safecenter",
        "com.coloros.safecenter",
        "com.huawei.systemmanager",
        "com.iqoo.secure",
        "com.vivo.permissionmanager",
        "com.android.settings.intelligence",
        "com.google.android.settings.intelligence",
        "com.samsung.android.settings.intelligence"
    )

    fun isProtectedSettingsPackage(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        if (protectedSettingsPackages.contains(packageName)) return true
        val lower = packageName.lowercase()
        return lower == "com.android.settings" ||
            lower.startsWith("com.android.settings.") ||
            lower.startsWith("com.samsung.android.settings") ||
            lower.startsWith("com.google.android.settings.")
    }

    val appStorePackages: Set<String> = setOf(
        "com.android.vending",
        "com.sec.android.app.samsungapps",
        "com.amazon.venezia",
        "com.aurora.store",
        "org.fdroid.fdroid",
        "com.xiaomi.market",
        "com.heytap.market",
        "com.oppo.market",
        "com.bbk.appstore",
        "com.huawei.appmarket"
    )

    val packageInstallerPackages: Set<String> = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.oplus.appdetail"
    )

    fun isAppStorePackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return appStorePackages.contains(lower)
    }

    fun isPackageInstallerPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return packageInstallerPackages.contains(lower) || lower.contains("packageinstaller")
    }

    val fileAndDownloadManagerPackages: Set<String> = setOf(
        "com.sec.android.app.myfiles",
        "com.google.android.apps.nbu.files",
        "com.android.documentsui",
        "com.google.android.documentsui",
        "com.android.providers.downloads.ui"
    )

    fun isFileOrDownloadManager(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return fileAndDownloadManagerPackages.contains(lower) ||
            lower.contains("myfiles") ||
            (lower.contains("files") && (lower.contains("google") || lower.contains("sec") || lower.contains("samsung")))
    }

    fun isLauncherPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return lower.contains("launcher") ||
            lower == "com.sec.android.app.launcher" ||
            lower == "com.google.android.apps.nexuslauncher" ||
            lower == "com.android.launcher3"
    }

    val installerAndStorePackages: Set<String> = setOf(
        "com.android.vending",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.sec.android.app.samsungapps",
        "com.amazon.venezia",
        "com.aurora.store",
        "org.fdroid.fdroid",
        "com.xiaomi.market",
        "com.miui.packageinstaller",
        "com.heytap.market",
        "com.oppo.market",
        "com.bbk.appstore",
        "com.huawei.appmarket",
        "com.oplus.appdetail",
        "com.android.documentsui",
        "com.google.android.documentsui"
    )

    val systemUpdatePackages: Set<String> = setOf(
        "com.samsung.android.fotaagent",
        "com.wssyncmldm",
        "com.sec.android.soagent",
        "com.samsung.android.app.updatecenter",
        "com.google.android.gms.updater",
        "com.google.android.factoryota",
        "com.google.android.ota",
        "com.google.android.modulemetadata",
        "com.android.modulemetadata",
        "com.android.dynsystem",
        "com.android.updater",
        "com.sec.android.app.parser",
        "com.google.android.apps.restore",
        "com.motorola.ccc.ota",
        "com.oneplus.opbackup",
        "com.oplus.ota",
        "com.miui.updater",
        "com.huawei.android.hwouc",
        "com.lge.lgfota.permission",
        "com.asus.dm",
        "com.sonyericsson.updatecenter",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller"
    )

    private val softwareUpdateClassKeywords = listOf(
        "systemupdate",
        "softwareupdate",
        "fota",
        "osupdate",
        "securityupdate",
        "mainline",
        "moduleupdate",
        "firmware",
        "dynsystem",
        "patchlevel",
        "updatemanagement",
        "playsystemupdate",
        "ota",
        "update"
    )

    private val tamperSensitiveSettingsKeywords = listOf(
        "deviceadmin",
        "adddeviceadmin",
        "devicepolicymanager",
        "deviceadminsettings",
        "removeadmin",
        "deactivateadmin",
        "masterclear",
        "factoryreset",
        "factorydatareset",
        "resetdashboard",
        "resetoptions",
        "resetnetwork",
        "resetapp",
        "resetpreference",
        "backupandreset",
        "privacyreset",
        "erasealldata",
        "erase",
        "wipe",
        "recovery",
        "installedapp",
        "appdetails",
        "appinfo",
        "appstorage",
        "manageapplications",
        "applicationdetails",
        "applicationssettings",
        "clearcache",
        "cleardata",
        "clearstorage",
        "forcestop",
        "uninstall",
        "disableapp",
        "specialaccess",
        "usageaccess",
        "usagestats",
        "drawoverlay",
        "overlaysettings",
        "manageoverlay",
        "notificationaccess",
        "accessibility",
        "spaactivity",
        "datetime",
        "timezone",
        "vpnsettings",
        "vpndialog",
        "developmentsettings",
        "developer",
        "securitysettings"
    )

    private val settingsRootOrDisallowedKeywords = listOf(
        "settingshomepage",
        "homepage",
        "secsettings",
        "miuisettings",
        "settings\$settingsactivity",
        "settingsintelligence",
        "searchsettings",
        "networkdashboard",
        "wifisettings",
        "systemdashboard",
        "aboutdevice",
        "mydevice",
        "accountsync",
        "manageaccounts",
        "usersettings",
        "multiuser",
        "batterysettings",
        "displaysettings",
        "privacydashboard",
        "locationsettings"
    )

    fun isSoftwareUpdatePackage(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        if (systemUpdatePackages.contains(packageName)) return true
        val lower = packageName.lowercase()
        return lower.contains("updater") ||
            lower.contains("fota") ||
            lower.contains("softwareupdate") ||
            lower.contains("systemupdate") ||
            lower.contains("wssyncmldm") ||
            lower.contains("soagent") ||
            lower.contains("dynsystem") ||
            lower.endsWith(".ota")
    }

    fun isTamperSensitiveSettingsClass(className: String?): Boolean {
        val cls = className?.lowercase().orEmpty()
        if (cls.isBlank()) return false
        return tamperSensitiveSettingsKeywords.any { cls.contains(it) }
    }

    fun isSettingsRootOrDisallowedClass(className: String?): Boolean {
        val cls = className?.lowercase().orEmpty()
        if (cls.isBlank()) return false
        if (cls == "com.android.settings.settings" ||
            cls == "com.samsung.android.settings.secsettings" ||
            cls.endsWith(".settings") ||
            cls.endsWith(".secsettings")
        ) {
            return true
        }
        return settingsRootOrDisallowedKeywords.any { cls.contains(it) }
    }

    fun isGenericSettingsSubHost(className: String?): Boolean {
        val cls = className?.lowercase().orEmpty()
        if (cls.isBlank()) return false
        if (isTamperSensitiveSettingsClass(cls) || isSettingsRootOrDisallowedClass(cls)) return false
        return cls.endsWith(".subsettings") || cls.endsWith("\$subsettings")
    }

    /**
     * Guards VaultLock's Device Admin deactivation, factory reset, app reset / clear data / force stop,
     * and tamper-sensitive Settings screens.
     * Android PackageInstaller, Play Store, and Galaxy Store remain open for installing & uninstalling
     * other apps, while DevicePolicyManager natively blocks uninstalling VaultLock itself.
     */
    fun isUninstallerOrApkDisableActivity(packageName: String, className: String?): Boolean {
        val cls = className?.lowercase().orEmpty()
        if (cls.isBlank()) return false
        if (isAppStorePackage(packageName) || isPackageInstallerPackage(packageName)) return false
        if (isProtectedSettingsPackage(packageName)) {
            return isTamperSensitiveSettingsClass(cls)
        }
        return false
    }

    fun isSoftwareUpdateActivity(packageName: String, className: String?): Boolean {
        if (isSoftwareUpdatePackage(packageName)) return true
        val cls = className?.lowercase().orEmpty()
        if (cls.isBlank()) return false
        if (isTamperSensitiveSettingsClass(cls) || isSettingsRootOrDisallowedClass(cls)) return false
        if (isProtectedSettingsPackage(packageName) ||
            packageName == "com.google.android.gms" ||
            packageName == "com.android.vending" ||
            packageName == "com.sec.android.app.samsungapps"
        ) {
            return softwareUpdateClassKeywords.any { cls.contains(it) }
        }
        return cls.contains("systemupdate") || cls.contains("softwareupdate") || cls.contains("fota")
    }

    private val bluetoothAndMediaSystemPackages: Set<String> = setOf(
        "com.android.bluetooth",
        "com.android.bluetooth.services",
        "com.android.bluetoothmidiservice",
        "com.google.android.bluetooth",
        "com.samsung.android.bluetooth",
        "com.oplus.bluetooth",
        "com.xiaomi.bluetooth",
        "com.miui.bluetooth",
        "com.qualcomm.qti.bluetooth",
        "com.android.mediacenter"
    )

    private val bluetoothSettingsClassKeywords = listOf(
        "bluetooth",
        "connecteddevice",
        "devicepicker",
        "pairing",
        "audiostream",
        "mediaroute",
        "soundsettings",
        "volumesettings",
        "manageexternalsources",
        "savedaccess",
        "leaudio",
        "fastpair",
        "nearbydevice"
    )

    fun isBluetoothOrMediaSettingsActivity(packageName: String, className: String?): Boolean {
        if (bluetoothAndMediaSystemPackages.contains(packageName.lowercase())) return true
        val cls = className?.lowercase().orEmpty()
        if (cls.isBlank()) return false
        if (isTamperSensitiveSettingsClass(cls) || isSettingsRootOrDisallowedClass(cls)) return false
        if (isProtectedSettingsPackage(packageName)) {
            return bluetoothSettingsClassKeywords.any { cls.contains(it) }
        }
        return cls.contains("bluetoothpairing") ||
            cls.contains("bluetoothsettings") ||
            cls.contains("connecteddevice")
    }

    /**
     * Strict Phone Settings policy:
     * - Bluetooth Settings & Connected Devices stay permanently allowed ("forever").
     * - OS / System Software Update Settings stay permanently allowed ("forever").
     * - All other Phone Settings screens (Factory Reset, App Info / Clear Data / Force Stop /
     *   Reset App, Device Admin, Date & Time, VPN, Developer Options, Settings Homepage, etc.)
     *   are blocked unless inside an explicit one-time permission onboarding setup grace.
     */
    fun isPhoneSettingsScreenAllowed(
        packageName: String,
        className: String?,
        isBluetoothSessionActive: Boolean,
        isSoftwareUpdateSessionActive: Boolean
    ): Boolean {
        if (!isProtectedSettingsPackage(packageName)) return true
        if (isTamperSensitiveSettingsClass(className) || isSettingsRootOrDisallowedClass(className)) {
            return false
        }
        if (isBluetoothOrMediaSettingsActivity(packageName, className)) return true
        if (isSoftwareUpdateActivity(packageName, className)) return true
        if (isGenericSettingsSubHost(className) && (isBluetoothSessionActive || isSoftwareUpdateSessionActive)) {
            return true
        }
        return false
    }

    val browserPackages: Set<String> = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "com.sec.android.app.sbrowser",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "org.mozilla.focus",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.opera.gx",
        "com.duckduckgo.mobile.android",
        "com.kiwibrowser.browser",
        "com.vivaldi.browser",
        "com.UCMobile.intl",
        "org.torproject.torbrowser",
        "com.ecosia.android",
        "com.qwant.liberty",
        "com.yandex.browser"
    )

    fun isBrowserApp(
        packageName: String,
        detectedBrowserPackages: Set<String> = emptySet()
    ): Boolean {
        if (packageName.isBlank()) return false
        if (detectedBrowserPackages.contains(packageName)) return true
        if (browserPackages.contains(packageName)) return true
        val lower = packageName.lowercase()
        return lower.contains("browser") ||
            lower.contains("chrome") ||
            lower.contains("firefox") ||
            lower.contains("sbrowser") ||
            lower.contains("duckduckgo") ||
            lower.contains("vivaldi") ||
            lower.contains("opera")
    }

    fun getCatalogMatch(packageName: String): CatalogBankApp? {
        return knownBankingApps.firstOrNull { it.packageName.equals(packageName, ignoreCase = true) }
    }

    fun friendlySystemAppName(packageName: String): String? {
        return when (packageName) {
            "com.android.settings" -> "Android Settings"
            "com.android.vending" -> "Google Play Store"
            "com.samsung.android.fotaagent" -> "Samsung Software Update"
            "com.google.android.gms.updater" -> "Android System Update"
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.samsung.android.packageinstaller" -> "Package Installer"
            "com.sec.android.app.samsungapps" -> "Galaxy Store"
            "com.amazon.venezia" -> "Amazon Appstore"
            "com.aurora.store" -> "Aurora Store"
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.dev",
            "com.chrome.canary" -> "Google Chrome"
            "com.sec.android.app.sbrowser" -> "Samsung Internet"
            "org.mozilla.firefox",
            "org.mozilla.firefox_beta",
            "org.mozilla.fenix",
            "org.mozilla.focus" -> "Mozilla Firefox"
            "com.microsoft.emmx" -> "Microsoft Edge"
            "com.brave.browser" -> "Brave Browser"
            "com.opera.browser",
            "com.opera.mini.native",
            "com.opera.gx" -> "Opera Browser"
            "com.duckduckgo.mobile.android" -> "DuckDuckGo Browser"
            else -> null
        }
    }

    fun toSeedEntities(): List<BlockedAppEntity> {
        return knownBankingApps.map {
            BlockedAppEntity(
                packageName = it.packageName,
                displayName = it.displayName,
                category = it.category,
                isBlocked = it.defaultBlocked,
                isCustom = false
            )
        }
    }

    private val prepaidKeywords = listOf(
        "prepaid", "netspend", "greendot", "green dot", "go2bank", "gobank",
        "bluebird", "moneycard", "brinks", "aceflare", "ace flare", "payfare",
        "rushcard", "spruce", "amex serve", "accountnow", "kaiku", "payactiv",
        "dailypay", "payoneer", "skrill", "neteller", "step.app"
    )

    private val p2pKeywords = listOf(
        "cashapp", "cash app", "venmo", "paypal", "zelle", "momo", "gcash",
        "id.dana", "dana.wallet", "truemoney", "zalopay", "viettelpay"
    )

    private val portalBankApkKeywords = listOf(
        "bank portal", "banking portal", "member portal", "card portal",
        "prepaid portal", "account portal", "credit portal", "pay portal",
        "bankportal", "bankingportal", "memberportal", "cardportal",
        "prepaidportal", "directdeposit", "creditcard", "debitcard",
        "treasury", "wealth", "financial", "fintech"
    )

    private val aiBuilderKeywords = listOf(
        "aistudio", "ai.studio", "ai studio", "makersuite", "firebase.studio", "firebase studio",
        "aibuild", "ai build", "ai builder", "ai app builder", "app builder", "appbuilder",
        "website builder", "websitebuilder", "ai website", "web builder", "webbuilder",
        "aicode", "ai code", "ai code generator", "code generator", "vibecode", "vibe code",
        "vibe coding", "nocode", "no-code", "gptengineer",
        "research.google", "deepmind", "google labs", "vertex ai", "vertexai", "google colab",
        "google.android.apps.bard", "gemini", "openai", "chatgpt", "anthropic", "claude",
        "perplexity", "huggingface", "hugging face", "replit",
        "com.cursor.ai", "cursor.com", "cursor.sh", "cursor ai", "cursor ide",
        "bolt.new", "bolt ai", "stackblitz", "v0.dev", "v0 ai", "lovable", "windsurf",
        "flutterflow", "thunkable", "bubble.io", "devin.ai", "emergent.sh", "emergent ai",
        "deepseek", "openrouter", "mistral", "cohere", "midjourney", "elevenlabs",
        "microsoft.copilot", "copilot ai", "github copilot", "grok",
        "quora.poe", "poe ai", "character.ai", "civitai", "blackbox.ai", "suno ai", "runwayml"
    )

    private val calAbleAndGovSavingsKeywords = listOf(
        "calable", "mycalable", "cal-able", "cal able",
        "ableaccount", "able account", "able savings", "ablesavings",
        "treasurydirect", "treasury direct", "savewithable", "ablenrc",
        "ableforalla", "stableaccount", "stable account",
        "ableunited", "able united", "texasable", "paable", "mynyable",
        "govsavings", "gov savings", "government savings", "federal savings"
    )

    private val unambiguousBankOrMailKeywords = listOf(
        "chime", "onedebit", "yahoo.mobile", "yahoo mail", "yahoomail",
        "bank", "banking", "onlinebank", "ebanking", "netbanking", "mobilebank",
        "creditunion", "credit union", "fintech", "neobank",
        "com.chase.", "chase mobile", "chase bank",
        "wellsfargo", "wells fargo", "bofa", "bankofamerica",
        "capitalone", "capital one", "citibank", "sofi", "ally.mobile", "ally bank",
        "moneylion", "brigit", "usbank", "u.s. bank", "tdbank", "td bank",
        "usaa", "navyfederal", "navy federal", "truist", "regions.mob", "regions bank",
        "fifththird", "fifth third", "huntington", "keybank", "citizensbank",
        "mtb.mbanking", "bmo", "hsbc", "santander", "synchrony", "marcus by goldman",
        "barclays", "americanexpress", "american express",
        "robinhood", "coinbase", "schwab", "fidelity.android", "fidelity investments",
        "vanguard.android", "vanguard group", "etrade",
        "transferwise", "wise money", "revolut", "onepay", "onefinance", "varo", "current.app",
        "com.dave", "klarna", "affirm", "afterpay"
    ) + prepaidKeywords + p2pKeywords + portalBankApkKeywords + calAbleAndGovSavingsKeywords + aiBuilderKeywords

    private val bankWordBoundaryRegex = Regex("""\b(fcu|citi|pnc|bank|checking|savings|brokerage|prepaid)\b""")

    private val excludedNonBankPrefixes = listOf(
        "com.android.",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.ext.",
        "com.google.android.webview",
        "com.google.android.bluetooth",
        "com.google.android.youtube",
        "com.google.android.apps.youtube",
        "com.google.android.apps.nexuslauncher",
        "com.google.android.googlequicksearchbox",
        "com.google.android.dialer",
        "com.google.android.inputmethod",
        "com.google.android.permissioncontroller",
        "com.google.android.packageinstaller",
        "com.google.android.documentsui",
        "com.google.android.as",
        "com.google.android.captiveportallogin",
        "com.google.android.setupwizard",
        "com.google.android.projection.gearhead",
        "com.samsung.android.bluetooth",
        "com.samsung.android.app.",
        "com.samsung.android.honeyboard",
        "com.samsung.android.incallui",
        "com.samsung.android.dialer",
        "com.samsung.android.multiwindow",
        "com.samsung.android.permissioncontroller",
        "com.samsung.android.lool",
        "com.samsung.android.app.watchmanager",
        "com.samsung.accessory.",
        "com.sec.android.",
        "com.miui.home",
        "com.lbe.security.",
        "com.oplus.packageinstaller",
        "com.coloros.packageinstaller",
        "com.sec.android.app.music",
        "com.apple.android.music",
        "com.amazon.mp3",
        "com.pandora.",
        "com.soundcloud.",
        "com.deezer.",
        "com.aspiro.tidal",
        "com.shazam.",
        "com.audiomack.",
        "com.bandcamp.",
        "com.maxmpz.audioplayer",
        "org.videolan.vlc",
        "com.bose.",
        "com.jbl.",
        "com.sony.songpal",
        "com.anker.soundcore",
        "com.sonos.",
        "com.beats.",
        "com.skullcandy.",
        "com.garmin.",
        "com.fitbit.",
        "com.instagram.",
        "com.facebook.",
        "com.whatsapp",
        "org.thoughtcrime.securesms",
        "org.telegram.",
        "com.google.android.apps.messaging",
        "com.google.android.ims",
        "com.samsung.android.messaging",
        "com.verizon.messaging.",
        "com.snapchat.",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.twitter.",
        "com.reddit.",
        "com.discord",
        "com.spotify.",
        "com.netflix.",
        "tv.twitch.",
        "com.roblox.",
        "com.mojang.",
        "com.supercell.",
        "com.king.",
        "com.ea.",
        "com.activision.",
        "com.epicgames."
    )

    private val bluetoothOrMusicKeywords = listOf(
        "bluetooth",
        "earbuds",
        "headphone",
        "soundcore",
        "spotify",
        "musicplayer",
        "music player",
        "mp3player",
        "mp3 player",
        "audioplayer",
        "audio player",
        "equalizer",
        "soundbar"
    )

    fun isBluetoothOrMusicApp(packageName: String, displayName: String): Boolean {
        if (bluetoothAndMediaSystemPackages.contains(packageName)) return true
        val combined = "${packageName.lowercase()} ${displayName.lowercase()}"
        return bluetoothOrMusicKeywords.any { combined.contains(it) }
    }

    fun isLikelyAiBuilderApp(
        packageName: String,
        displayName: String,
        activeClassName: String? = null,
        detectedBrowserPackages: Set<String> = emptySet()
    ): Boolean {
        if (packageName.isBlank()) return false
        getCatalogMatch(packageName)?.let { return it.category == CAT_AI_BUILDER }
        if (isBrowserApp(packageName, detectedBrowserPackages) ||
            isBluetoothOrMusicApp(packageName, displayName) ||
            protectedSystemPackages.contains(packageName) ||
            installerAndStorePackages.contains(packageName) ||
            systemUpdatePackages.contains(packageName) ||
            excludedNonBankPrefixes.any { packageName.startsWith(it, ignoreCase = true) }
        ) {
            return false
        }
        val combined = "${packageName.lowercase()} ${displayName.lowercase()} ${activeClassName?.lowercase().orEmpty()}"
        return aiBuilderKeywords.any { keyword -> combined.contains(keyword) }
    }

    fun isLikelyCalAbleOrGovSavingsApp(
        packageName: String,
        displayName: String,
        activeClassName: String? = null,
        detectedBrowserPackages: Set<String> = emptySet()
    ): Boolean {
        if (packageName.isBlank()) return false
        getCatalogMatch(packageName)?.let { return it.category == CAT_GOV_SAVINGS }
        if (isBrowserApp(packageName, detectedBrowserPackages) ||
            isBluetoothOrMusicApp(packageName, displayName) ||
            isSystemOrPopupPackage(packageName) ||
            isProtectedSettingsPackage(packageName) ||
            excludedNonBankPrefixes.any { packageName.startsWith(it, ignoreCase = true) }
        ) {
            return false
        }
        val combined = "${packageName.lowercase()} ${displayName.lowercase()} ${activeClassName?.lowercase().orEmpty()}"
        return calAbleAndGovSavingsKeywords.any { keyword -> combined.contains(keyword) }
    }

    fun inferCategory(packageName: String, displayName: String): String {
        getCatalogMatch(packageName)?.let { return it.category }
        val combined = "${packageName.lowercase()} ${displayName.lowercase()}"
        return when {
            calAbleAndGovSavingsKeywords.any { combined.contains(it) } -> CAT_GOV_SAVINGS
            aiBuilderKeywords.any { combined.contains(it) } -> CAT_AI_BUILDER
            combined.contains("yahoo") -> CAT_MAIL
            prepaidKeywords.any { combined.contains(it) } -> CAT_PREPAID
            p2pKeywords.any { combined.contains(it) } -> CAT_P2P
            combined.contains("chime") || combined.contains("sofi") ||
                combined.contains("ally") || combined.contains("varo") ||
                combined.contains("neobank") || combined.contains("onlinebank") -> CAT_NEOBANK
            else -> CAT_BANK
        }
    }

    fun isLikelyBankOrMailApp(
        packageName: String,
        displayName: String,
        isNonBankCategory: Boolean = false,
        learnedHabitTerms: Set<String> = emptySet(),
        activeClassName: String? = null,
        detectedBrowserPackages: Set<String> = emptySet()
    ): Boolean {
        if (packageName.isBlank()) return false
        if (getCatalogMatch(packageName) != null) return true
        if (isLikelyCalAbleOrGovSavingsApp(packageName, displayName, activeClassName, detectedBrowserPackages)) {
            return true
        }
        if (isLikelyAiBuilderApp(packageName, displayName, activeClassName, detectedBrowserPackages)) {
            return true
        }
        if (isNonBankCategory) return false
        if (isBrowserApp(packageName, detectedBrowserPackages) ||
            isBluetoothOrMusicApp(packageName, displayName) ||
            protectedSystemPackages.contains(packageName) ||
            installerAndStorePackages.contains(packageName) ||
            systemUpdatePackages.contains(packageName) ||
            excludedNonBankPrefixes.any { packageName.startsWith(it, ignoreCase = true) }
        ) {
            return false
        }
        val pkgLower = packageName.lowercase()
        val nameLower = displayName.lowercase()
        val classLower = activeClassName?.lowercase().orEmpty()
        val combined = "$pkgLower $nameLower $classLower"
        if (unambiguousBankOrMailKeywords.any { keyword -> combined.contains(keyword) }) {
            return true
        }
        if (bankWordBoundaryRegex.containsMatchIn(nameLower) ||
            bankWordBoundaryRegex.containsMatchIn(classLower)
        ) {
            return true
        }
        if (learnedHabitTerms.isNotEmpty()) {
            val matchedLearnedHabit = learnedHabitTerms.any { rawTerm ->
                val term = rawTerm.trim().lowercase()
                term.length >= 4 && (
                    pkgLower.contains(term) ||
                        nameLower.contains(term) ||
                        classLower.contains(term)
                    )
            }
            if (matchedLearnedHabit) return true
        }
        return false
    }
}

object DeviceAppScanner {

    fun isNonBankSystemCategory(appInfo: ApplicationInfo?): Boolean {
        if (appInfo == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME,
            ApplicationInfo.CATEGORY_VIDEO,
            ApplicationInfo.CATEGORY_AUDIO,
            ApplicationInfo.CATEGORY_IMAGE,
            ApplicationInfo.CATEGORY_SOCIAL,
            ApplicationInfo.CATEGORY_NEWS,
            ApplicationInfo.CATEGORY_MAPS -> true
            else -> false
        }
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        val pm = context.packageManager
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun getInstalledLauncherApps(context: Context): List<InstalledDeviceApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        val ownPackage = context.packageName
        return resolveInfos
            .asSequence()
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == ownPackage) return@mapNotNull null
                val label = info.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: pkg
                val nonBankCat = isNonBankSystemCategory(info.activityInfo?.applicationInfo)
                InstalledDeviceApp(
                    packageName = pkg,
                    displayName = label,
                    isNonBankCategory = nonBankCat
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.displayName.lowercase() }
            .toList()
    }

    /**
     * Dynamically discovers ALL third-party Play Store & device browser APKs capable of
     * handling HTTP/HTTPS web browsing via real Android PackageManager Intent resolution
     * (accepts any installed browser APK with zero hardcoded browser limits).
     */
    fun getInstalledThirdPartyBrowsers(context: Context): List<InstalledBrowserApp> {
        val pm = context.packageManager
        val ownPackage = context.packageName
        val httpsIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val httpIntent = Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }

        val defaultResolvedPkg = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(
                    httpsIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(httpsIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }?.activityInfo?.packageName
        } catch (_: Exception) {
            null
        }

        val resolveInfos = buildList {
            for (queryIntent in listOf(httpsIntent, httpIntent)) {
                val results = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryIntentActivities(
                            queryIntent,
                            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(queryIntent, PackageManager.MATCH_ALL)
                    }
                } catch (_: Exception) {
                    emptyList()
                }
                addAll(results)
            }
        }

        return resolveInfos
            .asSequence()
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val pkg = activityInfo.packageName ?: return@mapNotNull null
                if (pkg == ownPackage || pkg == "android") return@mapNotNull null
                val appLabel = try {
                    val appInfo = activityInfo.applicationInfo
                    if (appInfo != null) {
                        pm.getApplicationLabel(appInfo).toString()
                    } else {
                        info.loadLabel(pm).toString()
                    }
                } catch (_: Exception) {
                    info.loadLabel(pm).toString()
                }.takeIf { it.isNotBlank() }
                    ?: BankingAppCatalog.friendlySystemAppName(pkg)
                    ?: pkg
                InstalledBrowserApp(
                    packageName = pkg,
                    displayName = appLabel,
                    isDefaultHandler = pkg == defaultResolvedPkg
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(compareByDescending<InstalledBrowserApp> { it.isDefaultHandler }.thenBy { it.displayName.lowercase() })
            .toList()
    }

    fun getInstalledBrowserPackageSet(context: Context): Set<String> {
        return getInstalledThirdPartyBrowsers(context).map { it.packageName }.toSet()
    }
}
