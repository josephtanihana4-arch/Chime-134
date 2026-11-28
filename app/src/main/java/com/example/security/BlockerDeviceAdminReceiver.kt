package com.example.security

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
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
                    title = "Device Admin Enabled",
                    detail = "Device Administrator enabled. App installation and uninstallation on your phone remain allowed."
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
                    eventType = VaultRepository.EVENT_ADMIN_OVERRIDE,
                    title = "Device Admin Deactivation Requested",
                    detail = "User requested to deactivate Device Admin so VaultLock can be uninstalled freely."
                )
            } finally {
                pendingResult.finish()
            }
        }
        return "Deactivating Device Admin allows you to uninstall VaultLock from your phone."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        val pendingResult = goAsync()
        scope.launch {
            try {
                val repo = VaultRepository.getInstance(context)
                repo.logSecurityEvent(
                    eventType = VaultRepository.EVENT_ADMIN_OVERRIDE,
                    title = "Device Admin Deactivated",
                    detail = "Device Administrator deactivated; VaultLock can be uninstalled freely via Android OS."
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
