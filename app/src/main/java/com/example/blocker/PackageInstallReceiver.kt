package com.example.blocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.repository.VaultRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Listens for ACTION_PACKAGE_ADDED / ACTION_PACKAGE_REPLACED broadcasts.
 * App installations and uninstallations are always allowed on the device with zero simulation.
 */
class PackageInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_PACKAGE_ADDED && action != Intent.ACTION_PACKAGE_REPLACED) {
            return
        }
        val isReplacing = action == Intent.ACTION_PACKAGE_REPLACED || intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
        if (isReplacing) {
            return
        }
        val installedPackage = intent.data?.schemeSpecificPart ?: return
        if (installedPackage == context.packageName) return

        // All app installations are allowed freely on Android OS; never block or force-uninstall.
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = VaultRepository.getInstance(appContext)
                repository.ensureSeeded()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
