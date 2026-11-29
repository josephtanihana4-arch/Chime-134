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
        val pendingResult: PendingResult? = goAsync()
        scope.launch {
            try {
                val repo = VaultRepository.getInstance(context)
                repo.securityPrefs.revokeSettingsGraceWindow()
                repo.logSecurityEvent(
                    eventType = VaultRepository.EVENT_LOCK_STARTED,
                    title = "Device Admin Self-Uninstall Lock Enabled",
                    detail = "Device Administrator enabled. Uninstalling VaultLock is blocked and it auto-locks per 3 months."
                )
                val cfg = repo.securityPrefs.getConfig()
                if (cfg.isProtectionActive || cfg.hasActiveThreeMonthLock || cfg.hasActiveCalAbleThreeMonthLock) {
                    BlockerMonitorService.start(context)
                }
            } finally {
                pendingResult?.finish()
            }
        }
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val pendingResult: PendingResult? = goAsync()
        scope.launch {
            try {
                val repo = VaultRepository.getInstance(context)
                repo.logSecurityEvent(
                    eventType = VaultRepository.EVENT_TAMPER_ATTEMPT,
                    title = "Blocked VaultLock Uninstall / Admin Deactivation",
                    detail = "Blocked attempt to deactivate Device Admin or uninstall VaultLock during the 3-month lock term."
                )
            } finally {
                pendingResult?.finish()
            }
        }

        val prefs = SecurityPrefs(context)
        val config = prefs.getConfig()
        if (config.isTamperGuardEnabled && (config.isProtectionActive || config.hasActiveThreeMonthLock || config.hasActiveCalAbleThreeMonthLock)) {
            BlockerMonitorService.showImmediateTamperShield(
                context = context,
                title = "VaultLock Uninstall Blocked",
                blockedPackage = "com.android.settings"
            )
            val shieldIntent = Intent(context, BlockedOverlayActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_PACKAGE, "com.android.settings")
                putExtra(BlockedOverlayActivity.EXTRA_BLOCKED_APP_NAME, "VaultLock Self-Uninstall Blocked")
                putExtra(BlockedOverlayActivity.EXTRA_IS_TAMPER_SHIELD, true)
            }
            try {
                context.startActivity(shieldIntent)
            } catch (_: Exception) {
            }
        }

        return "VaultLock cannot be uninstalled or made inactive during your locked 3-month term (auto-locks every 3 months)."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        val pendingResult: PendingResult? = goAsync()
        scope.launch {
            try {
                val repo = VaultRepository.getInstance(context)
                repo.logSecurityEvent(
                    eventType = VaultRepository.EVENT_TAMPER_ATTEMPT,
                    title = "Device Admin Deactivated",
                    detail = "Device Administrator was disabled; VaultLock 3-month self-lock remains armed and requires Device Admin re-activation."
                )
            } finally {
                pendingResult?.finish()
            }
        }
    }
}
