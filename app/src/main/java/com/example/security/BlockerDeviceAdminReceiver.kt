package com.example.security

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.example.blocker.BlockedOverlayActivity
import com.example.blocker.BlockerMonitorService
import com.example.data.repository.VaultRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BlockerDeviceAdminReceiver : DeviceAdminReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        val pendingResult = goAsync()
        scope.launch {
            try {
                val repo = VaultRepository.getInstance(context)
                repo.securityPrefs.revokeSettingsGraceWindow()
                repo.logSecurityEvent(
                    eventType = VaultRepository.EVENT_LOCK_STARTED,
                    title = "Uninstall Protection Enabled",
                    detail = "Device Administrator guard is active. Uninstalling or inactivating VaultLock is blocked for 2 years."
                )
                val cfg = repo.securityPrefs.getConfig()
                if (cfg.isProtectionActive || cfg.hasActiveTwoYearLock) {
                    BlockerMonitorService.start(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val pendingResult = goAsync()
        scope.launch {
            try {
                val repo = VaultRepository.getInstance(context)
                repo.logSecurityEvent(
                    eventType = VaultRepository.EVENT_TAMPER_ATTEMPT,
                    title = "VaultLock Uninstall / Deactivation Blocked",
                    detail = "Blocked attempt to disable Device Admin or uninstall VaultLock during the 2-year term."
                )
            } finally {
                pendingResult.finish()
            }
        }
        try {
            BlockerMonitorService.showImmediateTamperShield(
                context = context,
                title = "VaultLock Uninstaller & Device Admin Shield",
                blockedPackage = context.packageName
            )
        } catch (_: Exception) {
        }
        val shieldIntent = Intent(context, BlockedOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_PACKAGE, context.packageName)
            putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_APP_NAME, "VaultLock Uninstaller & Device Admin Shield")
            putExtra(BlockedOverlayActivity.EXTRA_IS_TAMPER_SHIELD, true)
        }
        try {
            context.startActivity(shieldIntent)
        } catch (_: Exception) {
        }
        return "VaultLock cannot be uninstalled or made inactive during your locked 2-year term."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        val pendingResult = goAsync()
        scope.launch {
            try {
                val repo = VaultRepository.getInstance(context)
                repo.logSecurityEvent(
                    eventType = VaultRepository.EVENT_TAMPER_ATTEMPT,
                    title = "Device Admin Tamper Alert",
                    detail = "Device Administrator permission changed; foreground VaultLock protection remains active."
                )
                val cfg = repo.securityPrefs.getConfig()
                if (cfg.hasActiveTwoYearLock) {
                    repo.securityPrefs.setProtectionActive(true)
                    BlockerMonitorService.start(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
