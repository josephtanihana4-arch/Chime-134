package com.example.security

import android.Manifest
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.blocker.LinkGuardActivity
import com.example.data.catalog.DeviceAppScanner

data class SystemProtectionStatus(
    val usageStatsGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val deviceAdminActive: Boolean = false,
    val notificationsGranted: Boolean = true,
    val ignoringBatteryOptimizations: Boolean = false,
    val vpnDnsPermissionGranted: Boolean = false
) {
    val isCoreBlockingReady: Boolean
        get() = usageStatsGranted && overlayGranted

    val readinessCount: Int
        get() = listOf(
            usageStatsGranted,
            overlayGranted,
            deviceAdminActive,
            notificationsGranted
        ).count { it }
}

object SystemPermissionsHelper {

    sealed interface VpnPrepareCheck {
        data object AlreadyPrepared : VpnPrepareCheck
        data class NeedsConsent(val intent: Intent) : VpnPrepareCheck
        data class Unsupported(val reason: String) : VpnPrepareCheck
    }

    fun getStatus(context: Context): SystemProtectionStatus {
        return SystemProtectionStatus(
            usageStatsGranted = hasUsageStatsPermission(context),
            overlayGranted = hasOverlayPermission(context),
            deviceAdminActive = isDeviceAdminActive(context),
            notificationsGranted = hasNotificationPermission(context),
            ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
            vpnDnsPermissionGranted = isVpnPermissionGranted(context)
        )
    }

    fun checkVpnPreparation(context: Context): VpnPrepareCheck {
        return try {
            val intent = VpnService.prepare(context)
            if (intent == null) {
                VpnPrepareCheck.AlreadyPrepared
            } else {
                VpnPrepareCheck.NeedsConsent(intent)
            }
        } catch (t: Throwable) {
            VpnPrepareCheck.Unsupported(
                t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Android VPN service is unavailable on this device/profile."
            )
        }
    }

    fun isVpnPermissionGranted(context: Context): Boolean {
        return try {
            VpnService.prepare(context) == null
        } catch (_: Throwable) {
            false
        }
    }

    fun prepareVpnIntent(context: Context): Intent? {
        return try {
            VpnService.prepare(context)
        } catch (_: Throwable) {
            null
        }
    }

    fun createVpnSettingsIntent(): Intent {
        return Intent(Settings.ACTION_VPN_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return dpm.isAdminActive(deviceAdminComponent(context))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun deviceAdminComponent(context: Context): ComponentName {
        return ComponentName(context, BlockerDeviceAdminReceiver::class.java)
    }

    fun createUsageAccessIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createOverlayPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createDeviceAdminIntent(context: Context): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, deviceAdminComponent(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Activates uninstall protection so VaultLock cannot be uninstalled or deactivated during your 12-hourly lock (starting 9:00 PM every Monday)."
            )
        }
    }

    fun createAppDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createSystemUpdateSettingsIntent(context: Context): Intent {
        val pm = context.packageManager
        val systemUpdateIntent = Intent("android.settings.SYSTEM_UPDATE_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (systemUpdateIntent.resolveActivity(pm) != null) {
            return systemUpdateIntent
        }
        val deviceInfoIntent = Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (deviceInfoIntent.resolveActivity(pm) != null) {
            return deviceInfoIntent
        }
        return Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createBluetoothSettingsIntent(): Intent {
        return Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createWifiSpeedConnectIntent(context: Context): Intent {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val panelIntent = Intent(Settings.Panel.ACTION_WIFI).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (panelIntent.resolveActivity(pm) != null) {
                return panelIntent
            }
        }
        return Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createMobileDataSpeedConnectIntent(context: Context): Intent {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val connectivityPanel = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (connectivityPanel.resolveActivity(pm) != null) {
                return connectivityPanel
            }
        }
        val roamingIntent = Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (roamingIntent.resolveActivity(pm) != null) {
            return roamingIntent
        }
        return Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createUninstallAppIntent(packageName: String): Intent {
        return Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createBatteryOptimizationSettingsIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun deactivateDeviceAdmin(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return
        val component = deviceAdminComponent(context)
        if (dpm.isAdminActive(component)) {
            dpm.removeActiveAdmin(component)
        }
    }

    fun isDefaultLinkGuard(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                return rm.isRoleHeld(RoleManager.ROLE_BROWSER)
            }
        }
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                probe,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun createDefaultBrowserRoleIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER) && !rm.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                return rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER)
            }
        }
        return Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Launches ANY installed Play Store / third-party browser APK (Chrome, Firefox, Edge,
     * Brave, Opera, DuckDuckGo, Vivaldi, Kiwi, Via, Samsung Internet, etc.) for safe URLs,
     * automatically excluding VaultLock's own LinkGuardActivity to prevent loops.
     */
    fun launchThirdPartyBrowser(
        context: Context,
        targetUrl: String,
        preferredPackage: String = ""
    ): Boolean {
        val installedBrowsers = DeviceAppScanner.getInstalledThirdPartyBrowsers(context)
        if (installedBrowsers.isEmpty()) return false

        val cleanPreferred = preferredPackage.trim()
        val chosenPkg = when {
            cleanPreferred.isNotEmpty() && installedBrowsers.any { it.packageName == cleanPreferred } -> cleanPreferred
            installedBrowsers.size == 1 -> installedBrowsers.first().packageName
            else -> null
        }

        val baseIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }

        if (!chosenPkg.isNullOrBlank()) {
            baseIntent.setPackage(chosenPkg)
            baseIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(baseIntent)
                true
            } catch (_: Exception) {
                false
            }
        }

        val chooser = Intent.createChooser(baseIntent, "Open with Play Store Browser").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                putExtra(
                    Intent.EXTRA_EXCLUDE_COMPONENTS,
                    arrayOf(ComponentName(context, LinkGuardActivity::class.java))
                )
            }
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            val fallbackPkg = installedBrowsers.first().packageName
            val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage(fallbackPkg)
            }
            try {
                context.startActivity(fallbackIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
